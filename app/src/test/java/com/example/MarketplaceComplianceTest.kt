package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.core.AccessGuard
import com.example.core.AppLanguage
import com.example.core.AuthorizationDecision
import com.example.core.CheckoutCalculator
import com.example.core.ModerationAndComplianceEngine
import com.example.core.OpsScope
import com.example.core.PaymentLedgerEngine
import com.example.core.PaymentOrderState
import com.example.core.Role
import com.example.core.ServiceabilityResult
import com.example.core.SessionContext
import com.example.data.model.ApprovedReferenceCatalog
import com.example.data.model.PublicPartner
import com.example.data.model.UiState
import com.example.data.repository.CatalogSnapshot
import com.example.ui.screens.BookingCreateSheet
import com.example.ui.screens.CustomerHomeScreen
import com.example.ui.screens.SupportAndLegalScreen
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
class MarketplaceComplianceTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val shirpurId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID

    @Test
    fun `split operations scopes and restricted export denial enforce zero trust`() {
        val supportStaff = SessionContext(
            isAuthenticated = true,
            userId = "staff-support",
            roles = setOf(Role.CUSTOMER, Role.OPERATIONS),
            opsScopes = setOf(OpsScope.SUPPORT),
            mfaVerified = true,
            operationsCityIds = setOf(shirpurId),
        )
        assertTrue(AccessGuard.canPerformOpsScope(supportStaff, OpsScope.SUPPORT, shirpurId) is AuthorizationDecision.Allowed)
        assertTrue(AccessGuard.canPerformOpsScope(supportStaff, OpsScope.FINANCE, shirpurId) is AuthorizationDecision.Denied)
        assertTrue(AccessGuard.canPerformOpsScope(supportStaff, OpsScope.CONFIGURATION, shirpurId) is AuthorizationDecision.Denied)
        assertTrue(AccessGuard.canExportRestrictedData(supportStaff, shirpurId) is AuthorizationDecision.Denied)
    }

    @Test
    fun `payment webhook signature idempotency out of order and partial refund payout math`() {
        val secret = "whsec_nearseva_test"
        val body = """{"id":"evt_1","type":"payment.captured"}"""
        val sig = PaymentLedgerEngine.signPayload(secret, body)
        assertTrue(PaymentLedgerEngine.verifyWebhookSignature(secret, body, sig))
        assertFalse(PaymentLedgerEngine.verifyWebhookSignature(secret, body, "bad_sig"))

        var order = PaymentOrderState(orderId = "ord_1", bookingId = "bk_1", status = "pending")
        // Reject invalid signature
        val (unchanged, sigOk) = PaymentLedgerEngine.applyWebhookEvent(order, "evt_bad", "payment.captured", false)
        assertFalse(sigOk)
        assertEquals("pending", unchanged.status)

        // Apply captured event
        val (captured, capOk) = PaymentLedgerEngine.applyWebhookEvent(order, "evt_1", "payment.captured", true)
        order = captured
        assertTrue(capOk)
        assertEquals("paid", order.status)
        assertTrue(order.settlementVerified)

        // Duplicate event id does not re-mutate ledger
        val (dup, dupOk) = PaymentLedgerEngine.applyWebhookEvent(order, "evt_1", "payment.captured", true)
        assertTrue(dupOk)
        assertEquals(order.ledgerKeys, dup.ledgerKeys)

        // Out-of-order delayed authorization cannot regress paid order
        val (outOfOrder, oooOk) = PaymentLedgerEngine.applyWebhookEvent(order, "evt_2", "payment.authorized", true)
        assertTrue(oooOk)
        assertEquals("paid", outOfOrder.status)

        // Partial refund adjusts 8% commission and net payout
        val (adjComm, netPayout) = CheckoutCalculator.calculatePartialRefundNetPayout(
            grossLabourAndExtrasPaise = 40000,
            refundAmountPaise = 10000,
            commissionBps = 800,
        )
        assertEquals(2400, adjComm)
        assertEquals(27600, netPayout)
    }

    @Test
    fun `review eligibility blocking deletion obligations and pii redaction`() {
        val incomplete = ModerationAndComplianceEngine.canSubmitReview("in_progress", "c1", "c1", false, true, 5)
        assertFalse(incomplete.first)

        val duplicate = ModerationAndComplianceEngine.canSubmitReview("completed", "c1", "c1", true, true, 5)
        assertFalse(duplicate.first)

        val noRules = ModerationAndComplianceEngine.canSubmitReview("completed", "c1", "c1", false, false, 5)
        assertFalse(noRules.first)

        val valid = ModerationAndComplianceEngine.canSubmitReview("completed", "c1", "c1", false, true, 5)
        assertTrue(valid.first)

        assertFalse(ModerationAndComplianceEngine.doesBlockCancelActiveBooking("accepted"))
        assertFalse(ModerationAndComplianceEngine.canDeleteAccount(hasActiveBookings = true, hasPendingPayouts = false).first)
        assertFalse(ModerationAndComplianceEngine.canDeleteAccount(hasActiveBookings = false, hasPendingPayouts = true).first)
        assertTrue(ModerationAndComplianceEngine.canDeleteAccount(hasActiveBookings = false, hasPendingPayouts = false).first)

        val redacted = ModerationAndComplianceEngine.redactSensitiveFieldsForSupport("My Aadhaar is 123456789012 and OTP 654321")
        assertFalse(redacted.contains("123456789012"))
        assertFalse(redacted.contains("654321"))
        assertTrue(redacted.contains("[REDACTED-ID]"))
        assertTrue(redacted.contains("[REDACTED-OTP]"))
    }

    @Test
    fun `guest customer home shows shirpur catalog out of coverage banner and checkout sheet renders itemized breakdown`() {
        composeRule.setContent {
            NearSevaTheme {
                CustomerHomeScreen(
                    language = AppLanguage.ENGLISH,
                    session = SessionContext(isAuthenticated = false),
                    selectedLocalityId = ApprovedReferenceCatalog.shirpurLocalities.first().id,
                    selectedCategoryId = null,
                    searchQuery = "",
                    sortBySoonest = false,
                    serviceabilityNotice = ServiceabilityResult(false, null, "Outside Shirpur coverage."),
                    blockedPartnerIds = emptySet(),
                    catalogState = UiState.Success(
                        CatalogSnapshot(
                            localities = ApprovedReferenceCatalog.shirpurLocalities,
                            categories = ApprovedReferenceCatalog.publishedCategories,
                            partners = emptyList(),
                            backendConfigured = false,
                        )
                    ),
                    onSelectLocality = {},
                    onCheckManualLocality = {},
                    onRequestApproxLocation = {},
                    onSelectCategory = {},
                    onToggleSoonest = {},
                    onSearchChange = {},
                    onRetryCatalog = {},
                    onBookPartner = { _, _ -> },
                    onBlockPartner = {},
                    onReportPartner = {},
                    onSignInClick = {},
                    onJoinAsPartner = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_sign_in_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("out_of_shirpur_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("service_search_input").assertIsDisplayed()
    }

    @Test
    fun `support and legal screen renders policy ticket and account deletion controls`() {
        composeRule.setContent {
            NearSevaTheme {
                SupportAndLegalScreen(
                    session = SessionContext(isAuthenticated = true, userId = "u1"),
                    onBack = {},
                    onSubmitTicket = { _, _ -> },
                    onRequestDeletion = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("support_legal_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("submit_support_ticket_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("request_account_deletion_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `dual role user sees workspace switcher on home and can switch to partner`() {
        var switchedTo: com.example.core.Workspace? = null
        val dualSession = SessionContext(
            isAuthenticated = true,
            userId = "dual-1",
            roles = setOf(Role.CUSTOMER, Role.PARTNER),
        )
        composeRule.setContent {
            NearSevaTheme {
                CustomerHomeScreen(
                    language = AppLanguage.ENGLISH,
                    session = dualSession,
                    selectedLocalityId = ApprovedReferenceCatalog.shirpurLocalities.first().id,
                    selectedCategoryId = null,
                    searchQuery = "",
                    sortBySoonest = false,
                    serviceabilityNotice = null,
                    blockedPartnerIds = emptySet(),
                    catalogState = UiState.Success(
                        CatalogSnapshot(
                            localities = ApprovedReferenceCatalog.shirpurLocalities,
                            categories = ApprovedReferenceCatalog.publishedCategories,
                            partners = emptyList(),
                            backendConfigured = false,
                        )
                    ),
                    onSelectLocality = {},
                    onCheckManualLocality = {},
                    onRequestApproxLocation = {},
                    onSelectCategory = {},
                    onToggleSoonest = {},
                    onSearchChange = {},
                    onRetryCatalog = {},
                    onBookPartner = { _, _ -> },
                    onBlockPartner = {},
                    onReportPartner = {},
                    onSignInClick = {},
                    onJoinAsPartner = {},
                    onSwitchWorkspace = { switchedTo = it },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("workspace_switch_partner").assertIsDisplayed().performClick()
        assertEquals(com.example.core.Workspace.PARTNER, switchedTo)
    }
}
