# NearSeva — Shirpur Operating & Support Guide

## 1. Launch Market Scope
- **Active City**: Shirpur (Dhule district, Maharashtra, India, Pincode `425405`, Timezone `Asia/Kolkata`).
- **Launch Categories**: Electrical, Plumbing, Carpentry, AC & Appliance Repair, and Beauty & Wellness (**strictly non-medical**).
- **Commission & Pricing Defaults**:
  - Commission: `8.0%` (`800 bps`) of labour + extras, snapshotted per booking (`pricing_rules` v1).
  - Customer Platform Fee: `₹29` (`2900 paise`).
  - Optional Urgency Fee: `₹49` (`4900 paise`) shown only when a partner is available now and `urgency_enabled = true`.
  - Premium Listings & Subscriptions: **Disabled (`false`) for launch** until Play billing classification review completes.

## 2. Staff Provisioning & MFA (`Operations`)
- Public signup and `"Join as a partner"` **never** grant `operations`.
- Staff accounts are provisioned strictly by an existing Owner via `provision_operations_staff` SQL RPC with:
  - Explicit `city_id = 11111111-1111-4111-8111-111111111001` (Shirpur)
  - Split `ops_scopes`: `owner`, `partner_review`, `support`, `finance`, or `configuration`.
  - Mandatory verified TOTP MFA (`aal2`) before RLS or Edge Functions allow any Operations read/write.
- Deactivate departing staff immediately by removing their `role_grants` row or setting `is_active = false`.

## 3. Partner Verification & Payout SOP
1. **Identity Check**: Partner accepts localized consent before submitting KYC. Voluntary Aadhaar remains disabled (`id_route = 'alt_govt_id'`) until UIDAI authorization is registered. Full Aadhaar numbers, OTPs, and biometrics are **never** stored.
2. **Payout Account Check**: Hosted masked account verification (`payout_accounts`). Bank edits pause payouts (`payouts_paused = true`) and name mismatches route to `Finance` review.
3. **Publishing Gate**: `published_partners_view` publishes a partner only when:
   - `phone_verified = true`
   - `verification_status.status = 'approved'`
   - `payout_accounts.status = 'verified'` and `payouts_paused = false`
   - At least 1 active service and availability slot exist
   - `is_suspended = false` and `is_review_sandbox = false`

## 4. Booking Verification, Support & Disputes
- **Shared Reference**: Both customer and partner screens display `booking_token` (`NS-XXXX-YYYY`) for support lookups.
- **Job-Start OTP**: Generated on demand by the customer (`issue-job-otp`), HMAC-SHA256 hashed with server secret, valid 10 minutes, max 5 attempts, one-time use, and invalidated on resend. Never expose OTPs in partner views, push payloads, logs, or exports.
- **Disputes & Cancellations**: Customer cancellations after `accepted`/`en_route`/`arrived` incur `₹49`. Disagreements at completion transition to `disputed` for Shirpur Operations resolution.
- **Account Deletion**: In-app (`request-deletion`) and external portal (`https://nearseva.in/delete-account`) honor active-booking/payout obligations and tax ledger retention rules.
