# NearSeva — Production Release & Partner Onboarding Verification Report

- **App Name**: `NearSeva`
- **Permanent Application ID**: `com.aistudio.nearseva.shrprx`
- **Version**: `versionCode = 1`, `versionName = "1.0.0"`
- **SDK Targets**: `compileSdk = 36` (Android 16), `targetSdk = 36`, `minSdk = 24`
- **Active Launch Market**: Shirpur (`425405`), Dhule district, Maharashtra (`Asia/Kolkata`)

## 1. Live vs Verified Local Checks
- **Release Hygiene (`scripts/verify_release_hygiene.sh`)**: **PASS**
  - Verified zero prohibited permissions (`READ_SMS`, `RECEIVE_SMS`, `READ_CONTACTS`, `READ_EXTERNAL_STORAGE`, `WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `ACCESS_FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`).
  - Verified zero hardcoded `service_role` keys, OTP bypasses, staging URLs, or synthetic fixtures/seeds inside `app/src/main`.
- **Unit & Robolectric Compose Suite (`gradle :app:testDebugUnitTest`)**: **PASS**
  - `PartnerOnboardingAndPayoutTest` (7 tests): denied KYC consent rejection, disabled voluntary Aadhaar route vs alternate Govt ID, raw Aadhaar/OTP rejection, all 5 identity/bank states (`pending`, `verified`, `action_required`, `rejected`, `under_review`), strict Publish Gate & server-side suspension enforcement, expired booking hold rejection, 8% partner fee preview math, HMAC-verified bank payout callbacks (duplicate deduplication, out-of-order timestamp guard, failure/mismatch Finance escalation, payout pause on bank destination change), plus Robolectric UI checks for `PartnerProfileScreen`, `PartnerJobsScreen`, and `PartnerEarningsScreen`.
  - `AuthorizationSecurityTest` (6 tests), `BookingLifecycleTest` (5 tests), `MarketplaceComplianceTest` (6 tests), `ExampleRobolectricTest` (2 tests), `ExampleUnitTest` (1 test).
- **Android Lint (`gradle :app:lintDebug`) & APK Assembly (`gradle :app:assembleDebug`)**: **PASS**

## 2. Partner Identity, Bank Payouts & Server Controls Implemented
- **Resume-Later Onboarding (`supabase/functions/partner-onboarding`)**: Persists verified phone check, compressed avatar (`service-photos` private bucket), display name, experience years, spoken languages, Shirpur service localities (`service_locality_ids`), per-service `₹/hr` rates (`partner_services` applying to future unconfirmed quotes), weekly IST schedules (`availability`), and one-off IST overrides (`one_off_availability`).
- **Pre-Consent KYC & Voluntary Aadhaar Gate (`supabase/functions/partner-kyc-consent`)**: Displays data shared, purpose, and Govt ID alternatives in English, Marathi, and Hindi before consent. Voluntary Aadhaar remains disabled (`AADHAAR_VERIFICATION_ENABLED != "true"`) until UIDAI AUA/KUA authorization is completed; full Aadhaar numbers, OTPs, biometrics, and raw Aadhaar files are rejected and never stored.
- **Hosted Payout Verification (`start-bank-onboarding`, `bank-payout-webhook`, `payout_events`)**: Stores only masked destination label, provider reference, and verification state; verifies HMAC callback signatures; deduplicates replays; prevents out-of-order regressions; routes `name_mismatch` / failures to Operations Finance review; and pauses new payouts on bank destination change until reverified.
- **Strict Publish Gate & Suspension (`0006` + `0007` + `operations-action` + `create-booking` + `transition-booking`)**: Listings publish and accept bookings only when phone, identity, bank, Operations approval, ≥1 active service, and ≥1 active availability slot pass and `is_suspended = false`. Verified badges render only when approved and unsuspended.

## 3. External Integrations, Contracts & Credentials Required for Live Production
The following external items cannot be exercised live inside this build container and must be provisioned by the NearSeva operator prior to public production traffic:
1. **Identity / KYC Provider & UIDAI Approval**:
   - Regulated alternate-ID KYC verification provider API contract & credentials in Supabase Edge Function secrets.
   - UIDAI AUA/KUA registration, licensing, and `AADHAAR_VERIFICATION_ENABLED=true` approval before ever exposing voluntary Aadhaar verification.
2. **Regulated Payout Bank Verification & Checkout Provider**:
   - Approved payout provider credentials (`PAYOUT_PROVIDER_API_KEY`, `PAYOUT_WEBHOOK_SECRET`) for live hosted bank verification and webhook settlement, plus merchant onboarding (`live_checkout_enabled`) before live in-app payment collection.
3. **Environment Secrets, Database Migrations & Upload Signing**:
   - Separate `development`, `staging`, and `production` Supabase projects with `supabase/migrations/0001` through `0007` applied; deploy all Edge Functions with `SUPABASE_SERVICE_ROLE_KEY`, `JOB_OTP_HMAC_SECRET`, and `PAYMENT_WEBHOOK_SECRET`. Never run `supabase/seed/seed_dev_staging.sql` in production.
   - Configure `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `FCM_SENDER_ID`, `google-services.json`, DLT SMS OTP templates, and Play Console upload keystore (`KEYSTORE_PATH`, `STORE_PASSWORD`, `KEY_PASSWORD`) in CI/Secrets before signing `NearSeva-1.0.0.apk` and `NearSeva-1.0.0.aab`.
   - Run physical-device / emulator APK sideload and `bundletool` AAB verification outside this headless container.
