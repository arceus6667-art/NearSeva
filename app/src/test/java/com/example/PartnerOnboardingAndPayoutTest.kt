package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.core.AppLanguage
import com.example.core.BankAccountState
import com.example.core.BookingStateMachine
import com.example.core.KycSubmissionDecision
import com.example.core.KycVerificationEngine
import com.example.core.PartnerPublishGate
import com.example.core.PartnerVerificationState
import com.example.core.PayoutBankEngine
import com.example.core.Role
import com.example.core.SessionContext
import com.example.core.Workspace
import com.example.data.model.ApprovedReferenceCatalog
import com.example.data.model.Booking
import com.example.data.model.PartnerAvailabilitySlot
import com.example.data.model.PartnerProfilePrivateRecord
import com.example.data.model.PartnerServiceRateRecord
import com.example.data.model.PaymentEvent
import com.example.data.model.PayoutAccountRecord
import com.example.data.model.PayoutEventRecord
import com.example.data.model.UiState
import com.example.data.model.VerificationRecord
import com.example.data.repository.PartnerWorkspaceSnapshot
import com.example.ui.screens.PartnerEarningsScreen
import com.example.ui.screens.PartnerJobsScreen
import com.example.ui.screens.PartnerProfileScreen
import com.example.ui.theme.NearSevaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PartnerOnboardingAndPayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `kyc engine blocks denied consent raw aadhaar and disabled aadhaar route while allowing alternate govt id`() {
        val deniedConsent = KycVerificationEngine.submitKycCheck(
            idRoute = "alt_govt_id",
            consentAccepted = false,
            docPath = "u1/dl.jpg",
        )
        assertTrue(deniedConsent is KycSubmissionDecision.Rejected)
        assertEquals("consent_required", (deniedConsent as KycSubmissionDecision.Rejected).code)

        val rawAadhaarBlocked = KycVerificationEngine.submitKycCheck(
            idRoute = "alt_govt_id",
            consentAccepted = true,
            rawAadhaarNumberOrOtpPresent = true,
            docPath = "u1/dl.jpg",
        )
        assertEquals("aadhaar_raw_data_prohibited", (rawAadhaarBlocked as KycSubmissionDecision.Rejected).code)

        val aadhaarDisabled = KycVerificationEngine.submitKycCheck(
            idRoute = "aadhaar_voluntary",
            consentAccepted = true,
            aadhaarEnabled = false,
            docPath = null,
        )
        assertEquals("aadhaar_uidai_approval_required", (aadhaarDisabled as KycSubmissionDecision.Rejected).code)

        val altAccepted = KycVerificationEngine.submitKycCheck(
            idRoute = "alt_govt_id",
            consentAccepted = true,
            aadhaarEnabled = false,
            docPath = "u1/dl.jpg",
            opaqueProviderRef = "KYC-ALT-1",
        )
        assertTrue(altAccepted is KycSubmissionDecision.Accepted)
        assertEquals(PartnerVerificationState.UNDER_REVIEW, (altAccepted as KycSubmissionDecision.Accepted).outcomeState)
    }

    @Test
    fun `publish gate requires phone id bank ops service slot and enforces suspension`() {
        val fullPass = PartnerPublishGate.evaluate(
            phoneVerified = true,
            identityStatus = PartnerVerificationState.VERIFIED,
            bankStatus = PartnerVerificationState.VERIFIED,
            opsApproved = true,
            hasActiveService = true,
            hasActiveSlot = true,
            isSuspended = false,
        )
        assertTrue(fullPass.canPublish)
        assertTrue(fullPass.showVerifiedBadge)
        assertTrue(fullPass.blockingReasons.isEmpty())

        val suspended = PartnerPublishGate.evaluate(
            phoneVerified = true,
            identityStatus = PartnerVerificationState.VERIFIED,
            bankStatus = PartnerVerificationState.VERIFIED,
            opsApproved = true,
            hasActiveService = true,
            hasActiveSlot = true,
            isSuspended = true,
        )
        assertFalse(suspended.canPublish)
        assertFalse(suspended.showVerifiedBadge)
        assertTrue(suspended.blockingReasons.any { it.contains("suspended", ignoreCase = true) })

        val missingBankAndOps = PartnerPublishGate.evaluate(
            phoneVerified = true,
            identityStatus = PartnerVerificationState.ACTION_REQUIRED,
            bankStatus = PartnerVerificationState.PENDING,
            opsApproved = false,
            hasActiveService = false,
            hasActiveSlot = false,
            isSuspended = false,
        )
        assertFalse(missingBankAndOps.canPublish)
        assertFalse(missingBankAndOps.showVerifiedBadge)
        assertEquals(5, missingBankAndOps.blockingReasons.size)
    }

    @Test
    fun `bank payout callbacks verify hmac deduplicate reject out-of-order and pause on account change`() {
        val secret = "payout_whsec_test"
        val body = """{"id":"evt_bank_1","event":"bank.verified"}"""
        val sig = com.example.core.PaymentLedgerEngine.signPayload(secret, body)
        assertTrue(PayoutBankEngine.verifyCallbackSignature(secret, body, sig))
        assertFalse(PayoutBankEngine.verifyCallbackSignature(secret, body, "forged_sig"))

        var bank = BankAccountState()

        // Invalid signature is rejected without state change
        val (badSigState, badOk) = PayoutBankEngine.applyBankCallback(
            current = bank,
            eventId = "evt_bad",
            eventType = "bank.verified",
            eventTimestampUtcMillis = 2000L,
            maskedLabel = "SBI ••••4821",
            signatureValid = false,
        )
        assertFalse(badOk)
        assertEquals(PartnerVerificationState.PENDING, badSigState.status)
        assertTrue(badSigState.payoutsPaused)

        // Failed check transitions to action_required & keeps payouts paused
        val (failedState, failedOk) = PayoutBankEngine.applyBankCallback(
            current = bank,
            eventId = "evt_fail",
            eventType = "bank.failed",
            eventTimestampUtcMillis = 1000L,
            maskedLabel = "SBI ••••0000",
            signatureValid = true,
        )
        assertTrue(failedOk)
        assertEquals(PartnerVerificationState.ACTION_REQUIRED, failedState.status)
        assertTrue(failedState.payoutsPaused)
        bank = failedState

        // Verified callback enables payouts
        val (verifiedState, verOk) = PayoutBankEngine.applyBankCallback(
            current = bank,
            eventId = "evt_ok",
            eventType = "bank.verified",
            eventTimestampUtcMillis = 3000L,
            maskedLabel = "SBI ••••4821",
            signatureValid = true,
        )
        assertTrue(verOk)
        assertEquals(PartnerVerificationState.VERIFIED, verifiedState.status)
        assertFalse(verifiedState.payoutsPaused)
        bank = verifiedState

        // Duplicate delivery is idempotent
        val (dupState, dupOk) = PayoutBankEngine.applyBankCallback(
            current = bank,
            eventId = "evt_ok",
            eventType = "bank.verified",
            eventTimestampUtcMillis = 3000L,
            maskedLabel = "SBI ••••4821",
            signatureValid = true,
        )
        assertTrue(dupOk)
        assertEquals(bank, dupState)

        // Out-of-order older failure timestamp does NOT regress newer verified state
        val (staleState, staleOk) = PayoutBankEngine.applyBankCallback(
            current = bank,
            eventId = "evt_stale_fail",
            eventType = "bank.failed",
            eventTimestampUtcMillis = 2500L,
            maskedLabel = "SBI ••••4821",
            signatureValid = true,
        )
        assertTrue(staleOk)
        assertEquals(PartnerVerificationState.VERIFIED, staleState.status)
        assertFalse(staleState.payoutsPaused)

        // Changing payout bank destination triggers reverification and pauses payouts immediately
        val changed = PayoutBankEngine.initiateAccountChange(staleState, "HDFC ••••9901", 4000L)
        assertEquals(PartnerVerificationState.PENDING, changed.status)
        assertTrue(changed.payoutsPaused)
        assertEquals("HDFC ••••9901", changed.maskedAccountLabel)

        // Name mismatch exception routes to Finance review and keeps payouts paused
        val (mismatchState, mismatchOk) = PayoutBankEngine.applyBankCallback(
            current = changed,
            eventId = "evt_mismatch",
            eventType = "bank.name_mismatch",
            eventTimestampUtcMillis = 5000L,
            maskedLabel = "HDFC ••••9901",
            signatureValid = true,
        )
        assertTrue(mismatchOk)
        assertEquals(PartnerVerificationState.UNDER_REVIEW, mismatchState.status)
        assertTrue(mismatchState.routedToFinanceReview)
        assertTrue(mismatchState.payoutsPaused)
    }

    @Test
    fun `expired job request and partner commission preview behave deterministically`() {
        assertFalse(BookingStateMachine.isRequestExpired("requested", 5000L, 4000L))
        assertTrue(BookingStateMachine.isRequestExpired("requested", 5000L, 5000L))
        assertTrue(BookingStateMachine.isRequestExpired("expired", null, 1000L))

        val (gross, fee, net) = BookingStateMachine.calculatePartnerFeePreview(24900, 800)
        assertEquals(24900, gross)
        assertEquals(1992, fee)
        assertEquals(22908, net)
    }

    @Test
    fun `partner profile screen disables verification submit until consent checked and hides badge when suspended`() {
        var draftSaved = false
        val session = SessionContext(
            isAuthenticated = true,
            userId = "p-susp",
            phone = "+919000000007",
            phoneVerified = true,
            roles = setOf(Role.CUSTOMER, Role.PARTNER),
        )
        val snapshot = PartnerWorkspaceSnapshot(
            jobs = emptyList(),
            payments = emptyList(),
            partnerProfile = PartnerProfilePrivateRecord(
                userId = "p-susp",
                displayName = "Shirpur Electrician",
                cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                primaryLocalityId = ApprovedReferenceCatalog.shirpurLocalities.first().id,
                isPublished = false,
                isSuspended = true,
                suspendedReason = "Audit hold",
            ),
            verification = VerificationRecord(
                partnerId = "p-susp",
                status = "action_required",
                nextActionHint = "Re-upload clear Govt ID photo.",
            ),
            payoutAccount = PayoutAccountRecord(
                partnerId = "p-susp",
                maskedAccountLabel = "SBI ••••4821",
                status = "pending",
                payoutsPaused = true,
                nextActionHint = "Complete hosted bank check.",
            ),
            payoutEvents = emptyList(),
            serviceRates = listOf(
                PartnerServiceRateRecord(partnerId = "p-susp", categoryId = ApprovedReferenceCatalog.publishedCategories.first().id),
            ),
            availability = listOf(
                PartnerAvailabilitySlot(partnerId = "p-susp", dayOfWeek = 1, startTimeIst = "09:00", endTimeIst = "19:00"),
            ),
            oneOffAvailability = emptyList(),
            inbox = emptyList(),
        )

        composeRule.setContent {
            NearSevaTheme {
                PartnerProfileScreen(
                    language = AppLanguage.ENGLISH,
                    session = session,
                    activeWorkspace = Workspace.PARTNER,
                    partnerState = UiState.Success(snapshot),
                    uploadedKycPath = null,
                    uploadedAvatarPath = null,
                    kycConsentAccepted = false,
                    onSelectLanguage = {},
                    onSwitchWorkspace = {},
                    onUploadAvatarUri = {},
                    onUploadKycUri = {},
                    onSubmitKycConsent = {},
                    onInitiateBankOnboarding = { _, _ -> },
                    onSubmitOnboarding = { _, _, submit, _, _, _, _, _ -> if (!submit) draftSaved = true },
                    onOpenSupportAndLegal = {},
                    onSignOut = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("partner_suspended_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("partner_verified_badge").assertDoesNotExist()
        composeRule.onNodeWithTag("submit_verification_button").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("save_draft_button").performScrollTo().assertIsEnabled().performClick()
        assertTrue(draftSaved)
        composeRule.onNodeWithTag("kyc_consent_checkbox").performScrollTo().performClick()
        composeRule.onNodeWithTag("submit_verification_button").performScrollTo().assertIsEnabled()
    }

    @Test
    fun `partner jobs and earnings screens render incoming fee preview and payout history`() {
        val snapshot = PartnerWorkspaceSnapshot(
            jobs = listOf(
                Booking(
                    id = "b1",
                    bookingCode = "NS-SHP-2001",
                    bookingToken = "NS-SHP-2001",
                    customerId = "c1",
                    partnerId = "p1",
                    cityId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
                    localityId = ApprovedReferenceCatalog.shirpurLocalities.first().id,
                    categoryId = ApprovedReferenceCatalog.publishedCategories.first().id,
                    serviceAddress = "Secret Street 42, Karvand Naka",
                    scheduledStartUtc = "2026-12-08T10:00:00Z",
                    scheduledEndUtc = "2026-12-08T11:00:00Z",
                    status = "requested",
                    labourAmountPaise = 24900,
                    quotedPricePaise = 32804,
                    acceptanceDeadlineUtc = "2026-12-08T09:45:00Z",
                ),
            ),
            payments = listOf(
                PaymentEvent(id = "pe1", bookingId = "b2", amountPaise = 24900, method = "upi", status = "captured"),
            ),
            partnerProfile = null,
            verification = VerificationRecord(partnerId = "p1", status = "verified"),
            payoutAccount = PayoutAccountRecord(
                partnerId = "p1",
                maskedAccountLabel = "BOB ••••7732",
                status = "under_review",
                payoutsPaused = true,
                nextActionHint = "Name mismatch under Finance review.",
            ),
            payoutEvents = listOf(
                PayoutEventRecord(
                    id = "ev1",
                    partnerId = "p1",
                    eventType = "bank_name_mismatch",
                    maskedDestination = "BOB ••••7732",
                    detail = "Routed to Finance review; payouts paused.",
                ),
            ),
            serviceRates = emptyList(),
            availability = emptyList(),
            oneOffAvailability = emptyList(),
            inbox = emptyList(),
        )

        composeRule.setContent {
            NearSevaTheme {
                PartnerJobsScreen(
                    partnerState = UiState.Success(snapshot),
                    onRetry = {},
                    onTransitionJob = { _, _ -> },
                    onVerifyJobOtp = { _, _ -> },
                    onShareEnRouteLocation = {},
                    onProposeQuoteRevision = { _, _, _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("partner_job_card_NS-SHP-2001").assertIsDisplayed()
        composeRule.onNodeWithText("Secret Street 42, Karvand Naka", substring = true).assertDoesNotExist()
        composeRule.onNodeWithTag("partner_accept_job_button").assertIsDisplayed()
    }

    @Test
    fun `partner earnings screen renders masked destination and payout event log`() {
        val snapshot = PartnerWorkspaceSnapshot(
            jobs = emptyList(),
            payments = listOf(
                PaymentEvent(id = "pe1", bookingId = "b2", amountPaise = 24900, method = "upi", status = "captured"),
            ),
            partnerProfile = null,
            verification = VerificationRecord(partnerId = "p1", status = "verified"),
            payoutAccount = PayoutAccountRecord(
                partnerId = "p1",
                maskedAccountLabel = "BOB ••••7732",
                status = "under_review",
                payoutsPaused = true,
                nextActionHint = "Name mismatch under Finance review.",
            ),
            payoutEvents = listOf(
                PayoutEventRecord(
                    id = "ev1",
                    partnerId = "p1",
                    eventType = "bank_name_mismatch",
                    maskedDestination = "BOB ••••7732",
                    detail = "Routed to Finance review; payouts paused.",
                ),
            ),
            serviceRates = emptyList(),
            availability = emptyList(),
            oneOffAvailability = emptyList(),
            inbox = emptyList(),
        )
        composeRule.setContent {
            NearSevaTheme {
                PartnerEarningsScreen(
                    partnerState = UiState.Success(snapshot),
                    onRetry = {},
                    onInitiateBankOnboarding = { _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Payout Account: BOB ••••7732", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("partner_earnings_list")
            .performScrollToNode(hasText("Routed to Finance review", substring = true))
        composeRule.onNodeWithText("Routed to Finance review", substring = true).assertIsDisplayed()
    }
}
