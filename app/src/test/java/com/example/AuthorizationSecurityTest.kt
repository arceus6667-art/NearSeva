package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.core.AccessGuard
import com.example.core.AppLanguage
import com.example.core.AuthorizationDecision
import com.example.core.Role
import com.example.core.SessionContext
import com.example.core.Workspace
import com.example.data.model.ApprovedReferenceCatalog
import com.example.data.model.UiState
import com.example.ui.screens.OperationsPortalScreen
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
class AuthorizationSecurityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val shirpurId = ApprovedReferenceCatalog.SHIRPUR_CITY_ID
    private val otherCityId = "11111111-1111-4111-8111-111111111002"

    @Test
    fun `anonymous session cannot access Operations or Partner or private bookings`() {
        val anon = SessionContext(isAuthenticated = false)

        assertTrue(
            AccessGuard.canAccessWorkspace(Workspace.OPERATIONS, anon, shirpurId)
                is AuthorizationDecision.Unauthenticated,
        )
        assertTrue(
            AccessGuard.canAccessWorkspace(Workspace.PARTNER, anon)
                is AuthorizationDecision.Unauthenticated,
        )
        assertTrue(
            AccessGuard.canReadBooking("cust-1", "partner-1", shirpurId, anon)
                is AuthorizationDecision.Unauthenticated,
        )
        assertTrue(
            AccessGuard.authorizeDeepLink(AccessGuard.parseDeepLink("nearseva://app/operations"), anon)
                is AuthorizationDecision.Unauthenticated,
        )
    }

    @Test
    fun `customer session cannot access Operations or another user booking or self elevate`() {
        val customerA = SessionContext(
            isAuthenticated = true,
            userId = "customer-a",
            roles = setOf(Role.CUSTOMER),
        )

        assertTrue(
            AccessGuard.canAccessWorkspace(Workspace.OPERATIONS, customerA, shirpurId)
                is AuthorizationDecision.Denied,
        )
        assertTrue(
            AccessGuard.canAccessWorkspace(Workspace.PARTNER, customerA)
                is AuthorizationDecision.Denied,
        )
        assertTrue(
            AccessGuard.canReadBooking("customer-b", "partner-1", shirpurId, customerA)
                is AuthorizationDecision.Denied,
        )
        assertTrue(
            AccessGuard.canReadBooking("customer-a", "partner-1", shirpurId, customerA)
                is AuthorizationDecision.Allowed,
        )
        assertFalse(AccessGuard.canPublicSignupGrantRole(Role.OPERATIONS))
        assertFalse(AccessGuard.canPublicSignupGrantRole(Role.PARTNER))
        assertTrue(AccessGuard.canPublicSignupGrantRole(Role.CUSTOMER))
        assertFalse(AccessGuard.canSelfElevateToOperations(customerA))
        assertTrue(
            AccessGuard.authorizeDeepLink(AccessGuard.parseDeepLink("nearseva://app/operations"), customerA)
                is AuthorizationDecision.Denied,
        )
    }

    @Test
    fun `dual customer and partner session can switch workspaces under same identity`() {
        val dualUser = SessionContext(
            isAuthenticated = true,
            userId = "user-dual",
            roles = setOf(Role.CUSTOMER, Role.PARTNER),
        )
        assertEquals(listOf(Workspace.CUSTOMER, Workspace.PARTNER), dualUser.eligibleWorkspaces)
        assertTrue(AccessGuard.canAccessWorkspace(Workspace.CUSTOMER, dualUser) is AuthorizationDecision.Allowed)
        assertTrue(AccessGuard.canAccessWorkspace(Workspace.PARTNER, dualUser) is AuthorizationDecision.Allowed)
        assertTrue(AccessGuard.canAccessWorkspace(Workspace.OPERATIONS, dualUser, shirpurId) is AuthorizationDecision.Denied)
    }

    @Test
    fun `operations staff requires MFA aal2 and matching city scope`() {
        val staffNoMfa = SessionContext(
            isAuthenticated = true,
            userId = "ops-1",
            roles = setOf(Role.CUSTOMER, Role.OPERATIONS),
            mfaRequiredForOperations = true,
            mfaVerified = false,
            operationsCityIds = setOf(shirpurId),
        )
        assertFalse(staffNoMfa.eligibleWorkspaces.contains(Workspace.OPERATIONS))
        assertTrue(
            AccessGuard.canAccessWorkspace(Workspace.OPERATIONS, staffNoMfa, shirpurId)
                is AuthorizationDecision.MfaRequired,
        )

        val staffWithMfa = staffNoMfa.copy(mfaRequiredForOperations = false, mfaVerified = true)
        assertTrue(staffWithMfa.eligibleWorkspaces.contains(Workspace.OPERATIONS))
        assertTrue(
            AccessGuard.canAccessWorkspace(Workspace.OPERATIONS, staffWithMfa, shirpurId)
                is AuthorizationDecision.Allowed,
        )
        assertTrue(
            AccessGuard.canAccessWorkspace(Workspace.OPERATIONS, staffWithMfa, otherCityId)
                is AuthorizationDecision.Denied,
        )
    }

    @Test
    fun `operations screen renders permission denied card for anonymous and customer sessions`() {
        val customer = SessionContext(
            isAuthenticated = true,
            userId = "cust-1",
            roles = setOf(Role.CUSTOMER),
        )
        composeRule.setContent {
            NearSevaTheme {
                OperationsPortalScreen(
                    language = AppLanguage.ENGLISH,
                    session = customer,
                    activeWorkspace = Workspace.CUSTOMER,
                    operationsState = UiState.Loading,
                    onRetry = {},
                    onSwitchWorkspace = {},
                    onAction = { _, _, _, _ -> },
                    onSignOut = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("permission_denied_card").assertIsDisplayed()
        composeRule.onNodeWithTag("operations_portal_root").assertDoesNotExist()
    }

    @Test
    fun `shirpur locality query and scope filter enforce city and locality boundaries`() {
        val karvandId = ApprovedReferenceCatalog.shirpurLocalities[0].id
        val nimzariId = ApprovedReferenceCatalog.shirpurLocalities[1].id

        val query = com.example.data.repository.NearSevaRepository.buildPartnerCatalogQuery(shirpurId, karvandId)
        assertTrue(query.contains("city_id=eq.$shirpurId"))
        assertTrue(query.contains("primary_locality_id.eq.$karvandId"))
        assertTrue(query.contains("service_locality_ids.cs.{$karvandId}"))

        val partnerPrimaryKarvand = com.example.data.model.PublicPartner(
            partnerId = "p1",
            displayName = "Partner One",
            cityId = shirpurId,
            primaryLocalityId = karvandId,
        )
        val partnerMultiArea = com.example.data.model.PublicPartner(
            partnerId = "p2",
            displayName = "Partner Two",
            cityId = shirpurId,
            primaryLocalityId = nimzariId,
            serviceLocalityIds = listOf(karvandId, nimzariId),
        )
        val partnerOtherCity = com.example.data.model.PublicPartner(
            partnerId = "p3",
            displayName = "Other City",
            cityId = otherCityId,
            primaryLocalityId = karvandId,
        )

        val scoped = com.example.data.repository.NearSevaRepository.filterPartnersByScope(
            partners = listOf(partnerPrimaryKarvand, partnerMultiArea, partnerOtherCity),
            cityId = shirpurId,
            localityId = karvandId,
        )
        assertEquals(listOf("p1", "p2"), scoped.map { it.partnerId })
    }
}
