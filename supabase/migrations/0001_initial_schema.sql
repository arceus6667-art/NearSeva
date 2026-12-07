-- NearSeva Migration 0001: Core Relational Schema (UTC storage, Asia/Kolkata scheduling)
-- Covers cities, localities, serviceability, categories, profiles, role_grants,
-- partner_profiles, partner_services, verification_status, availability, bookings,
-- booking_events, payment_events, reviews, notifications, disputes, audit_events.

create extension if not exists "pgcrypto";

-- 1. Cities (Shirpur active at launch; expansion configurable)
create table if not exists public.cities (
    id uuid primary key default gen_random_uuid(),
    slug text not null unique,
    name_en text not null,
    name_mr text not null,
    name_hi text not null,
    district text not null,
    state text not null default 'Maharashtra',
    timezone text not null default 'Asia/Kolkata',
    is_active boolean not null default false,
    created_at timestamptz not null default timezone('utc', now())
);

-- 2. Localities within a city
create table if not exists public.localities (
    id uuid primary key default gen_random_uuid(),
    city_id uuid not null references public.cities(id) on delete cascade,
    slug text not null,
    name_en text not null,
    name_mr text not null,
    name_hi text not null,
    pincode text not null,
    is_serviceable boolean not null default true,
    created_at timestamptz not null default timezone('utc', now()),
    unique (city_id, slug)
);

-- 3. Service Categories
create table if not exists public.categories (
    id uuid primary key default gen_random_uuid(),
    slug text not null unique,
    name_en text not null,
    name_mr text not null,
    name_hi text not null,
    icon_key text not null,
    base_price_paise integer not null check (base_price_paise >= 0),
    sort_order integer not null default 0,
    is_published boolean not null default true,
    created_at timestamptz not null default timezone('utc', now())
);

-- 4. Serviceability Matrix (city + locality + category)
create table if not exists public.serviceability (
    id uuid primary key default gen_random_uuid(),
    city_id uuid not null references public.cities(id) on delete cascade,
    locality_id uuid not null references public.localities(id) on delete cascade,
    category_id uuid not null references public.categories(id) on delete cascade,
    is_enabled boolean not null default true,
    launch_date date,
    created_at timestamptz not null default timezone('utc', now()),
    unique (city_id, locality_id, category_id)
);

-- 5. User Profiles (1:1 with auth.users)
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    full_name text not null default '',
    phone text,
    email text,
    preferred_language text not null default 'en' check (preferred_language in ('en', 'mr', 'hi')),
    city_id uuid references public.cities(id),
    locality_id uuid references public.localities(id),
    fcm_token text,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now())
);

-- 6. Role Grants (Server-controlled role & city scope assignments)
create table if not exists public.role_grants (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    role text not null check (role in ('customer', 'partner', 'operations')),
    city_id uuid references public.cities(id),
    granted_by uuid references public.profiles(id),
    is_active boolean not null default true,
    created_at timestamptz not null default timezone('utc', now()),
    unique (user_id, role, city_id)
);

-- 7. Partner Profiles (Published partners visible publicly via view; full table protected)
create table if not exists public.partner_profiles (
    user_id uuid primary key references public.profiles(id) on delete cascade,
    display_name text not null,
    bio text not null default '',
    city_id uuid not null references public.cities(id),
    primary_locality_id uuid not null references public.localities(id),
    avatar_path text,
    rating_avg numeric(3,2) not null default 0.00,
    review_count integer not null default 0,
    is_available_now boolean not null default false,
    is_published boolean not null default false,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now())
);

-- 8. Partner Services
create table if not exists public.partner_services (
    id uuid primary key default gen_random_uuid(),
    partner_id uuid not null references public.partner_profiles(user_id) on delete cascade,
    category_id uuid not null references public.categories(id) on delete cascade,
    locality_id uuid not null references public.localities(id) on delete cascade,
    price_paise integer not null check (price_paise > 0),
    duration_minutes integer not null default 60 check (duration_minutes > 0),
    is_active boolean not null default true,
    created_at timestamptz not null default timezone('utc', now()),
    unique (partner_id, category_id, locality_id)
);

-- 9. Partner Verification Status & Private KYC references
create table if not exists public.verification_status (
    id uuid primary key default gen_random_uuid(),
    partner_id uuid not null unique references public.partner_profiles(user_id) on delete cascade,
    status text not null default 'draft' check (status in ('draft', 'submitted', 'under_review', 'approved', 'rejected')),
    kyc_doc_path text,
    selfie_doc_path text,
    reviewer_id uuid references public.profiles(id),
    rejection_reason text,
    reviewed_at timestamptz,
    updated_at timestamptz not null default timezone('utc', now())
);

-- 10. Partner Availability Slots (IST schedule + UTC slot windows)
create table if not exists public.availability (
    id uuid primary key default gen_random_uuid(),
    partner_id uuid not null references public.partner_profiles(user_id) on delete cascade,
    day_of_week smallint not null check (day_of_week between 1 and 7),
    start_time_ist time not null,
    end_time_ist time not null,
    next_slot_utc timestamptz,
    is_available boolean not null default true,
    updated_at timestamptz not null default timezone('utc', now()),
    unique (partner_id, day_of_week)
);

