-- NearSeva Development & Staging Synthetic Seed ONLY
-- NEVER run this script against production. Use scripts/seed_dev_staging.sh with NEARSEVA_ENV=development|staging.

do $$
declare
    v_env text := coalesce(current_setting('nearseva.environment', true), 'development');
    v_shirpur_id uuid := '11111111-1111-4111-8111-111111111001';
    v_karvand_id uuid := '22222222-2222-4222-8222-222222222001';
    v_nimzari_id uuid := '22222222-2222-4222-8222-222222222002';
    v_mainroad_id uuid := '22222222-2222-4222-8222-222222222003';
    v_elec_id uuid := '33333333-3333-4333-8333-333333333001';
    v_plumb_id uuid := '33333333-3333-4333-8333-333333333002';
    v_ac_id uuid := '33333333-3333-4333-8333-333333333003';
    v_customer_id uuid := '99999999-1111-4111-8111-111111111001';
    v_partner1_id uuid := '99999999-1111-4111-8111-111111111002';
    v_partner2_id uuid := '99999999-1111-4111-8111-111111111003';
    v_partner3_id uuid := '99999999-1111-4111-8111-111111111005';
    v_partner4_id uuid := '99999999-1111-4111-8111-111111111006';
    v_partner5_id uuid := '99999999-1111-4111-8111-111111111007';
    v_ops_id uuid := '99999999-1111-4111-8111-111111111004';
    v_booking1_id uuid := '88888888-1111-4111-8111-111111111001';
    v_booking2_id uuid := '88888888-1111-4111-8111-111111111002';
    v_booking3_expired_id uuid := '88888888-1111-4111-8111-111111111003';
