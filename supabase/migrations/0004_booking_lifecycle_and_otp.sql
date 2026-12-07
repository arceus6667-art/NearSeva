-- NearSeva Migration 0004: End-to-End Booking Lifecycle, Overlap Exclusion, Quote Revisions,
-- En-Route Foreground Location Sharing, and Cryptographic Job-Start OTP.

create extension if not exists btree_gist;

-- 1. Enrich partner_profiles with public service attributes (NO private docs/addresses/account details)
alter table public.partner_profiles
    add column if not exists languages text[] not null default array['Marathi', 'Hindi'],
    add column if not exists hourly_rate_paise integer not null default 24900 check (hourly_rate_paise > 0),
    add column if not exists min_billable_minutes integer not null default 60 check (min_billable_minutes >= 30),
    add column if not exists accepted_categories text[] not null default '{}',
    add column if not exists approx_lat double precision,
    add column if not exists approx_lng double precision;

-- Refresh public view with non-sensitive public fields only
drop view if exists public.published_partners_view;
create view public.published_partners_view
with (security_invoker = false) as
select
    pp.user_id as partner_id,
    pp.display_name,
    pp.bio,
    pp.city_id,
    pp.primary_locality_id,
    pp.rating_avg,
    pp.review_count,
    pp.is_available_now,
    pp.avatar_path,
    pp.languages,
    pp.hourly_rate_paise,
    pp.min_billable_minutes,
    pp.accepted_categories,
    vs.status as verification_status
from public.partner_profiles pp
join public.verification_status vs on vs.partner_id = pp.user_id
where pp.is_published = true
  and vs.status = 'approved';

grant select on public.published_partners_view to anon, authenticated;

-- 2. Expand bookings state machine, itemized paise columns, quote locking, idempotency, and address release control
alter table public.bookings drop constraint if exists bookings_status_check;
alter table public.bookings
    add constraint bookings_status_check check (
        status in (
            'requested',
            'accepted',
            'en_route',
            'arrived',
            'in_progress',
            'completion_requested',
            'completed',
            'declined',
            'expired',
            'cancelled',
            'disputed'
        )
    );

alter table public.bookings
    add column if not exists booking_token text unique,
    add column if not exists idempotency_key text,
    add column if not exists is_urgent boolean not null default false,
    add column if not exists duration_minutes integer not null default 60 check (duration_minutes >= 30),
    add column if not exists accepted_rate_paise integer not null default 0,
    add column if not exists labour_amount_paise integer not null default 0,
    add column if not exists platform_fee_paise integer not null default 0,
    add column if not exists urgency_fee_paise integer not null default 0,
    add column if not exists tax_amount_paise integer not null default 0,
    add column if not exists cancellation_fee_paise integer not null default 0,
    add column if not exists quote_version integer not null default 1,
    add column if not exists acceptance_deadline_utc timestamptz,
    add column if not exists en_route_lat double precision,
    add column if not exists en_route_lng double precision,
    add column if not exists en_route_sharing_active boolean not null default false,
    add column if not exists en_route_updated_at_utc timestamptz;

create unique index if not exists idx_bookings_customer_idempotency
    on public.bookings(customer_id, idempotency_key)
    where idempotency_key is not null;

-- Database-level slot overlap exclusion constraint: prevents double-booking active slots for the same partner
alter table public.bookings drop constraint if exists bookings_no_partner_slot_overlap;
alter table public.bookings
    add constraint bookings_no_partner_slot_overlap
    exclude using gist (
        partner_id with =,
        tstzrange(scheduled_start_utc, scheduled_end_utc, '[)') with &&
    )
    where (status in ('requested', 'accepted', 'en_route', 'arrived', 'in_progress', 'completion_requested'));

-- 3. Itemized Quote Revisions (additional time/materials require explicit customer approval)
create table if not exists public.quote_revisions (
    id uuid primary key default gen_random_uuid(),
    booking_id uuid not null references public.bookings(id) on delete cascade,
    quote_version integer not null,
    proposed_by uuid not null references public.profiles(id),
    added_minutes integer not null default 0 check (added_minutes >= 0),
    added_labour_paise integer not null default 0 check (added_labour_paise >= 0),
    materials_paise integer not null default 0 check (materials_paise >= 0),
    materials_description text not null default '',
    tax_delta_paise integer not null default 0 check (tax_delta_paise >= 0),
    new_total_paise integer not null check (new_total_paise >= 0),
    status text not null default 'pending_customer_approval'
        check (status in ('pending_customer_approval', 'approved', 'rejected')),
    approved_by uuid references public.profiles(id),
    responded_at timestamptz,
    created_at timestamptz not null default timezone('utc', now()),
    unique (booking_id, quote_version)
);

alter table public.quote_revisions enable row level security;

create policy "quote_revisions_participant_read" on public.quote_revisions
    for select to authenticated
    using (
        exists (
            select 1 from public.bookings b
            where b.id = booking_id
              and (b.customer_id = auth.uid() or b.partner_id = auth.uid() or public.is_operations_for_city(b.city_id))
        )
    );