-- 11. Bookings (Stored in UTC; displayed/scheduled in Asia/Kolkata)
create table if not exists public.bookings (
    id uuid primary key default gen_random_uuid(),
    booking_code text not null unique,
    customer_id uuid not null references public.profiles(id),
    partner_id uuid not null references public.partner_profiles(user_id),
    city_id uuid not null references public.cities(id),
    locality_id uuid not null references public.localities(id),
    category_id uuid not null references public.categories(id),
    service_address text not null,
    scheduled_start_utc timestamptz not null,
    scheduled_end_utc timestamptz not null,
    status text not null default 'requested' check (
        status in ('requested', 'accepted', 'in_progress', 'completed', 'cancelled', 'disputed')
    ),
    quoted_price_paise integer not null check (quoted_price_paise >= 0),
    notes text,
    created_at timestamptz not null default timezone('utc', now()),
    updated_at timestamptz not null default timezone('utc', now())
);

-- 12. Booking Events (Immutable timeline)
create table if not exists public.booking_events (
    id uuid primary key default gen_random_uuid(),
    booking_id uuid not null references public.bookings(id) on delete cascade,
    actor_id uuid references public.profiles(id),
    actor_role text not null,
    from_status text,
    to_status text not null,
    note text,
    created_at timestamptz not null default timezone('utc', now())
);

-- 13. Payment Events
create table if not exists public.payment_events (
    id uuid primary key default gen_random_uuid(),
    booking_id uuid not null references public.bookings(id) on delete cascade,
    customer_id uuid not null references public.profiles(id),
    partner_id uuid not null references public.partner_profiles(user_id),
    amount_paise integer not null check (amount_paise >= 0),
    currency text not null default 'INR' check (currency = 'INR'),
    method text not null default 'pay_after_service' check (method in ('pay_after_service', 'upi', 'card')),
    status text not null default 'pending' check (status in ('pending', 'authorized', 'captured', 'refunded', 'failed')),
    provider_ref text,
    created_at timestamptz not null default timezone('utc', now())
);

-- 14. Reviews
create table if not exists public.reviews (
    id uuid primary key default gen_random_uuid(),
    booking_id uuid not null unique references public.bookings(id) on delete cascade,
    customer_id uuid not null references public.profiles(id),
    partner_id uuid not null references public.partner_profiles(user_id),
    rating smallint not null check (rating between 1 and 5),
    comment text not null default '',
    is_published boolean not null default true,
    created_at timestamptz not null default timezone('utc', now())
);

-- 15. Notifications
create table if not exists public.notifications (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.profiles(id) on delete cascade,
    title text not null,
    body text not null,
    type text not null,
    reference_id uuid,
    is_read boolean not null default false,
    sent_at timestamptz,
    created_at timestamptz not null default timezone('utc', now())
);

-- 16. Disputes
create table if not exists public.disputes (
    id uuid primary key default gen_random_uuid(),
    booking_id uuid not null references public.bookings(id) on delete cascade,
    city_id uuid not null references public.cities(id),
    raised_by uuid not null references public.profiles(id),
    reason text not null,
    description text not null,
    status text not null default 'open' check (status in ('open', 'investigating', 'resolved', 'dismissed')),
    resolution_note text,
    resolved_by uuid references public.profiles(id),
    created_at timestamptz not null default timezone('utc', now()),
    resolved_at timestamptz
);

-- 17. Audit Events
create table if not exists public.audit_events (
    id uuid primary key default gen_random_uuid(),
    actor_id uuid references public.profiles(id),
    actor_role text not null,
    city_id uuid references public.cities(id),
    action text not null,
    target_table text not null,
    target_id uuid,
    metadata jsonb not null default '{}'::jsonb,
    created_at timestamptz not null default timezone('utc', now())
);

-- Indexes for query performance
create index if not exists idx_localities_city on public.localities(city_id, is_serviceable);
create index if not exists idx_serviceability_lookup on public.serviceability(city_id, locality_id, category_id, is_enabled);
create index if not exists idx_role_grants_user on public.role_grants(user_id, role, is_active);
create index if not exists idx_partner_profiles_city_pub on public.partner_profiles(city_id, primary_locality_id, is_published);
create index if not exists idx_bookings_customer on public.bookings(customer_id, scheduled_start_utc desc);
create index if not exists idx_bookings_partner on public.bookings(partner_id, scheduled_start_utc desc);
create index if not exists idx_bookings_city_status on public.bookings(city_id, status);
create index if not exists idx_notifications_user on public.notifications(user_id, is_read, created_at desc);
create index if not exists idx_disputes_city_status on public.disputes(city_id, status);
create index if not exists idx_audit_city_created on public.audit_events(city_id, created_at desc);

-- Auto-create customer profile and baseline customer role ONLY on signup.
-- Public signup NEVER grants 'operations' or elevated privileges.
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
    insert into public.profiles (id, full_name, phone, email)
    values (
        new.id,
        coalesce(new.raw_user_meta_data ->> 'full_name', ''),
        new.phone,
        new.email
    )
    on conflict (id) do nothing;

    insert into public.role_grants (user_id, role, city_id, is_active)
    values (new.id, 'customer', null, true)
    on conflict do nothing;

    return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert on auth.users
    for each row execute function public.handle_new_user();