begin
    if v_env not in ('development', 'staging') then
        raise exception 'Refusing to run synthetic seed in environment: %', v_env;
    end if;

    -- Synthetic auth.users (only for local/dev/staging seed; passwords set via Supabase Admin API in real auth)
    insert into auth.users (id, email, phone, email_confirmed_at, phone_confirmed_at, raw_user_meta_data, aud, role)
    values
        (v_customer_id, 'customer.shirpur@nearseva.test', '+919000000001', now(), now(), '{"full_name":"Snehal Patil"}', 'authenticated', 'authenticated'),
        (v_partner1_id, 'rajesh.electric@nearseva.test', '+919000000002', now(), now(), '{"full_name":"Rajesh Kulkarni"}', 'authenticated', 'authenticated'),
        (v_partner2_id, 'amol.plumber@nearseva.test', '+919000000003', now(), now(), '{"full_name":"Amol Chaudhari"}', 'authenticated', 'authenticated'),
        (v_partner3_id, 'kiran.kyc.action@nearseva.test', '+919000000005', now(), now(), '{"full_name":"Kiran Mahajan"}', 'authenticated', 'authenticated'),
        (v_partner4_id, 'sagar.bank.fail@nearseva.test', '+919000000006', now(), now(), '{"full_name":"Sagar Suryawanshi"}', 'authenticated', 'authenticated'),
        (v_partner5_id, 'vikas.suspended@nearseva.test', '+919000000007', now(), now(), '{"full_name":"Vikas Patil"}', 'authenticated', 'authenticated'),
        (v_ops_id, 'ops.shirpur@nearseva.test', null, now(), null, '{"full_name":"Shirpur City Ops"}', 'authenticated', 'authenticated')
    on conflict (id) do nothing;

    update public.profiles set phone_verified = true
    where id in (v_customer_id, v_partner1_id, v_partner2_id, v_partner3_id, v_partner4_id, v_partner5_id);

    -- Role grants (Partner 1 also holds customer role for workspace switching)
    insert into public.role_grants (user_id, role, city_id, is_active)
    values
        (v_partner1_id, 'partner', v_shirpur_id, true),
        (v_partner2_id, 'partner', v_shirpur_id, true),
        (v_partner3_id, 'partner', v_shirpur_id, true),
        (v_partner4_id, 'partner', v_shirpur_id, true),
        (v_partner5_id, 'partner', v_shirpur_id, true),
        (v_ops_id, 'operations', v_shirpur_id, true)
    on conflict do nothing;

    -- Partner Profiles (including action_required KYC, bank failure, and suspended listing fixtures)
    insert into public.partner_profiles (user_id, display_name, bio, city_id, primary_locality_id, service_locality_ids, experience_years, rating_avg, review_count, is_available_now, is_published, is_suspended, suspended_reason)
    values
        (v_partner1_id, 'Rajesh Kulkarni Electricals', '8 yrs experience in Shirpur wiring, MCB & inverter setup.', v_shirpur_id, v_karvand_id, array[v_karvand_id, v_mainroad_id], 8, 4.85, 42, true, true, false, null),
        (v_partner2_id, 'Amol Chaudhari Plumbing & RO', 'Quick tap, pipeline & water purifier service across Shirpur.', v_shirpur_id, v_nimzari_id, array[v_nimzari_id, v_karvand_id], 6, 4.70, 29, true, true, false, null),
        (v_partner3_id, 'Kiran Mahajan AC Care', 'Staging fixture: action_required alternate Govt ID & pending bank check.', v_shirpur_id, v_mainroad_id, array[v_mainroad_id], 4, 0.00, 0, false, false, false, null),
        (v_partner4_id, 'Sagar Carpentry Works', 'Staging fixture: verified KYC with bank verification failure.', v_shirpur_id, v_karvand_id, array[v_karvand_id], 5, 0.00, 0, false, false, false, null),
        (v_partner5_id, 'Vikas Patil Suspended Fixture', 'Staging fixture: server-suspended partner hidden from search.', v_shirpur_id, v_nimzari_id, array[v_nimzari_id], 7, 4.10, 5, false, false, true, 'Repeated no-show audit in staging fixture')
    on conflict (user_id) do nothing;

    -- Synthetic KYC states (zero raw Aadhaar numbers, OTPs, or biometrics)
    insert into public.verification_status (partner_id, status, id_route, opaque_provider_ref, kyc_doc_path, consent_recorded_at_utc, consent_language, consent_purpose, next_action_hint, reviewer_id, reviewed_at)
    values
        (v_partner1_id, 'verified', 'alt_govt_id', 'DEV-KYC-001', v_partner1_id::text || '/govt_id_front.jpg', now() - interval '10 days', 'mr', 'Partner identity check for Shirpur listing', 'Identity verified.', v_ops_id, now()),
        (v_partner2_id, 'verified', 'alt_govt_id', 'DEV-KYC-002', v_partner2_id::text || '/govt_id_front.jpg', now() - interval '8 days', 'en', 'Partner identity check for Shirpur listing', 'Identity verified.', v_ops_id, now()),
        (v_partner3_id, 'action_required', 'alt_govt_id', 'DEV-KYC-003', v_partner3_id::text || '/govt_id_blurry.jpg', now() - interval '1 day', 'hi', 'Partner identity check for Shirpur listing', 'Re-upload clear Govt ID photo showing full name and birth year.', v_ops_id, now()),
        (v_partner4_id, 'verified', 'alt_govt_id', 'DEV-KYC-004', v_partner4_id::text || '/govt_id_front.jpg', now() - interval '3 days', 'en', 'Partner identity check for Shirpur listing', 'Identity verified.', v_ops_id, now()),
        (v_partner5_id, 'rejected', 'alt_govt_id', 'DEV-KYC-005', v_partner5_id::text || '/govt_id_front.jpg', now() - interval '15 days', 'en', 'Partner identity check for Shirpur listing', 'Suspended by Operations. Submit appeal ticket via Support.', v_ops_id, now())
    on conflict (partner_id) do nothing;

    -- Synthetic Bank Payout Accounts
    insert into public.payout_accounts (partner_id, provider, provider_fund_account_ref, masked_account_label, beneficiary_name_match_status, status, payouts_paused, next_action_hint, last_event_timestamp_utc)
    values
        (v_partner1_id, 'razorpay_payouts', 'fa_dev_rajesh_01', 'SBI ••••4821', 'matched', 'verified', false, 'Payout bank verified.', now() - interval '9 days'),
        (v_partner2_id, 'razorpay_payouts', 'fa_dev_amol_02', 'HDFC ••••1904', 'matched', 'verified', false, 'Payout bank verified.', now() - interval '7 days'),
        (v_partner3_id, 'razorpay_payouts', 'fa_dev_kiran_03', 'Pending Hosted Bank Link', 'pending', 'pending', true, 'Complete hosted bank verification to receive payouts.', now() - interval '1 hour'),
        (v_partner4_id, 'razorpay_payouts', 'fa_dev_sagar_04', 'BOB ••••7732', 'name_mismatch', 'under_review', true, 'Bank holder name mismatch routed to NearSeva Finance review.', now() - interval '30 minutes')
    on conflict (partner_id) do nothing;

    insert into public.partner_services (partner_id, category_id, locality_id, price_paise, duration_minutes, is_active)
    values
        (v_partner1_id, v_elec_id, v_karvand_id, 19900, 60, true),
        (v_partner1_id, v_ac_id, v_mainroad_id, 44900, 90, true),
        (v_partner2_id, v_plumb_id, v_nimzari_id, 24900, 60, true),
        (v_partner3_id, v_ac_id, v_mainroad_id, 39900, 60, true)
    on conflict do nothing;

    insert into public.availability (partner_id, day_of_week, start_time_ist, end_time_ist, next_slot_utc, is_available)
    values
        (v_partner1_id, 1, '09:00', '20:00', timezone('utc', now()) + interval '2 hours', true),
        (v_partner2_id, 1, '09:30', '19:30', timezone('utc', now()) + interval '3 hours', true),
        (v_partner3_id, 2, '10:00', '18:00', timezone('utc', now()) + interval '1 day', true)
    on conflict do nothing;

    insert into public.one_off_availability (partner_id, date_ist, start_time_ist, end_time_ist, is_available, note)
    values
        (v_partner1_id, (timezone('Asia/Kolkata', now()) + interval '1 day')::date, '10:00', '16:00', true, 'Shortened Shirpur festival window')
    on conflict (partner_id, date_ist) do nothing;

    insert into public.bookings (id, booking_code, booking_token, customer_id, partner_id, city_id, locality_id, category_id, service_address, scheduled_start_utc, scheduled_end_utc, status, duration_minutes, accepted_rate_paise, labour_amount_paise, platform_fee_paise, tax_amount_paise, quoted_price_paise, acceptance_deadline_utc, notes)
    values
        (v_booking1_id, 'NS-SHP-1001', 'NS-SHP-1001', v_customer_id, v_partner1_id, v_shirpur_id, v_karvand_id, v_elec_id, 'Plot 14, Near Karvand Naka Bus Stop, Shirpur', timezone('utc', now()) + interval '3 hours', timezone('utc', now()) + interval '4 hours', 'accepted', 60, 19900, 19900, 2900, 4104, 26904, timezone('utc', now()) + interval '15 minutes', 'Main switchboard inspection'),
        (v_booking2_id, 'NS-SHP-1002', 'NS-SHP-1002', v_customer_id, v_partner2_id, v_shirpur_id, v_nimzari_id, v_plumb_id, '22, Nimzari Naka Colony, Shirpur', timezone('utc', now()) - interval '2 days', timezone('utc', now()) - interval '2 days' + interval '1 hour', 'completed', 60, 24900, 24900, 2900, 5004, 32804, timezone('utc', now()) - interval '2 days', 'Kitchen sink mixer repair'),
        (v_booking3_expired_id, 'NS-SHP-1003', 'NS-SHP-1003', v_customer_id, v_partner1_id, v_shirpur_id, v_karvand_id, v_elec_id, '11, Shirpur Main Road, Shirpur', timezone('utc', now()) + interval '6 hours', timezone('utc', now()) + interval '7 hours', 'expired', 60, 19900, 19900, 2900, 4104, 26904, timezone('utc', now()) - interval '20 minutes', 'Fixture: expired job request past acceptance deadline')
    on conflict (id) do nothing;

    insert into public.booking_events (booking_id, actor_id, actor_role, from_status, to_status, note)
    values
        (v_booking1_id, v_customer_id, 'customer', null, 'requested', 'Booking requested for Shirpur'),
        (v_booking1_id, v_partner1_id, 'partner', 'requested', 'accepted', 'Confirmed IST arrival window'),
        (v_booking2_id, v_partner2_id, 'partner', 'in_progress', 'completed', 'Repair completed'),
        (v_booking3_expired_id, v_partner1_id, 'partner', 'requested', 'expired', 'Acceptance window expired in staging fixture')
    on conflict do nothing;

    insert into public.payment_events (booking_id, customer_id, partner_id, amount_paise, currency, method, status, provider_ref)
    values
        (v_booking1_id, v_customer_id, v_partner1_id, 26904, 'INR', 'pay_after_service', 'pending', 'DEV-PAY-1001'),
        (v_booking2_id, v_customer_id, v_partner2_id, 32804, 'INR', 'upi', 'captured', 'DEV-UPI-1002')
    on conflict do nothing;

    insert into public.payout_events (partner_id, booking_id, event_type, amount_paise, masked_destination, provider_ref, detail)
    values
        (v_partner1_id, null, 'bank_verified', 0, 'SBI ••••4821', 'fa_dev_rajesh_01', 'Hosted bank verification confirmed in staging.'),
        (v_partner2_id, v_booking2_id, 'payout_released', 22908, 'HDFC ••••1904', 'po_dev_1002', 'Net payout after 8% NearSeva fee settled.'),
        (v_partner4_id, null, 'bank_name_mismatch', 0, 'BOB ••••7732', 'fa_dev_sagar_04', 'Beneficiary name mismatch routed to Finance review; payouts paused.')
    on conflict do nothing;

    insert into public.reviews (booking_id, customer_id, partner_id, rating, comment, is_published)
    values
        (v_booking2_id, v_customer_id, v_partner2_id, 5, 'On-time arrival in Nimzari Naka and neat work.', true)
    on conflict (booking_id) do nothing;

    insert into public.notifications (user_id, title, body, type, reference_id, is_read, sent_at)
    values
        (v_customer_id, 'Booking accepted', 'Rajesh Kulkarni confirmed your Shirpur electrical visit.', 'booking_accepted', v_booking1_id, false, now()),
        (v_partner1_id, 'Bank account verified', 'Payouts enabled to SBI ••••4821.', 'payout_update', v_partner1_id, false, now()),
        (v_partner3_id, 'Action required on KYC', 'Re-upload clear Govt ID photo showing full name and birth year.', 'kyc_decision', v_partner3_id, false, now()),
        (v_partner4_id, 'Payout bank under review', 'Name mismatch detected; payouts paused pending Finance check.', 'payout_update', v_partner4_id, false, now())
    on conflict do nothing;

    insert into public.audit_events (actor_id, actor_role, city_id, action, target_table, target_id, metadata)
    values
        (v_ops_id, 'operations', v_shirpur_id, 'partner_verification_approved', 'verification_status', v_partner1_id, jsonb_build_object('environment', v_env))
    on conflict do nothing;
end;
$$;
