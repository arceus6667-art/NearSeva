-- NearSeva Migration 0007: Partner One-Off Availability Overrides, Payout Events History,
-- and Strict Publish Gate + Suspension Enforcement.

create table if not exists public.one_off_availability (
    id uuid primary key default gen_random_uuid(),
    partner_id uuid not null references public.partner_profiles(user_id) on delete cascade,
    date_ist date not null,
    start_time_ist text not null default '09:00',
    end_time_ist text not null default '19:00',
    is_available boolean not null default true,
    note text,
    updated_at timestamptz not null default timezone('utc', now()),
    unique (partner_id, date_ist)
);

create table if not exists public.payout_events (
    id uuid primary key default gen_random_uuid(),
    partner_id uuid not null references public.partner_profiles(user_id) on delete cascade,
    booking_id uuid references public.bookings(id) on delete set null,
    event_type text not null check (
        event_type in (
            'bank_onboarding_started',
            'bank_verified',
            'bank_failed',
            'bank_name_mismatch',
            'bank_changed_reverification',
            'payouts_paused',
            'payout_initiated',
            'payout_released',
            'payout_failed'
        )
    ),
    amount_paise integer not null default 0,
    masked_destination text,
    provider_ref text,
    detail text,
    created_at timestamptz not null default timezone('utc', now())
);

alter table public.one_off_availability enable row level security;
alter table public.payout_events enable row level security;

create policy "one_off_availability_public_read" on public.one_off_availability
    for select to anon, authenticated
    using (
        exists (select 1 from public.partner_profiles pp where pp.user_id = partner_id and pp.is_published = true and pp.is_suspended = false)
        or partner_id = auth.uid()
    );

create policy "one_off_availability_own_write" on public.one_off_availability
    for all to authenticated
    using (partner_id = auth.uid() and public.has_active_role('partner'))
    with check (partner_id = auth.uid() and public.has_active_role('partner'));

create policy "payout_events_partner_or_finance_read" on public.payout_events
    for select to authenticated
    using (
        partner_id = auth.uid()
        or exists (
            select 1 from public.partner_profiles pp
            where pp.user_id = partner_id
              and public.has_ops_scope(pp.city_id, 'finance')
        )
    );

create policy "service_photos_own_upload" on storage.objects
    for insert to authenticated
    with check (
        bucket_id = 'service-photos'
        and (storage.foldername(name))[1] = auth.uid()::text
    );
