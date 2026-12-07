-- NearSeva Migration 0005: Granular Operations Permissions, Pricing/Commission Rules,
-- Payment/Refund/Payout Ledger, Verified Reviews, Moderation/Blocking, Support & Deletion.

-- 1. Granular Operations Staff Scopes (owner-only provisioning; never self-assigned)
alter table public.role_grants
    add column if not exists ops_scopes text[] not null default '{}';

alter table public.role_grants drop constraint if exists role_grants_ops_scopes_check;
alter table public.role_grants
    add constraint role_grants_ops_scopes_check check (
        ops_scopes <@ array['owner', 'partner_review', 'support', 'finance', 'configuration']::text[]
    );

create or replace function public.has_ops_scope(target_city_id uuid, required_scope text)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select coalesce(auth.jwt() ->> 'aal', 'aal1') = 'aal2'
       and exists (
           select 1
           from public.role_grants rg
           where rg.user_id = auth.uid()
             and rg.role = 'operations'
             and rg.is_active = true
             and (rg.city_id is null or rg.city_id = target_city_id)
             and ('owner' = any(rg.ops_scopes) or required_scope = any(rg.ops_scopes))
       );
$$;

-- Owner-only staff provisioning function
create or replace function public.provision_operations_staff(
    p_target_user_id uuid,
    p_city_id uuid,
    p_ops_scopes text[]
)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
    if not public.has_ops_scope(p_city_id, 'owner') then
        raise exception 'Only owner with verified MFA can provision staff accounts';
    end if;

    insert into public.role_grants (user_id, role, city_id, granted_by, is_active, ops_scopes)
    values (p_target_user_id, 'operations', p_city_id, auth.uid(), true, p_ops_scopes)
    on conflict (user_id, role, city_id) do update set
        is_active = true,
        ops_scopes = excluded.ops_scopes,
        granted_by = auth.uid();

    insert into public.audit_events (actor_id, actor_role, city_id, action, target_table, target_id, metadata)
    values (
        auth.uid(),
        'operations',
        p_city_id,
        'staff_provisioned',
        'role_grants',
        p_target_user_id,
        jsonb_build_object('ops_scopes', p_ops_scopes)
    );
end;
$$;

-- 2. Approved Pricing & Commission Rules (8% commission launch default, snapshot per booking)
create table if not exists public.pricing_rules (
    id uuid primary key default gen_random_uuid(),
    city_id uuid not null references public.cities(id),
    version integer not null,
    commission_bps integer not null default 800 check (commission_bps between 0 and 3000),
    commission_base text not null default 'labour_plus_extras',
    platform_fee_paise integer not null default 2900 check (platform_fee_paise >= 0),
    urgency_fee_paise integer not null default 4900 check (urgency_fee_paise >= 0),
    tax_bps integer not null default 1800 check (tax_bps between 0 and 2800),
    rounding_mode text not null default 'HALF_UP',
    urgency_enabled boolean not null default true,
    premium_listings_enabled boolean not null default false,
    subscription_plans_enabled boolean not null default false,
    live_checkout_enabled boolean not null default false,
    is_active boolean not null default true,
    updated_by uuid references public.profiles(id),
    change_reason text not null default 'Launch configuration',
    created_at timestamptz not null default timezone('utc', now()),
    unique (city_id, version)
);

alter table public.pricing_rules enable row level security;
create policy "pricing_rules_public_read" on public.pricing_rules
    for select to anon, authenticated using (is_active = true or public.has_ops_scope(city_id, 'configuration'));
create policy "pricing_rules_ops_config_write" on public.pricing_rules
    for all to authenticated
    using (public.has_ops_scope(city_id, 'configuration'))
    with check (public.has_ops_scope(city_id, 'configuration'));

insert into public.pricing_rules (
    city_id, version, commission_bps, commission_base, platform_fee_paise, urgency_fee_paise,
    tax_bps, rounding_mode, urgency_enabled, premium_listings_enabled, subscription_plans_enabled, live_checkout_enabled
)
values (
    '11111111-1111-4111-8111-111111111001', 1, 800, 'labour_plus_extras', 2900, 4900,
    1800, 'HALF_UP', true, false, false, false
)
on conflict (city_id, version) do nothing;

