# NearSeva — Shirpur Local Home-Service Marketplace

NearSeva is a multi-portal Android marketplace (Kotlin + Jetpack Compose) backed by Supabase Auth, PostgreSQL (RLS), Private Storage, Edge Functions, and Firebase Cloud Messaging (FCM).

## Key Features
- **Three Portals, One App**:
  - **Customer**: Home (Shirpur locality selector, service search, category tiles, compact partner cards, IST booking flow), Bookings (timeline + payment summary), Profile (workspace switcher, language selector, "Join as a partner", notification opt-in).
  - **Partner**: Jobs (accept/decline/start/complete), Availability (IST schedule & online toggle), Earnings (INR ledger), Profile (5-step onboarding checklist with Photo Picker KYC upload to Private Storage).
  - **Operations**: City-scoped staff portal (`Shirpur • Dhule District`) gated by server-resolved `operations` role + TOTP MFA (`aal2`) for partner verifications, disputes, serviceability, and audit logs.
- **Trilingual Localization**: Persistent Marathi (`mr`), Hindi (`hi`), and English (`en`) via Jetpack DataStore and bundled `Noto Sans Devanagari` + `Plus Jakarta Sans` fonts.
- **UTC Storage / IST Scheduling**: All backend timestamps stored in UTC; displayed and scheduled in `Asia/Kolkata` (`IST`).

## Docs
- [Environment Setup & Migrations](docs/ENVIRONMENT_SETUP.md)
- [Authorization Test Matrix](docs/AUTHORIZATION_TEST_MATRIX.md)
