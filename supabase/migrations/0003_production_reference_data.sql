-- NearSeva Migration 0003: Approved Production Reference Data ONLY
-- Zero synthetic users, partners, bookings, photos, or reviews.
-- Launches ONLY Shirpur (Dhule District) as active; other cities remain configurable (is_active = false).

insert into public.cities (id, slug, name_en, name_mr, name_hi, district, state, timezone, is_active)
values
    ('11111111-1111-4111-8111-111111111001', 'shirpur', 'Shirpur', 'शिरपूर', 'शिरपुर', 'Dhule', 'Maharashtra', 'Asia/Kolkata', true),
    ('11111111-1111-4111-8111-111111111002', 'dhule', 'Dhule', 'धुळे', 'धुले', 'Dhule', 'Maharashtra', 'Asia/Kolkata', false),
    ('11111111-1111-4111-8111-111111111003', 'jalgaon', 'Jalgaon', 'जळगाव', 'जलगांव', 'Jalgaon', 'Maharashtra', 'Asia/Kolkata', false)
on conflict (slug) do update set
    is_active = excluded.is_active,
    name_en = excluded.name_en,
    name_mr = excluded.name_mr,
    name_hi = excluded.name_hi;

insert into public.localities (id, city_id, slug, name_en, name_mr, name_hi, pincode, is_serviceable)
values
    ('22222222-2222-4222-8222-222222222001', '11111111-1111-4111-8111-111111111001', 'karvand-naka', 'Karvand Naka', 'करवंद नाका', 'करवंद नाका', '425405', true),
    ('22222222-2222-4222-8222-222222222002', '11111111-1111-4111-8111-111111111001', 'nimzari-naka', 'Nimzari Naka', 'निमझरी नाका', 'निमझरी नाका', '425405', true),
    ('22222222-2222-4222-8222-222222222003', '11111111-1111-4111-8111-111111111001', 'main-road-market', 'Main Road & Market Yard', 'मेन रोड आणि मार्केट यार्ड', 'मेन रोड और मार्केट यार्ड', '425405', true),
    ('22222222-2222-4222-8222-222222222004', '11111111-1111-4111-8111-111111111001', 'shivaji-nagar', 'Shivaji Nagar', 'शिवाजी नगर', 'शिवाजी नगर', '425405', true),
    ('22222222-2222-4222-8222-222222222005', '11111111-1111-4111-8111-111111111001', 'patel-nagar', 'Patel Nagar', 'पटेल नगर', 'पटेल नगर', '425405', true),
    ('22222222-2222-4222-8222-222222222006', '11111111-1111-4111-8111-111111111001', 'varvade-road', 'Varvade Road', 'वरवाडे रोड', 'वरवाडे रोड', '425405', true)
on conflict (city_id, slug) do nothing;

-- Launch categories: Electrical, Plumbing, Carpentry, AC & Appliance Repair, and Beauty & Wellness (non-medical)
insert into public.categories (id, slug, name_en, name_mr, name_hi, icon_key, base_price_paise, sort_order, is_published)
values
    ('33333333-3333-4333-8333-333333333001', 'electrical', 'Electrical', 'इलेक्ट्रिकल', 'इलेक्ट्रिकल', 'bolt', 19900, 1, true),
    ('33333333-3333-4333-8333-333333333002', 'plumbing', 'Plumbing', 'प्लंबिंग', 'प्लंबिंग', 'plumbing', 24900, 2, true),
    ('33333333-3333-4333-8333-333333333005', 'carpentry', 'Carpentry', 'सुतारकाम', 'बढ़ईगीरी', 'carpenter', 29900, 3, true),
    ('33333333-3333-4333-8333-333333333003', 'ac-appliance', 'AC & Appliance Repair', 'एसी आणि उपकरण दुरुस्ती', 'एसी और उपकरण मरम्मत', 'ac_unit', 39900, 4, true),
    ('33333333-3333-4333-8333-333333333009', 'beauty-wellness', 'Beauty & Wellness (Non-Medical)', 'सौंदर्य आणि वेलनेस (गैर-वैद्यकीय)', 'ब्यूटी और वेलनेस (गैर-चिकित्सीय)', 'spa', 49900, 5, true)
on conflict (slug) do update set
    name_en = excluded.name_en,
    name_mr = excluded.name_mr,
    name_hi = excluded.name_hi,
    icon_key = excluded.icon_key,
    base_price_paise = excluded.base_price_paise,
    sort_order = excluded.sort_order,
    is_published = excluded.is_published;

-- Enable launch serviceability matrix for Shirpur localities & published categories
insert into public.serviceability (city_id, locality_id, category_id, is_enabled, launch_date)
select l.city_id, l.id, c.id, true, current_date
from public.localities l
cross join public.categories c
where l.city_id = '11111111-1111-4111-8111-111111111001'
  and l.is_serviceable = true
  and c.is_published = true
on conflict (city_id, locality_id, category_id) do nothing;