alter table public.bookings
    add column if not exists pricing_rule_snapshot jsonb not null default '{}'::jsonb;

-- 3. Marketplace Payment Orders & Idempotent Ledger
create table if not exists public.payment_orders (
    id uuid primary key default gen_random_uuid(),
    booking_id uuid not null references public.bookings(id) on delete cascade,
    customer_id uuid not null references public.profiles(id),
    partner_id uuid not null references public.partner_profiles(user_id),
    provider text not null default 'razorpay_marketplace',
    provider_order_id text not null unique,
    amount_paise integer not null check (amount_paise >= 0),
    currency text not null default 'INR',
    status text not null default 'pending' check (status in ('pending', 'authorized', 'paid', 'failed', 'partially_refunded', 'refunded')),
    settlement_verified boolean not null default false,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now())
);

create table if not exists public.webhook_events (
    id uuid primary key default gen_random_uuid(),
    provider text not null,
    provider_event_id text not null unique,
    event_type text not null,
    signature_verified boolean not null default false,
    payload_sanitized jsonb not null default '{}'::jsonb,
    processed_at timestamptz not null default timezone('utc', now())
);

create table if not exists public.ledger_entries (
    id uuid primary key default gen_random_uuid(),
    booking_id uuid not null references public.bookings(id) on delete cascade,
    order_id uuid references public.payment_orders(id),
    entry_type text not null check (entry_type in ('payment_captured', 'commission_assessed', 'refund_issued', 'payout_queued', 'payout_settled')),
    amount_paise integer not null,
    currency text not null default 'INR',
    idempotency_key text not null unique,
    metadata jsonb not null default '{}'::jsonb,
    created_at timestamptz not null default timezone('utc', now())
);

alter table public.payment_orders enable row level security;
alter table public.webhook_events enable row level security;
alter table public.ledger_entries enable row level security;

create policy "payment_orders_participant_or_finance" on public.payment_orders
    for select to authenticated
    using (
        customer_id = auth.uid()
        or partner_id = auth.uid()
        or exists (select 1 from public.bookings b where b.id = booking_id and public.has_ops_scope(b.city_id, 'finance'))
    );

create policy "ledger_entries_finance_or_participant" on public.ledger_entries
    for select to authenticated
    using (
        exists (
            select 1 from public.bookings b
            where b.id = booking_id
              and (b.customer_id = auth.uid() or b.partner_id = auth.uid() or public.has_ops_scope(b.city_id, 'finance'))
        )
    );

-- 4. Verified Reviews, Reporting, Blocking & Moderation
alter table public.reviews
    add column if not exists is_verified_booking boolean not null default true,
    add column if not exists accepted_content_rules boolean not null default false,
    add column if not exists moderation_status text not null default 'approved' check (moderation_status in ('approved', 'flagged', 'removed'));

create table if not exists public.user_blocks (
    id uuid primary key default gen_random_uuid(),
    blocker_id uuid not null references public.profiles(id) on delete cascade,
    blocked_id uuid not null references public.profiles(id) on delete cascade,
    reason text,
    created_at timestamptz not null default timezone('utc', now()),
    unique (blocker_id, blocked_id),
    check (blocker_id <> blocked_id)
);

create table if not exists public.content_reports (
    id uuid primary key default gen_random_uuid(),
    reporter_id uuid not null references public.profiles(id),
    city_id uuid not null references public.cities(id),
    target_type text not null check (target_type in ('review', 'profile')),
    target_id uuid not null,
    reason text not null,
    details text not null default '',
    status text not null default 'open' check (status in ('open', 'actioned', 'dismissed')),
    reviewed_by uuid references public.profiles(id),
    resolution_note text,
    created_at timestamptz not null default timezone('utc', now()),
    resolved_at timestamptz
);

alter table public.user_blocks enable row level security;
alter table public.content_reports enable row level security;

