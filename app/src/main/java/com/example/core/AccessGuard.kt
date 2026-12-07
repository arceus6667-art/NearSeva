package com.example.core

import android.net.Uri

enum class Workspace(val key: String) {
    CUSTOMER("customer"),
    PARTNER("partner"),
    OPERATIONS("operations");

    companion object {
        fun fromKey(key: String): Workspace? = entries.firstOrNull { it.key == key }
    }
}

enum class Role(val key: String) {
    CUSTOMER("customer"),
    PARTNER("partner"),
    OPERATIONS("operations");

    companion object {
        fun fromKey(key: String): Role? = entries.firstOrNull { it.key == key }
    }
}

enum class OpsScope(val key: String) {
    OWNER("owner"),
    PARTNER_REVIEW("partner_review"),
    SUPPORT("support"),
    FINANCE("finance"),
    CONFIGURATION("configuration");

    companion object {
        fun fromKey(key: String): OpsScope? = entries.firstOrNull { it.key == key }
    }
}

data class SessionContext(
    val isAuthenticated: Boolean = false,
    val userId: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val phoneVerified: Boolean = false,
    val roles: Set<Role> = emptySet(),
    val opsScopes: Set<OpsScope> = emptySet(),
    val mfaRequiredForOperations: Boolean = false,
    val mfaVerified: Boolean = false,
    val operationsCityIds: Set<String> = emptySet(),
    val partnerVerificationStatus: String? = null,
    val isDemoPreview: Boolean = false,
) {
    val eligibleWorkspaces: List<Workspace>
        get() = buildList {
            if (isAuthenticated) {
                add(Workspace.CUSTOMER)
                if (roles.contains(Role.PARTNER)) {
                    add(Workspace.PARTNER)
                }
                if (roles.contains(Role.OPERATIONS) && mfaVerified) {
                    add(Workspace.OPERATIONS)
                }
            }
        }
}

sealed class DeepLinkTarget {
    data object Home : DeepLinkTarget()
    data object SignIn : DeepLinkTarget()
    data class BookingDetail(val bookingId: String) : DeepLinkTarget()
    data object PartnerJobs : DeepLinkTarget()
    data object PartnerOnboarding : DeepLinkTarget()
    data class OperationsDashboard(val cityId: String?) : DeepLinkTarget()
    data class Unknown(val raw: String) : DeepLinkTarget()
}

sealed class AuthorizationDecision {
    data object Allowed : AuthorizationDecision()
    data object Unauthenticated : AuthorizationDecision()
    data object MfaRequired : AuthorizationDecision()
    data class Denied(val reason: String) : AuthorizationDecision()
}

object AccessGuard {

    fun canAccessWorkspace(
        workspace: Workspace,
        session: SessionContext,
        targetCityId: String? = null,
    ): AuthorizationDecision {
        return when (workspace) {
            Workspace.CUSTOMER -> {
                if (!session.isAuthenticated) AuthorizationDecision.Unauthenticated
                else AuthorizationDecision.Allowed
            }
            Workspace.PARTNER -> {
                if (!session.isAuthenticated) AuthorizationDecision.Unauthenticated
                else if (!session.roles.contains(Role.PARTNER)) {
                    AuthorizationDecision.Denied("Partner role grant required")
                } else {
                    AuthorizationDecision.Allowed
                }
            }
            Workspace.OPERATIONS -> {
                if (!session.isAuthenticated) AuthorizationDecision.Unauthenticated
                else if (!session.roles.contains(Role.OPERATIONS)) {
                    AuthorizationDecision.Denied("Operations role grant required")
                } else if (!session.mfaVerified) {
                    AuthorizationDecision.MfaRequired
                } else if (targetCityId != null &&
                    session.operationsCityIds.isNotEmpty() &&
                    !session.operationsCityIds.contains(targetCityId)
                ) {
                    AuthorizationDecision.Denied("City outside authorized Operations scope")
                } else {
                    AuthorizationDecision.Allowed
                }
            }
        }
    }

