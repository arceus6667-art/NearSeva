# NearSeva — Google Play Console Submission & Review Package

## 1. App Identity & Build Configuration
- **App Title (<= 30 chars)**: `NearSeva`
- **Permanent Application ID**: `com.aistudio.nearseva.shrprx`
- **Target / Compile SDK**: Android 16 (API 36)
- **Min SDK**: API 24
- **16 KB Page Size Compatibility**: `android.packaging.jniLibs.useLegacyPackaging = false` configured in `app/build.gradle.kts`.
- **Signing & Play App Signing**:
  - Release `.aab` is signed with the Play Upload Key (`KEYSTORE_PATH` / `upload` alias). End-user installations delivered via Google Play use the **Play App Signing Certificate**.
  - Sideload testing `.apk` (`NearSeva-<version>.apk`) is signed with the expected upload/sideload signing key and distributed privately with its SHA-256 checksum.

## 2. Play Console Store Listing Focus
- Public store listing title, description, and screenshots focus strictly on the **Customer** (Shirpur home-service discovery & booking) and **Partner** (rate/schedule management & onboarding) experiences.
- **Beauty & Wellness** is clearly labeled **Non-Medical Wellness Only** in store copy and UI.
- **No synthetic/placeholder listings**: Public catalog shows approved real partners or an honest empty state for localities without published partners yet.

## 3. App Access (Play Review Instructions)
- Because Operations is restricted and live OTP relies on mobile/SMS, reviewers should be supplied with **dedicated, temporary, revocable review credentials** exclusively inside **Play Console -> App Access** (never committed to git, APK strings, or public repos).
- Recommended Play Review setup:
  1. Provision a dedicated review account in an isolated `is_review_sandbox = true` environment slice (so review listings never appear in `published_partners_view` for real Shirpur customers).
  2. Supply email/password credentials via Play Console **App Access** (unlocked via the unbranded `"Other sign-in options"` section on `"Sign in"`).
  3. Revoke/rotate review credentials immediately after Play review completes.

## 4. Permissions & Sensitive APIs Declaration
Declared in `app/src/main/AndroidManifest.xml` (least privilege):
- `INTERNET`, `ACCESS_NETWORK_STATE` (install-time): Supabase Auth/REST/Edge Functions & FCM.
- `POST_NOTIFICATIONS` (runtime): Booking request/acceptance/status alerts.
- `ACCESS_COARSE_LOCATION` (optional runtime): Detecting whether customer is in Shirpur (`425405`) or optional partner en-route foreground sharing. **Never required** to browse or book; manual locality entry always works.
- **Zero Prohibited Permissions**: No `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_SMS`, `READ_CONTACTS`, `ACCESS_FINE_LOCATION`, or `ACCESS_BACKGROUND_LOCATION`. Media selection uses the zero-permission Android Photo Picker (`PickVisualMedia`).

## 5. Data Safety, Privacy Policy & Account Deletion
- **Privacy Policy URL (required in Play Console)**: `https://nearseva.in/privacy`
- **External Web Account Deletion URL (required in Play Console)**: `https://nearseva.in/delete-account`
- **In-App Account Deletion**: Available in `Profile -> Support, Policies & Account Deletion` and on `Sign in`.
- **Data Collected**: Phone/email authentication identifiers, Shirpur locality & booking service addresses (released to partner only after booking acceptance), optional compressed Govt ID image in private `partner-kyc` storage (with localized consent), masked payout account status, booking ledger amounts (paise), and FCM device token.
- **Data Never Collected/Stored**: Full Aadhaar numbers, Aadhaar OTPs, Aadhaar biometrics, job-start OTP plaintext in logs/analytics.
- **Encryption**: TLS 1.2+ in transit; encrypted DataStore/private bucket storage at rest; users may request deletion subject to active booking/payout completion and statutory tax/ledger retention.

## 6. Target Audience, Content Rating & Monetization
- **Target Audience**: 18+ (marketplace service bookings and independent partner payouts).
- **Content Rating**: Everyone / 3+ or Teen per questionnaire (no user-to-user unmoderated media; verified 1-review-per-booking + Report & Block + Operations moderation queue).
- **Ads / Play Billing**: No third-party ad SDKs. Premium partner listings & subscriptions are disabled (`false`) at launch.