create policy "user_blocks_own" on public.user_blocks
    for all to authenticated using (blocker_id = auth.uid()) with check (blocker_id = auth.uid());

create policy "content_reports_create_and_ops" on public.content_reports
    for select to authenticated
    using (reporter_id = auth.uid() or public.has_ops_scope(city_id, 'support'));
create policy "content_reports_insert" on public.content_reports
    for insert to authenticated with check (reporter_id = auth.uid());
create policy "content_reports_ops_update" on public.content_reports
    for update to authenticated
    using (public.has_ops_scope(city_id, 'support'))
    with check (public.has_ops_scope(city_id, 'support'));

-- Server-side rating recalculation from eligible published approved reviews ONLY
create or replace function public.recalculate_partner_rating()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
    v_partner_id uuid := coalesce(new.partner_id, old.partner_id);
begin
    update public.partner_profiles pp
    set rating_avg = coalesce((
            select round(avg(r.rating)::numeric, 2)
            from public.reviews r
            where r.partner_id = v_partner_id
              and r.is_published = true
              and r.moderation_status = 'approved'
        ), 0.00),
        review_count = (
            select count(*)
            from public.reviews r
            where r.partner_id = v_partner_id
              and r.is_published = true
              and r.moderation_status = 'approved'
        ),
        updated_at = timezone('utc', now())
    where pp.user_id = v_partner_id;
    return coalesce(new, old);
end;
$$;

drop trigger if exists trg_recalculate_partner_rating on public.reviews;
create trigger trg_recalculate_partner_rating
    after insert or update or delete on public.reviews
    for each row execute function public.recalculate_partner_rating();

-- 5. Support Tickets, Retention Settings & Account Deletion Requests
create table if not exists public.support_tickets (
    id uuid primary key default gen_random_uuid(),
    ticket_code text not null unique,
    user_id uuid references public.profiles(id),
    city_id uuid not null references public.cities(id),
    portal text not null check (portal in ('customer', 'partner', 'operations', 'public')),
    booking_token text,
    subject text not null,
    message text not null,
    status text not null default 'open' check (status in ('open', 'in_progress', 'resolved')),
    created_at timestamptz not null default timezone('utc', now())
);

create table if not exists public.deletion_requests (
    id uuid primary key default gen_random_uuid(),
    user_id uuid references public.profiles(id),
    contact_identifier text not null,
    external_reference_code text not null unique,
    verification_status text not null default 'verified' check (verification_status in ('pending', 'verified')),
    status text not null default 'pending_checks' check (status in ('pending_checks', 'blocked_active_obligations', 'scheduled', 'completed')),
    blocker_reason text,
    requested_at timestamptz not null default timezone('utc', now()),
    completed_at timestamptz
);

create table if not exists public.retention_policies (
    id uuid primary key default gen_random_uuid(),
    domain text not null unique,
    retention_days integer not null check (retention_days > 0),
    legal_basis text not null,
    updated_at timestamptz not null default timezone('utc', now())
);

insert into public.retention_policies (domain, retention_days, legal_basis)
values
    ('tax_and_payment_ledger', 2920, 'Indian GST & financial accounting statutory retention (8 years)'),
    ('audit_events', 1825, 'Security & marketplace dispute auditability (5 years)'),
    ('kyc_documents', 90, 'Purged 90 days after account deletion or rejection'),
    ('job_start_otp_challenges', 7, 'Short-lived hashed OTP records')
on conflict (domain) do nothing;

alter table public.support_tickets enable row level security;
alter table public.deletion_requests enable row level security;
alter table public.retention_policies enable row level security;

create policy "support_tickets_own_or_ops" on public.support_tickets
    for select to authenticated using (user_id = auth.uid() or public.has_ops_scope(city_id, 'support'));
create policy "support_tickets_insert" on public.support_tickets
    for insert to authenticated with check (user_id = auth.uid());

create policy "deletion_requests_own_or_ops" on public.deletion_requests
    for select to authenticated using (user_id = auth.uid() or public.has_active_role('operations'));
create policy "retention_policies_ops_read" on public.retention_policies
    for select to authenticated using (public.has_active_role('operations'));
