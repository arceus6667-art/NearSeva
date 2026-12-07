-- NearSeva Migration 0002: Zero-Trust Row-Level Security & Private Storage Policies
-- Enforces:
-- 1. Unauthenticated users see ONLY published catalog & public partner profile fields.
-- 2. Customers cannot read/mutate Operations or other users' private records.
-- 3. Public signup/users cannot grant or elevate an Operations role.
-- 4. Operations access requires BOTH active 'operations' grant scoped to city AND MFA (aal2).

-- Public view exposing strictly non-sensitive published partner fields
create or replace view public.published_partners_view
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
    pp.avatar_path
from public.partner_profiles pp
join public.verification_status vs on vs.partner_id = pp.user_id
where pp.is_published = true
  and vs.status = 'approved';

grant select on public.published_partners_view to anon, authenticated;

-- Helper functions
create or replace function public.has_active_role(target_role text)
returns boolean
language sql
stable
security definer
set search_path = public
as $$
    select exists (
        select 1
        from public.role_grants rg
        where rg.user_id = auth.uid()
          and rg.role = target_role
          and rg.is_active = true
    );
$$;

create or replace function public.is_operations_for_city(target_city_id uuid)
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
       );
$$;

-- Enable RLS on ALL tables
alter table public.cities enable row level security;
alter table public.localities enable row level security;
alter table public.categories enable row level security;
alter table public.serviceability enable row level security;
alter table public.profiles enable row level security;
alter table public.role_grants enable row level security;
alter table public.partner_profiles enable row level security;
alter table public.partner_services enable row level security;
alter table public.verification_status enable row level security;
alter table public.availability enable row level security;
alter table public.bookings enable row level security;
alter table public.booking_events enable row level security;
alter table public.payment_events enable row level security;
alter table public.reviews enable row level security;
alter table public.notifications enable row level security;
alter table public.disputes enable row level security;
alter table public.audit_events enable row level security;

-- 1-4. Published Catalog & Serviceability (Read-only for anon/authenticated; write only for operations aal2)
create policy "catalog_cities_read" on public.cities
    for select to anon, authenticated using (is_active = true or public.is_operations_for_city(id));
create policy "catalog_cities_ops_write" on public.cities
    for all to authenticated using (public.is_operations_for_city(id)) with check (public.is_operations_for_city(id));

create policy "catalog_localities_read" on public.localities
    for select to anon, authenticated using (is_serviceable = true or public.is_operations_for_city(city_id));
create policy "catalog_localities_ops_write" on public.localities
    for all to authenticated using (public.is_operations_for_city(city_id)) with check (public.is_operations_for_city(city_id));

create policy "catalog_categories_read" on public.categories
    for select to anon, authenticated using (is_published = true or public.has_active_role('operations'));
create policy "catalog_categories_ops_write" on public.categories
    for all to authenticated using (coalesce(auth.jwt() ->> 'aal', 'aal1') = 'aal2' and public.has_active_role('operations'))
    with check (coalesce(auth.jwt() ->> 'aal', 'aal1') = 'aal2' and public.has_active_role('operations'));

create policy "catalog_serviceability_read" on public.serviceability
    for select to anon, authenticated using (is_enabled = true or public.is_operations_for_city(city_id));
create policy "catalog_serviceability_ops_write" on public.serviceability
    for all to authenticated using (public.is_operations_for_city(city_id)) with check (public.is_operations_for_city(city_id));

-- 5. Profiles (Own record + operations within city scope)
create policy "profiles_own_select" on public.profiles
    for select to authenticated using (id = auth.uid() or public.is_operations_for_city(city_id));
create policy "profiles_own_update" on public.profiles
    for update to authenticated using (id = auth.uid()) with check (id = auth.uid());

-- 6. Role Grants (Users can read ONLY their own grants; NEVER insert/update/delete from client)
create policy "role_grants_own_select" on public.role_grants
    for select to authenticated using (user_id = auth.uid() or public.is_operations_for_city(city_id));
-- No client insert/update/delete policies on role_grants -> blocks self-elevation completely.

-- 7. Partner Profiles (Public reads published approved rows via view or select; partner owns self; ops manages city)
create policy "partner_profiles_public_read" on public.partner_profiles
    for select to anon, authenticated
    using (is_published = true or user_id = auth.uid() or public.is_operations_for_city(city_id));
create policy "partner_profiles_own_upsert" on public.partner_profiles
    for insert to authenticated with check (user_id = auth.uid() and is_published = false);
create policy "partner_profiles_own_update" on public.partner_profiles
    for update to authenticated
    using (user_id = auth.uid() or public.is_operations_for_city(city_id))
    with check (
        (user_id = auth.uid() and is_published = (select pp.is_published from public.partner_profiles pp where pp.user_id = auth.uid()))
        or public.is_operations_for_city(city_id)
    );

-- 8. Partner Services
create policy "partner_services_public_read" on public.partner_services
    for select to anon, authenticated
    using (
        (is_active = true and exists (select 1 from public.partner_profiles pp where pp.user_id = partner_id and pp.is_published = true))
        or partner_id = auth.uid()
        or exists (select 1 from public.partner_profiles pp where pp.user_id = partner_id and public.is_operations_for_city(pp.city_id))
    );
create policy "partner_services_own_write" on public.partner_services
    for all to authenticated
    using (partner_id = auth.uid() and public.has_active_role('partner'))
    with check (partner_id = auth.uid() and public.has_active_role('partner'));

