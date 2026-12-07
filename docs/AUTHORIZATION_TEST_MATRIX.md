# NearSeva Authorization Test Matrix

All access rules are enforced at **three layers**:
1. **PostgreSQL Row-Level Security & Storage Policies** (`0002_rls_and_storage_policies.sql`)
2. **Supabase Edge Functions** (`_shared/auth.ts`, `resolve-session`, `create-booking`, `transition-booking`, `partner-onboarding`, `operations-action`)
3. **Android Client Guards & Deep-Link Router** (`AccessGuard.kt`, `OperationsPortalScreen`)

| Resource / Action | Anonymous | Customer (Own) | Customer (Other User) | Partner (Own) | Ops (No MFA `aal1`) | Ops (`aal2` Shirpur) | Ops (`aal2` Other City) |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Cities / Localities / Categories (Published)** | Read | Read | Read | Read | Read | Read / Write | Read / Write (own city) |
| **`published_partners_view` (Public fields only)** | Read | Read | Read | Read | Read | Read | Read |
| **Private `profiles` / `role_grants`** | **Deny** | Read/Update Own (`profiles` only) | **Deny** | Read Own | Read Own | Read Shirpur | **Deny** Shirpur |
| **Self-elevate `role_grants` to `operations`** | **Deny** | **Deny** | **Deny** | **Deny** | **Deny** | **Deny** (server/SQL only) | **Deny** |
| **Onboard as Partner (`partner-onboarding`)** | **Deny** | Allowed (`draft`/`submitted` only) | **Deny** | Allowed | Allowed | Allowed | Allowed |
| **Approve / Reject `verification_status`** | **Deny** | **Deny** | **Deny** | **Deny** | **Deny** (`aal2` required) | **Allow** (Shirpur) | **Deny** (city scope) |
| **Private Storage (`partner-kyc`)** | **Deny** | **Deny** | **Deny** | Upload/Read Own Prefix | **Deny** | Read (`aal2`) | Scope-checked |
| **`bookings` / `booking_events` / `payment_events`** | **Deny** | Read/Create Own | **Deny** | Read/Transition Assigned | **Deny** Ops Read | Read/Override Shirpur | **Deny** Shirpur |
| **`disputes`** | **Deny** | Read/Create Own | **Deny** | Read/Create Assigned | **Deny** | Read/Resolve Shirpur | **Deny** Shirpur |
| **`audit_events`** | **Deny** | **Deny** | **Deny** | **Deny** | **Deny** | Read Shirpur (Immutable) | **Deny** Shirpur |
| **Deep Link `nearseva://app/operations`** | Redirect Sign-In | **Permission Denied** | **Permission Denied** | **Permission Denied** | **MFA Challenge** | **Allow** | **Permission Denied** |

## Automated Verification in Repository
`AuthorizationSecurityTest.kt` (Robolectric + Compose UI Test) verifies:
- Anonymous sessions are denied `Operations`, `Partner`, cross-user bookings, and `nearseva://app/operations`.
- Customer sessions are denied `Operations`, `Partner`, another customer's bookings, self-elevation to `operations`/`partner`, and `nearseva://app/operations`.
- Dual `customer` + `partner` sessions can switch between `Customer` and `Partner` workspaces under the same identity.
- Staff `Operations` sessions without `aal2` MFA are blocked until MFA completes, and city-scoped staff cannot cross into another city.
- `OperationsPortalScreen` renders `permission_denied_card` and omits `operations_portal_root` when accessed by an unauthorized session.