    fun canPerformOpsScope(
        session: SessionContext,
        requiredScope: OpsScope,
        targetCityId: String,
    ): AuthorizationDecision {
        val base = canAccessWorkspace(Workspace.OPERATIONS, session, targetCityId)
        if (base !is AuthorizationDecision.Allowed) return base
        return if (session.opsScopes.contains(OpsScope.OWNER) || session.opsScopes.contains(requiredScope)) {
            AuthorizationDecision.Allowed
        } else {
            AuthorizationDecision.Denied("Missing staff permission: ${requiredScope.key}")
        }
    }

    fun canExportRestrictedData(session: SessionContext, targetCityId: String): AuthorizationDecision {
        // Exports of raw identity docs, bank data, or booking OTPs are strictly prohibited for ALL roles.
        return AuthorizationDecision.Denied("Exports containing KYC documents, bank data, or OTPs are prohibited")
    }

    fun canReadBooking(
        bookingCustomerId: String,
        bookingPartnerId: String,
        bookingCityId: String,
        session: SessionContext,
    ): AuthorizationDecision {
        if (!session.isAuthenticated || session.userId == null) {
            return AuthorizationDecision.Unauthenticated
        }
        val uid = session.userId
        if (uid == bookingCustomerId || (uid == bookingPartnerId && session.roles.contains(Role.PARTNER))) {
            return AuthorizationDecision.Allowed
        }
        if (session.roles.contains(Role.OPERATIONS)) {
            return canAccessWorkspace(Workspace.OPERATIONS, session, bookingCityId)
        }
        return AuthorizationDecision.Denied("Cross-user booking access is prohibited")
    }

    fun canPublicSignupGrantRole(requestedRole: Role): Boolean = requestedRole == Role.CUSTOMER

    fun canSelfElevateToOperations(session: SessionContext): Boolean = false

    fun parseDeepLink(uriString: String?): DeepLinkTarget {
        if (uriString.isNullOrBlank()) return DeepLinkTarget.Home
        val uri = runCatching { Uri.parse(uriString) }.getOrNull() ?: return DeepLinkTarget.Unknown(uriString)
        if (uri.scheme != "nearseva") return DeepLinkTarget.Unknown(uriString)
        val segments = uri.pathSegments.orEmpty()
        return when {
            uri.host == "app" && segments.isEmpty() -> DeepLinkTarget.Home
            segments.firstOrNull() == "signin" -> DeepLinkTarget.SignIn
            segments.firstOrNull() == "bookings" && segments.size >= 2 -> DeepLinkTarget.BookingDetail(segments[1])
            segments.firstOrNull() == "partner" && segments.getOrNull(1) == "onboarding" -> DeepLinkTarget.PartnerOnboarding
            segments.firstOrNull() == "partner" -> DeepLinkTarget.PartnerJobs
            segments.firstOrNull() == "operations" -> DeepLinkTarget.OperationsDashboard(uri.getQueryParameter("city_id"))
            else -> DeepLinkTarget.Unknown(uriString)
        }
    }

    fun authorizeDeepLink(target: DeepLinkTarget, session: SessionContext): AuthorizationDecision {
        return when (target) {
            DeepLinkTarget.Home, DeepLinkTarget.SignIn -> AuthorizationDecision.Allowed
            is DeepLinkTarget.BookingDetail, DeepLinkTarget.PartnerOnboarding -> {
                if (!session.isAuthenticated) AuthorizationDecision.Unauthenticated
                else AuthorizationDecision.Allowed
            }
            DeepLinkTarget.PartnerJobs -> canAccessWorkspace(Workspace.PARTNER, session)
            is DeepLinkTarget.OperationsDashboard -> canAccessWorkspace(Workspace.OPERATIONS, session, target.cityId)
            is DeepLinkTarget.Unknown -> AuthorizationDecision.Denied("Unknown route")
        }
    }
}
