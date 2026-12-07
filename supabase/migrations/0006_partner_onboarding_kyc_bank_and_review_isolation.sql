-- NearSeva Migration 0006: Partner Resume-Later Onboarding, Voluntary Aadhaar / Alt Govt ID Consent,
-- Masked Payout Bank Verification, Suspension/Reinstatement, and Play Reviewer Isolation.

alter table public.profiles
    add column if not exists phone_verified boolean not null default false,
    add column if not exists is_review_sandbox boolean not null default false;

alter table public.partner_profiles
    add column if not exists experience_years integer not null default 0 check (experience_years >= 0),
    add column if not exists service_locality_ids uuid[] not null default '{}',
    add column if not exists is_suspended boolean not null default false,
    add column if not exists suspended_reason text,
    add column if not exists suspended_at timestamptz,
    add column if not exists is_review_sandbox boolean not null default false;

-- Identity Verification: stores ONLY opaque provider reference, route, outcome, and consent record.
-- NEVER stores full Aadhaar numbers, Aadhaar OTPs, biometrics, or raw Aadhaar images.
alter table public.verification_status drop constraint if exists verification_status_status_check;
alter table public.verification_status
    add constraint verification_status_status_check check (
        status in ('draft', 'pending', 'under_review', 'action_required', 'verified', 'approved', 'rejected', 'submitted')
    );

alter table public.verification_status
    add column if not exists id_route text not null default 'alt_govt_id' check (id_route in ('alt_govt_id', 'aadhaar_voluntary')),
    add column if not exists opaque_provider_ref text,
    add column if not exists consent_recorded_at_utc timestamptz,
    add column if not exists consent_language text default 'en',
    add column if not exists consent_purpose text,
    add column if not exists next_action_hint text;

-- Bank Payout Account Verification (masked display identifier only; pauses payouts on account change)
create table if not exists public.payout_accounts (
    id uuid primary key default gen_random_uuid(),
    partner_id uuid not null unique references public.partner_profiles(user_id) on delete cascade,
    provider text not null default 'razorpay_payouts',
    provider_fund_account_ref text,
    masked_account_label text not null default 'Not linked',
    beneficiary_name_match_status text not null default 'pending'
        check (beneficiary_name_match_status in ('pending', 'matched', 'name_mismatch', 'failed')),
    status text not null default 'pending'
        check (status in ('pending', 'verified', 'action_required', 'rejected', 'under_review')),
    payouts_paused boolean not null default true,
    next_action_hint text not null default 'Complete hosted bank verification to receive payouts.',
    last_event_timestamp_utc timestamptz,
    updated_at timestamptz not null default timezone('utc', now())
);

alter table public.payout_accounts enable row level security;

create policy "payout_accounts_partner_or_ops_finance" on public.payout_accounts
    for select to authenticated
    using (
        partner_id = auth.uid()
        or exists (
            select 1 from public.partner_profiles pp
            where pp.user_id = partner_id
              and (public.has_ops_scope(pp.city_id, 'finance') or public.has_ops_scope(pp.city_id, 'partner_review'))
        )
    );

-- Publish Gate: Partner appears in public Shirpur marketplace ONLY when city is active,
-- locality is serviceable, phone, identity, bank, Operations approval, at least 1 active
-- service & availability slot exist, NOT suspended, and NOT review sandbox.
drop view if exists public.published_partners_view;
create view public.published_partners_view
with (security_invoker = false) as
select
    pp.user_id as partner_id,
    pp.display_name,
    pp.bio,
    pp.city_id,
    pp.primary_locality_id,
    pp.service_locality_ids,
    pp.rating_avg,
    pp.review_count,
    pp.is_available_now,
    pp.avatar_path,
    pp.languages,
    pp.hourly_rate_paise,
    pp.min_billable_minutes,
    pp.accepted_categories,
    pp.experience_years,
    vs.status as verification_status
from public.partner_profiles pp
join public.cities c on c.id = pp.city_id and c.is_active = true
join public.localities loc on loc.id = pp.primary_locality_id and loc.city_id = pp.city_id and loc.is_serviceable = true
join public.profiles p on p.id = pp.user_id
join public.verification_status vs on vs.partner_id = pp.user_id
join public.payout_accounts pa on pa.partner_id = pp.user_id
where pp.is_published = true
  and pp.is_suspended = false
  and pp.is_review_sandbox = false
  and p.phone_verified = true
  and vs.status in ('verified', 'approved')
  and pa.status = 'verified'
  and exists (select 1 from public.partner_services ps where ps.partner_id = pp.user_id and ps.is_active = true)
  and exists (select 1 from public.availability av where av.partner_id = pp.user_id and av.is_available = true);

grant select on public.published_partners_view to anon, authenticated;