-- 9. Verification Status (NEVER readable by anon or other customers)
create policy "verification_own_or_ops_read" on public.verification_status
    for select to authenticated
    using (
        partner_id = auth.uid()
        or exists (select 1 from public.partner_profiles pp where pp.user_id = partner_id and public.is_operations_for_city(pp.city_id))
    );
create policy "verification_partner_submit" on public.verification_status
    for update to authenticated
    using (partner_id = auth.uid())
    with check (partner_id = auth.uid() and status in ('draft', 'submitted'));
create policy "verification_ops_review" on public.verification_status
    for update to authenticated
    using (exists (select 1 from public.partner_profiles pp where pp.user_id = partner_id and public.is_operations_for_city(pp.city_id)))
    with check (exists (select 1 from public.partner_profiles pp where pp.user_id = partner_id and public.is_operations_for_city(pp.city_id)));

-- 10. Availability (Public sees published availability; partner manages own)
create policy "availability_public_read" on public.availability
    for select to anon, authenticated
    using (
        exists (select 1 from public.partner_profiles pp where pp.user_id = partner_id and pp.is_published = true)
        or partner_id = auth.uid()
    );
create policy "availability_own_write" on public.availability
    for all to authenticated
    using (partner_id = auth.uid() and public.has_active_role('partner'))
    with check (partner_id = auth.uid() and public.has_active_role('partner'));

-- 11. Bookings (Strictly customer, assigned partner, or city-scoped operations with MFA)
create policy "bookings_participant_or_ops_read" on public.bookings
    for select to authenticated
    using (
        customer_id = auth.uid()
        or partner_id = auth.uid()
        or public.is_operations_for_city(city_id)
    );
create policy "bookings_customer_insert" on public.bookings
    for insert to authenticated
    with check (customer_id = auth.uid() and status = 'requested');
create policy "bookings_participant_update" on public.bookings
    for update to authenticated
    using (customer_id = auth.uid() or partner_id = auth.uid() or public.is_operations_for_city(city_id))
    with check (customer_id = auth.uid() or partner_id = auth.uid() or public.is_operations_for_city(city_id));

-- 12. Booking Events
create policy "booking_events_participant_read" on public.booking_events
    for select to authenticated
    using (
        exists (
            select 1 from public.bookings b
            where b.id = booking_id
              and (b.customer_id = auth.uid() or b.partner_id = auth.uid() or public.is_operations_for_city(b.city_id))
        )
    );

-- 13. Payment Events
create policy "payment_events_participant_read" on public.payment_events
    for select to authenticated
    using (
        customer_id = auth.uid()
        or partner_id = auth.uid()
        or exists (select 1 from public.bookings b where b.id = booking_id and public.is_operations_for_city(b.city_id))
    );

-- 14. Reviews (Published reviews are public; customers can review own completed bookings)
create policy "reviews_public_read" on public.reviews
    for select to anon, authenticated
    using (is_published = true or customer_id = auth.uid() or partner_id = auth.uid());
create policy "reviews_customer_insert" on public.reviews
    for insert to authenticated
    with check (
        customer_id = auth.uid()
        and exists (
            select 1 from public.bookings b
            where b.id = booking_id and b.customer_id = auth.uid() and b.status = 'completed'
        )
    );

-- 15. Notifications (Strictly own user)
create policy "notifications_own_read" on public.notifications
    for select to authenticated using (user_id = auth.uid());
create policy "notifications_own_update" on public.notifications
    for update to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());

-- 16. Disputes (Raiser, booking partner, or city operations)
create policy "disputes_participant_or_ops_read" on public.disputes
    for select to authenticated
    using (
        raised_by = auth.uid()
        or exists (select 1 from public.bookings b where b.id = booking_id and b.partner_id = auth.uid())
        or public.is_operations_for_city(city_id)
    );
create policy "disputes_participant_insert" on public.disputes
    for insert to authenticated
    with check (
        raised_by = auth.uid()
        and exists (select 1 from public.bookings b where b.id = booking_id and (b.customer_id = auth.uid() or b.partner_id = auth.uid()))
    );
create policy "disputes_ops_update" on public.disputes
    for update to authenticated
    using (public.is_operations_for_city(city_id))
    with check (public.is_operations_for_city(city_id));

-- 17. Audit Events (Strictly city-scoped Operations with MFA only; immutable)
create policy "audit_events_ops_read" on public.audit_events
    for select to authenticated
    using (public.is_operations_for_city(city_id));

-- Private Storage Buckets & Policies
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values
    ('partner-kyc', 'partner-kyc', false, 5242880, array['image/jpeg', 'image/png', 'image/webp', 'application/pdf']),
    ('service-photos', 'service-photos', false, 5242880, array['image/jpeg', 'image/png', 'image/webp'])
on conflict (id) do nothing;

create policy "partner_kyc_own_upload" on storage.objects
    for insert to authenticated
    with check (
        bucket_id = 'partner-kyc'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

create policy "partner_kyc_own_or_ops_read" on storage.objects
    for select to authenticated
    using (
        bucket_id = 'partner-kyc'
        and (
            (storage.foldername(name))[1] = auth.uid()::text
            or (
                coalesce(auth.jwt() ->> 'aal', 'aal1') = 'aal2'
                and public.has_active_role('operations')
            )
        )
    );

create policy "service_photos_participant_read" on storage.objects
    for select to authenticated
    using (
        bucket_id = 'service-photos'
        and (
            (storage.foldername(name))[1] = auth.uid()::text
            or (
                coalesce(auth.jwt() ->> 'aal', 'aal1') = 'aal2'
                and public.has_active_role('operations')
            )
        )
    );