-- 4. Cryptographic Job-Start OTP Challenges (Server-held HMAC secret only; NEVER exposed to partner or logs)
create table if not exists public.booking_otp_challenges (
    id uuid primary key default gen_random_uuid(),
    booking_id uuid not null references public.bookings(id) on delete cascade,
    customer_id uuid not null references public.profiles(id),
    partner_id uuid not null references public.partner_profiles(user_id),
    purpose text not null default 'job_start' check (purpose = 'job_start'),
    otp_hmac_sha256 text not null,
    attempt_count integer not null default 0,
    max_attempts integer not null default 5,
    expires_at_utc timestamptz not null,
    consumed_at_utc timestamptz,
    invalidated_at_utc timestamptz,
    created_at timestamptz not null default timezone('utc', now())
);

create index if not exists idx_booking_otp_active
    on public.booking_otp_challenges(booking_id, purpose, created_at desc);

alter table public.booking_otp_challenges enable row level security;
-- Zero client SELECT/INSERT/UPDATE policies on booking_otp_challenges:
-- Strictly accessed via Edge Functions using service_role! Partner, Customer, and Staff exports cannot query hashes.

-- 5. Safe Partner Booking View (redacts full service_address until status >= accepted)
create or replace view public.partner_bookings_safe_view
with (security_invoker = true) as
select
    b.id,
    b.booking_code,
    b.booking_token,
    b.customer_id,
    b.partner_id,
    b.city_id,
    b.locality_id,
    b.category_id,
    case
        when b.status in ('accepted', 'en_route', 'arrived', 'in_progress', 'completion_requested', 'completed', 'disputed')
            then b.service_address
        else 'Shirpur Locality (Full address released after acceptance)'
    end as service_address,
    b.scheduled_start_utc,
    b.scheduled_end_utc,
    b.status,
    b.quoted_price_paise,
    b.quote_version,
    b.acceptance_deadline_utc,
    b.is_urgent,
    b.created_at
from public.bookings b;

grant select on public.partner_bookings_safe_view to authenticated;

-- 6. Atomic Server Transaction RPC for Slot Hold & Overlap Protection
create or replace function public.create_booking_atomic(
    p_customer_id uuid,
    p_partner_id uuid,
    p_city_id uuid,
    p_locality_id uuid,
    p_category_id uuid,
    p_service_address text,
    p_start_utc timestamptz,
    p_duration_minutes integer,
    p_is_urgent boolean,
    p_rate_paise integer,
    p_labour_paise integer,
    p_platform_fee_paise integer,
    p_urgency_fee_paise integer,
    p_tax_paise integer,
    p_total_paise integer,
    p_booking_token text,
    p_booking_code text,
    p_idempotency_key text,
    p_notes text
)
returns public.bookings
language plpgsql
security definer
set search_path = public
as $$
declare
    v_existing public.bookings;
    v_created public.bookings;
    v_end_utc timestamptz;
    v_deadline_utc timestamptz;
begin
    -- Expire stale unaccepted holds on this partner before checking overlap
    update public.bookings
    set status = 'expired',
        updated_at = timezone('utc', now())
    where partner_id = p_partner_id
      and status = 'requested'
      and acceptance_deadline_utc is not null
      and acceptance_deadline_utc <= timezone('utc', now());

    if p_idempotency_key is not null then
        select * into v_existing
        from public.bookings
        where customer_id = p_customer_id and idempotency_key = p_idempotency_key;
        if found then
            return v_existing;
        end if;
    end if;

    v_end_utc := p_start_utc + make_interval(mins => p_duration_minutes);
    v_deadline_utc := timezone('utc', now()) + interval '15 minutes';

    insert into public.bookings (
        booking_code,
        booking_token,
        idempotency_key,
        customer_id,
        partner_id,
        city_id,
        locality_id,
        category_id,
        service_address,
        scheduled_start_utc,
        scheduled_end_utc,
        status,
        is_urgent,
        duration_minutes,
        accepted_rate_paise,
        labour_amount_paise,
        platform_fee_paise,
        urgency_fee_paise,
        tax_amount_paise,
        quoted_price_paise,
        quote_version,
        acceptance_deadline_utc,
        notes
    ) values (
        p_booking_code,
        p_booking_token,
        p_idempotency_key,
        p_customer_id,
        p_partner_id,
        p_city_id,
        p_locality_id,
        p_category_id,
        p_service_address,
        p_start_utc,
        v_end_utc,
        'requested',
        p_is_urgent,
        p_duration_minutes,
        p_rate_paise,
        p_labour_paise,
        p_platform_fee_paise,
        p_urgency_fee_paise,
        p_tax_paise,
        p_total_paise,
        1,
        v_deadline_utc,
        p_notes
    )
    returning * into v_created;

    return v_created;
end;
$$;
