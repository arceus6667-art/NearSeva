# NearSeva Environment Setup & Migration Guide

## 1. Environments Overview
NearSeva uses **one Android codebase** and **one Supabase backend architecture**, isolated across three separate projects/environments:

| Environment | `APP_ENV` | Visible UI Banner | Supabase Project & Storage | Synthetic Seed Allowed? |
| :--- | :--- | :--- | :--- | :--- |
| **Development** | `development` | Amber `DEVELOPMENT ENVIRONMENT` banner | Dedicated Dev Supabase + Dev FCM `google-services.json` | Yes (`scripts/seed_dev_staging.sh`) |
| **Staging** | `staging` | Indigo `STAGING ENVIRONMENT` banner | Dedicated Staging Supabase + Staging FCM `google-services.json` | Yes (`scripts/seed_dev_staging.sh`) |
| **Production** | `production` | No banner (clean white/mint UI) | Dedicated Prod Supabase + Prod FCM `google-services.json` | **NEVER** |

## 2. Applying Database Migrations & Edge Functions
All schema changes, RLS policies, private Storage buckets, and Shirpur reference data live in versioned SQL files under `supabase/migrations/`:
1. `0001_initial_schema.sql` — All 17 entities, UTC `timestamptz` columns, indexes, and safe `customer`-only signup trigger.
2. `0002_rls_and_storage_policies.sql` — Zero-trust RLS, `published_partners_view` (public fields only), MFA (`aal2`) + city-scope Operations gates, and private `partner-kyc` / `service-photos` buckets.
3. `0003_production_reference_data.sql` — Approved launch reference data for **Shirpur (Dhule district)** only (`Dhule` and `Jalgaon` remain `is_active = false`).

Deploy migrations and Edge Functions to any environment:
```bash
export NEARSEVA_ENV=development # or staging | production
export SUPABASE_PROJECT_REF=<your-env-project-ref>
./scripts/deploy_migrations.sh
```

## 3. Seeding Synthetic Data (Development & Staging ONLY)
A clean production database contains only schema and approved Shirpur reference rows—displaying helpful empty states until real partners onboard.
To populate synthetic Shirpur users, partner listings, verification results, bookings, and reviews in **development** or **staging**:
```bash
export NEARSEVA_ENV=development # or staging
export DATABASE_URL="postgresql://postgres:<password>@db.<project-ref>.supabase.co:5432/postgres"
./scripts/seed_dev_staging.sh
```
The script explicitly refuses to run if `NEARSEVA_ENV=production` or unset.

## 4. Provisioning Staff Operations & MFA
- Public sign-up (`Mobile OTP` or `Other sign-in options -> Create customer account`) **only** creates a `customer` grant.
- To provision Shirpur Operations staff:
  1. Create or locate the staff user in Supabase Auth.
  2. Insert their `operations` grant scoped to Shirpur (`11111111-1111-4111-8111-111111111001`) via SQL/admin console.
  3. Have the staff member enroll a TOTP authenticator factor in Supabase Auth MFA. Without `aal2`, both `resolve-session` and RLS (`is_operations_for_city`) deny Operations access.

## 5. Running the Android App & Push Notifications
1. Configure secrets in the **AI Studio Secrets panel** (or local `.env`, never committed):
   - `APP_ENV` (`development` | `staging` | `production`)
   - `SUPABASE_URL` (your environment's Supabase project URL)
   - `SUPABASE_ANON_KEY` (your environment's Supabase anon/public key — never place `SUPABASE_SERVICE_ROLE_KEY` in Android!)
   - `FCM_SENDER_ID` (Firebase Cloud Messaging sender ID for that environment)
2. Place the environment's `google-services.json` in `app/google-services.json` for FCM push notifications.
3. Build and run unit/Robolectric tests:
```bash
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```
