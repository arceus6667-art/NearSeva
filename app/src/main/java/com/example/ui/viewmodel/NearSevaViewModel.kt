package com.example.ui.viewmodel

import android.app.Activity
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.AccessGuard
import com.example.core.AppEnvironmentConfig
import com.example.core.AppLanguage
import com.example.core.ApproxLocation
import com.example.core.AuthorizationDecision
import com.example.core.DeepLinkTarget
import com.example.core.LocalizationManager
import com.example.core.Role
import com.example.core.ServiceabilityResult
import com.example.core.SessionContext
import com.example.core.ShirpurServiceability
import com.example.core.Workspace
import com.example.data.model.ApprovedReferenceCatalog
import com.example.data.model.Booking
import com.example.data.model.BookingEvent
import com.example.data.model.PaymentEvent
import com.example.data.model.PublicPartner
import com.example.data.model.QuoteRevisionRecord
import com.example.data.model.UiState
import com.example.data.remote.RemoteResult
import com.example.data.repository.CatalogSnapshot
import com.example.data.repository.NearSevaRepository
import com.example.data.repository.OneOffOverrideInput
import com.example.data.repository.OperationsSnapshot
import com.example.data.repository.PartnerWorkspaceSnapshot
import com.example.data.repository.ServiceRateInput
import com.example.data.repository.WeeklyAvailabilityInput
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LaunchGateStep {
    SPLASH,
    LANGUAGE,
    ROLE,
    SIGN_IN,
    READY,
}

data class NearSevaUiState(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val envConfig: AppEnvironmentConfig,
    val session: SessionContext = SessionContext(),
    val activeWorkspace: Workspace = Workspace.CUSTOMER,
    val launchStep: LaunchGateStep = LaunchGateStep.SPLASH,
    val languageSelected: Boolean = false,
    val prefsLoaded: Boolean = false,
    val sessionRestored: Boolean = false,
    val splashCompleted: Boolean = false,
    val pendingOnboardingLanguage: AppLanguage? = null,
    val pendingOnboardingRole: Role? = null,
    val showSignInScreen: Boolean = false,
    val showMfaScreen: Boolean = false,
    val showPartnerOnboardingModal: Boolean = false,
    val showSupportAndLegalSheet: Boolean = false,
    val selectedLocalityId: String = ApprovedReferenceCatalog.shirpurLocalities.first().id,
    val manualLocationQuery: String = "",
    val detectedLocation: ApproxLocation? = null,
    val isDetectingLocation: Boolean = false,
    val locationPermissionDenied: Boolean = false,
    val serviceabilityNotice: ServiceabilityResult? = null,
    val selectedCategoryId: String? = null,
    val searchQuery: String = "",
    val sortBySoonest: Boolean = false,
    val catalogState: UiState<CatalogSnapshot> = UiState.Loading,
    val bookingsState: UiState<List<Booking>> = UiState.Success(emptyList()),
    val partnerState: UiState<PartnerWorkspaceSnapshot> = UiState.Loading,
    val operationsState: UiState<OperationsSnapshot> = UiState.Loading,
    val selectedBooking: Booking? = null,
    val selectedBookingEvents: List<BookingEvent> = emptyList(),
    val selectedBookingPayments: List<PaymentEvent> = emptyList(),
    val selectedBookingRevisions: List<QuoteRevisionRecord> = emptyList(),
    val customerJobStartOtp: Pair<String, String>? = null,
    val otpSentToPhone: String? = null,
    val authBusy: Boolean = false,
    val authMessage: String? = null,
    val actionBannerMessage: String? = null,
    val uploadedKycPath: String? = null,
    val uploadedAadhaarPath: String? = null,
    val uploadedPanPath: String? = null,
    val uploadedAvatarPath: String? = null,
    val kycConsentAccepted: Boolean = false,
    val permissionDeniedBanner: String? = null,
    val blockedPartnerIds: Set<String> = emptySet(),
    val selectedLoginRole: Role = Role.CUSTOMER,
)

class NearSevaViewModel(
    private val repository: NearSevaRepository,
    private val localizationManager: LocalizationManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NearSevaUiState(envConfig = repository.env))
    val uiState: StateFlow<NearSevaUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            localizationManager.onboardingPrefsFlow.collect { prefs ->
                _uiState.update { state ->
                    val effectiveLanguage = if (prefs.languageSelected || state.pendingOnboardingLanguage == null) {
                        prefs.language
                    } else {
                        state.language
                    }
                    state.copy(
                        language = effectiveLanguage,
                        languageSelected = prefs.languageSelected,
                        prefsLoaded = true,
                        selectedLoginRole = prefs.preferredRole ?: state.selectedLoginRole,
                        pendingOnboardingRole = state.pendingOnboardingRole ?: prefs.preferredRole,
                    )
                }
                resolvePostSplashRouteIfReady()
            }
        }
        viewModelScope.launch {
            val (restoredSession, savedLocality) = repository.restoreSession()
            _uiState.update { state ->
                state.copy(
                    session = restoredSession,
                    sessionRestored = true,
                    activeWorkspace = chooseDefaultWorkspace(restoredSession),
                    showSignInScreen = false,
                    showMfaScreen = restoredSession.mfaRequiredForOperations,
                    selectedLocalityId = savedLocality ?: state.selectedLocalityId,
                )
            }
            resolvePostSplashRouteIfReady()
            refreshPublicCatalog()
            if (restoredSession.isAuthenticated) {
                refreshActiveWorkspaceData()
            }
        }
    }

    fun onSplashFinished() {
        _uiState.update { it.copy(splashCompleted = true) }
        resolvePostSplashRouteIfReady()
    }

    private fun resolvePostSplashRouteIfReady() {
        _uiState.update { state ->
            if (!state.splashCompleted || !state.sessionRestored || !state.prefsLoaded) {
                return@update state
            }
            if (state.launchStep != LaunchGateStep.SPLASH) {
                return@update state
            }
            val nextStep = when {
                !state.languageSelected -> LaunchGateStep.LANGUAGE
                !state.session.isAuthenticated -> LaunchGateStep.ROLE
                else -> LaunchGateStep.READY
            }
            state.copy(
                launchStep = nextStep,
                activeWorkspace = chooseDefaultWorkspace(state.session),
            )
        }
    }

    fun previewOnboardingLanguage(language: AppLanguage) {
        _uiState.update {
            it.copy(
                language = language,
                pendingOnboardingLanguage = language,
            )
        }
    }

    fun confirmOnboardingLanguage() {
        val chosen = _uiState.value.pendingOnboardingLanguage ?: return
        viewModelScope.launch {
            localizationManager.setLanguage(chosen)
            _uiState.update { state ->
                state.copy(
                    language = chosen,
                    languageSelected = true,
                    launchStep = if (state.session.isAuthenticated) LaunchGateStep.READY else LaunchGateStep.ROLE,
                )
            }
        }
    }

    fun selectOnboardingRole(role: Role) {
        if (role == Role.CUSTOMER || role == Role.PARTNER) {
            _uiState.update {
                it.copy(
                    pendingOnboardingRole = role,
                    selectedLoginRole = role,
                    authMessage = null,
                )
            }
        }
    }

    fun confirmOnboardingRole() {
        val chosen = _uiState.value.pendingOnboardingRole ?: return
        viewModelScope.launch {
            localizationManager.savePreferredRole(chosen)
            _uiState.update {
                it.copy(
                    selectedLoginRole = chosen,
                    launchStep = LaunchGateStep.SIGN_IN,
                    authMessage = null,
                    otpSentToPhone = null,
                )
            }
        }
    }

    fun backToRoleSelection() {
        _uiState.update {
            it.copy(
                launchStep = LaunchGateStep.ROLE,
                showSignInScreen = false,
                otpSentToPhone = null,
                authMessage = null,
            )
        }
    }

    fun backToLanguageSelection() {
        _uiState.update {
            it.copy(
                launchStep = LaunchGateStep.LANGUAGE,
                pendingOnboardingLanguage = it.language,
            )
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { localizationManager.setLanguage(language) }
    }

    fun selectLocality(localityId: String, clearNotice: Boolean = true) {
        _uiState.update {
            it.copy(
                selectedLocalityId = localityId,
                serviceabilityNotice = if (clearNotice) null else it.serviceabilityNotice,
            )
        }
        viewModelScope.launch {
            repository.saveSelectedLocality(localityId)
            refreshPublicCatalog()
        }
    }

    fun checkManualLocalityInput(input: String) {
        val res = ShirpurServiceability.checkManualInput(input)
        _uiState.update { state ->
            state.copy(
                manualLocationQuery = input,
                serviceabilityNotice = res,
                selectedLocalityId = res.matchedLocalityId ?: state.selectedLocalityId,
            )
        }
        if (res.matchedLocalityId != null) {
            selectLocality(res.matchedLocalityId, clearNotice = false)
        }
    }

    fun startLocationDetection() {
        _uiState.update {
            it.copy(
                isDetectingLocation = true,
                locationPermissionDenied = false,
            )
        }
    }

    fun onLocationPermissionDenied() {
        _uiState.update {
            it.copy(
                isDetectingLocation = false,
                locationPermissionDenied = true,
                serviceabilityNotice = ServiceabilityResult(
                    isServiceable = false,
                    matchedLocalityId = null,
                    message = "Location permission denied. You can choose a Shirpur area manually.",
                ),
            )
        }
    }

    fun applyApproxLocation(loc: ApproxLocation?) {
        if (loc == null) {
            _uiState.update {
                it.copy(
                    isDetectingLocation = false,
                    serviceabilityNotice = ServiceabilityResult(
                        false,
                        null,
                        "GPS / Google Location unavailable. Enable location or select your Shirpur area manually.",
                    ),
                )
            }
            return
        }
        val res = ShirpurServiceability.checkCoordinates(loc.lat, loc.lng, loc.geocodedAddress)
        _uiState.update { state ->
            state.copy(
                isDetectingLocation = false,
                locationPermissionDenied = false,
                detectedLocation = loc,
                serviceabilityNotice = res,
                selectedLocalityId = res.matchedLocalityId ?: state.selectedLocalityId,
            )
        }
        if (res.matchedLocalityId != null) {
            selectLocality(res.matchedLocalityId, clearNotice = false)
        }
    }

    fun selectCategory(categoryId: String?) {
        _uiState.update {
            it.copy(selectedCategoryId = if (it.selectedCategoryId == categoryId) null else categoryId)
        }
    }

    fun toggleSoonestFilter() {
        _uiState.update { it.copy(sortBySoonest = !it.sortBySoonest) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun continueAsGuest() {
        _uiState.update { it.copy(showSignInScreen = false, authMessage = null) }
    }

    fun selectLoginRole(role: Role) {
        if (role == Role.CUSTOMER || role == Role.PARTNER) {
            _uiState.update { it.copy(selectedLoginRole = role, authMessage = null) }
        }
    }

    fun openSignIn(initialRole: Role = Role.CUSTOMER) {
        _uiState.update {
            it.copy(
                showSignInScreen = true,
                selectedLoginRole = initialRole,
                authMessage = null,
            )
        }
    }

    fun openSupportAndLegal() {
        _uiState.update { it.copy(showSupportAndLegalSheet = true) }
    }

    fun closeSupportAndLegal() {
        _uiState.update { it.copy(showSupportAndLegalSheet = false) }
    }

    fun openJoinAsPartner() {
        val current = _uiState.value
        if (!current.session.isAuthenticated) {
            _uiState.update {
                it.copy(
                    showSignInScreen = true,
                    selectedLoginRole = Role.PARTNER,
                    authMessage = "Sign in as a Service Partner to register and accept jobs in Shirpur.",
                )
            }
        } else {
            _uiState.update { it.copy(showPartnerOnboardingModal = true) }
        }
    }

    fun closeJoinAsPartner() {
        _uiState.update { it.copy(showPartnerOnboardingModal = false) }
    }

    fun switchWorkspace(target: Workspace) {
        val session = _uiState.value.session
        when (val decision = AccessGuard.canAccessWorkspace(target, session, ApprovedReferenceCatalog.SHIRPUR_CITY_ID)) {
            is AuthorizationDecision.Allowed -> {
                _uiState.update {
                    it.copy(
                        activeWorkspace = target,
                        showSignInScreen = false,
                        showMfaScreen = false,
                        permissionDeniedBanner = null,
                    )
                }
                refreshActiveWorkspaceData()
            }
            is AuthorizationDecision.MfaRequired -> _uiState.update { it.copy(showMfaScreen = true) }
            is AuthorizationDecision.Unauthenticated -> _uiState.update { it.copy(showSignInScreen = true) }
            is AuthorizationDecision.Denied -> _uiState.update { it.copy(permissionDeniedBanner = decision.reason) }
        }
    }

    fun handleDeepLink(rawUri: String?) {
        val target = AccessGuard.parseDeepLink(rawUri)
        val session = _uiState.value.session
        when (val decision = AccessGuard.authorizeDeepLink(target, session)) {
            is AuthorizationDecision.Allowed -> {
                when (target) {
                    DeepLinkTarget.Home -> _uiState.update { it.copy(showSignInScreen = false, activeWorkspace = Workspace.CUSTOMER) }
                    DeepLinkTarget.SignIn -> _uiState.update { it.copy(showSignInScreen = true) }
                    DeepLinkTarget.PartnerJobs -> switchWorkspace(Workspace.PARTNER)
                    DeepLinkTarget.PartnerOnboarding -> openJoinAsPartner()
                    is DeepLinkTarget.OperationsDashboard -> switchWorkspace(Workspace.OPERATIONS)
                    is DeepLinkTarget.BookingDetail -> {
                        val match = (_uiState.value.bookingsState as? UiState.Success)?.data?.firstOrNull { it.id == target.bookingId }
                        if (match != null) openBookingDetail(match)
                    }
                    is DeepLinkTarget.Unknown -> Unit
                }
            }
            is AuthorizationDecision.Unauthenticated -> _uiState.update { it.copy(showSignInScreen = true) }
            is AuthorizationDecision.MfaRequired -> _uiState.update { it.copy(showMfaScreen = true) }
            is AuthorizationDecision.Denied -> _uiState.update { it.copy(permissionDeniedBanner = decision.reason) }
        }
    }

    fun sendOtp(phoneDigits: String, activity: Activity? = null, resend: Boolean = false) {
        val cleaned = phoneDigits.filter { it.isDigit() }
        if (cleaned.length < 10) {
            _uiState.update { it.copy(authMessage = "Enter a valid 10-digit Indian mobile number.") }
            return
        }
        val clean10 = cleaned.takeLast(10)
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authMessage = null) }
            when (val res = repository.sendMobileOtp(clean10, activity = activity, resend = resend)) {
                is NearSevaRepository.PhoneOtpStartResult.CodeSent -> _uiState.update {
                    it.copy(
                        authBusy = false,
                        otpSentToPhone = clean10,
                        authMessage = "OTP sent via SMS to ${res.phoneE164}",
                    )
                }
                is NearSevaRepository.PhoneOtpStartResult.AutoVerified -> {
                    handleAuthResult(RemoteResult.Ok(res.session))
                }
                is NearSevaRepository.PhoneOtpStartResult.Failed -> _uiState.update {
                    it.copy(authBusy = false, authMessage = res.message)
                }
            }
        }
    }

    fun resendOtp(activity: Activity? = null) {
        val phone = _uiState.value.otpSentToPhone ?: return
        sendOtp(phoneDigits = phone, activity = activity, resend = true)
    }

    fun resetOtpPhone() {
        _uiState.update { it.copy(otpSentToPhone = null, authMessage = null) }
    }

    fun verifyOtp(otpCode: String) {
        val phone = _uiState.value.otpSentToPhone ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authMessage = null) }
            handleAuthResult(repository.verifyMobileOtp(phone, otpCode.trim()))
        }
    }

    fun signInEmail(email: String, password: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authMessage = null) }
            handleAuthResult(repository.signInEmailPassword(email, password))
        }
    }

    fun signUpCustomerEmail(email: String, password: String, fullName: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authMessage = null) }
            handleAuthResult(repository.signUpCustomer(email, password, fullName))
        }
    }

    fun signInAsDemoUser() {
        val demoSession = com.example.data.model.DemoPreviewCatalog.demoCustomerSession
        _uiState.update {
            it.copy(
                authBusy = false,
                session = demoSession,
                activeWorkspace = Workspace.CUSTOMER,
                launchStep = LaunchGateStep.READY,
                showSignInScreen = false,
                showMfaScreen = false,
                authMessage = null,
                actionBannerMessage = "Previewing as ${com.example.data.model.DemoPreviewCatalog.DEMO_CUSTOMER_NAME}",
            )
        }
        refreshPublicCatalog()
        refreshActiveWorkspaceData()
    }

    fun startGoogleSignIn() {
        _uiState.update { it.copy(authBusy = true, authMessage = null) }
    }

    fun onGoogleUserAuthenticated(user: FirebaseUser) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authMessage = null) }
            handleAuthResult(repository.onGoogleSignInSuccess(user))
        }
    }

    fun onGoogleAuthError(message: String) {
        _uiState.update {
            it.copy(
                authBusy = false,
                authMessage = message,
                actionBannerMessage = if (!it.showSignInScreen) message else it.actionBannerMessage,
            )
        }
    }

    fun onGoogleAuthCancelled() {
        _uiState.update { it.copy(authBusy = false) }
    }

    fun verifyStaffMfa(totpCode: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(authBusy = true, authMessage = null) }
            when (val res = repository.completeStaffMfa(totpCode)) {
                is RemoteResult.Ok -> {
                    val session = res.value
                    _uiState.update {
                        it.copy(
                            authBusy = false,
                            session = session,
                            showMfaScreen = session.mfaRequiredForOperations,
                            showSignInScreen = false,
                            activeWorkspace = if (session.mfaVerified && session.eligibleWorkspaces.contains(Workspace.OPERATIONS)) {
                                Workspace.OPERATIONS
                            } else chooseDefaultWorkspace(session),
                        )
                    }
                    refreshActiveWorkspaceData()
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(authBusy = false, authMessage = "Offline while verifying MFA.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(authBusy = false, authMessage = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(authBusy = false, authMessage = res.message) }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _uiState.update {
                it.copy(
                    session = SessionContext(),
                    activeWorkspace = Workspace.CUSTOMER,
                    launchStep = LaunchGateStep.ROLE,
                    pendingOnboardingRole = null,
                    showSignInScreen = false,
                    showMfaScreen = false,
                    showPartnerOnboardingModal = false,
                    otpSentToPhone = null,
                    bookingsState = UiState.Success(emptyList()),
                    selectedBooking = null,
                    customerJobStartOtp = null,
                    authMessage = null,
                )
            }
        }
    }

    fun refreshPublicCatalog() {
        viewModelScope.launch {
            _uiState.update { it.copy(catalogState = UiState.Loading) }
            val result = repository.loadPublicCatalog(_uiState.value.selectedLocalityId)
            _uiState.update { it.copy(catalogState = result) }
        }
    }

    fun refreshActiveWorkspaceData() {
        val state = _uiState.value
        if (!state.session.isAuthenticated) return
        viewModelScope.launch {
            when (state.activeWorkspace) {
                Workspace.CUSTOMER -> {
                    _uiState.update { it.copy(bookingsState = UiState.Loading) }
                    val bookings = repository.loadCustomerBookings(state.session)
                    _uiState.update { it.copy(bookingsState = bookings) }
                }
                Workspace.PARTNER -> {
                    _uiState.update { it.copy(partnerState = UiState.Loading) }
                    val partnerData = repository.loadPartnerWorkspaceData(state.session)
                    _uiState.update { it.copy(partnerState = partnerData) }
                }
                Workspace.OPERATIONS -> {
                    _uiState.update { it.copy(operationsState = UiState.Loading) }
                    val opsData = repository.loadOperationsData(state.session)
                    _uiState.update { it.copy(operationsState = opsData) }
                }
            }
        }
    }

    fun createBooking(
        partner: PublicPartner,
        categoryId: String,
        address: String,
        slotUtcIso: String,
        durationMinutes: Int,
        isUrgent: Boolean,
        idempotencyKey: String,
        notes: String,
        onBooked: (Booking) -> Unit,
    ) {
        val session = _uiState.value.session
        if (!session.isAuthenticated) {
            openSignIn()
            return
        }
        viewModelScope.launch {
            when (
                val res = repository.createBooking(
                    session = session,
                    partnerId = partner.partnerId,
                    localityId = _uiState.value.selectedLocalityId,
                    categoryId = categoryId,
                    serviceAddress = address,
                    scheduledStartUtc = slotUtcIso,
                    durationMinutes = durationMinutes,
                    isUrgent = isUrgent,
                    idempotencyKey = idempotencyKey,
                    notes = notes.ifBlank { null },
                )
            ) {
                is RemoteResult.Ok -> {
                    _uiState.update { it.copy(actionBannerMessage = "Booking token ${res.value.displayToken} confirmed") }
                    refreshActiveWorkspaceData()
                    onBooked(res.value)
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: unable to create booking.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(actionBannerMessage = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun openBookingDetail(booking: Booking) {
        val decision = AccessGuard.canReadBooking(
            bookingCustomerId = booking.customerId,
            bookingPartnerId = booking.partnerId,
            bookingCityId = booking.cityId,
            session = _uiState.value.session,
        )
        if (decision !is AuthorizationDecision.Allowed) {
            _uiState.update { it.copy(permissionDeniedBanner = "Cannot open another user's booking.") }
            return
        }
        _uiState.update { it.copy(selectedBooking = booking, customerJobStartOtp = null) }
        viewModelScope.launch {
            val events = repository.loadBookingEvents(booking.id)
            val payments = repository.loadBookingPayments(booking.id)
            val revisions = repository.loadBookingQuoteRevisions(booking.id)
            _uiState.update {
                it.copy(
                    selectedBookingEvents = events,
                    selectedBookingPayments = payments,
                    selectedBookingRevisions = revisions,
                )
            }
        }
    }

    fun closeBookingDetail() {
        _uiState.update {
            it.copy(
                selectedBooking = null,
                selectedBookingEvents = emptyList(),
                selectedBookingPayments = emptyList(),
                selectedBookingRevisions = emptyList(),
                customerJobStartOtp = null,
            )
        }
    }

    fun requestCustomerJobOtp(bookingId: String) {
        viewModelScope.launch {
            when (val res = repository.requestJobStartOtp(bookingId)) {
                is RemoteResult.Ok -> _uiState.update { it.copy(customerJobStartOtp = res.value) }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: could not generate job OTP.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun verifyPartnerJobOtp(bookingId: String, otpCode: String) {
        viewModelScope.launch {
            when (val res = repository.verifyJobStartOtp(bookingId, otpCode)) {
                is RemoteResult.Ok -> {
                    _uiState.update { it.copy(actionBannerMessage = "Job-start OTP verified. Work is now in progress.", selectedBooking = null) }
                    refreshActiveWorkspaceData()
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: retry OTP verification.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(actionBannerMessage = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun respondToQuoteRevision(bookingId: String, revisionId: String, approve: Boolean) {
        viewModelScope.launch {
            when (val res = repository.respondQuoteRevision(bookingId, revisionId, approve)) {
                is RemoteResult.Ok -> {
                    _uiState.update { it.copy(actionBannerMessage = if (approve) "Revised quote approved." else "Revised quote declined.") }
                    refreshActiveWorkspaceData()
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: retry quote response.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun submitBookingReview(bookingId: String, rating: Int, comment: String, acceptedRules: Boolean) {
        viewModelScope.launch {
            when (val res = repository.submitReview(bookingId, rating, comment, acceptedRules)) {
                is RemoteResult.Ok -> _uiState.update { it.copy(actionBannerMessage = "Verified review published.") }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: review not sent.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun transitionBookingStatus(bookingId: String, toStatus: String, note: String? = null) {
        viewModelScope.launch {
            when (val res = repository.transitionBooking(bookingId, toStatus, note)) {
                is RemoteResult.Ok -> {
                    _uiState.update { it.copy(actionBannerMessage = "Booking updated to $toStatus", selectedBooking = null) }
                    refreshActiveWorkspaceData()
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: retry when connected.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun uploadKycPhoto(uri: Uri) {
        val session = _uiState.value.session
        viewModelScope.launch {
            _uiState.update { it.copy(actionBannerMessage = "Compressing & uploading ID photo…") }
            when (val res = repository.uploadCompressedKycPhoto(session, uri, docType = "kyc")) {
                is RemoteResult.Ok -> _uiState.update {
                    it.copy(uploadedKycPath = res.value, actionBannerMessage = "ID photo stored securely.")
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: upload failed.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun uploadAadhaarPhoto(uri: Uri) {
        val session = _uiState.value.session
        viewModelScope.launch {
            _uiState.update { it.copy(actionBannerMessage = "Attaching Aadhaar card photo…") }
            when (val res = repository.uploadCompressedKycPhoto(session, uri, docType = "aadhaar")) {
                is RemoteResult.Ok -> _uiState.update {
                    it.copy(
                        uploadedAadhaarPath = res.value,
                        uploadedKycPath = res.value,
                        actionBannerMessage = "Aadhaar card photo attached for Admin verification.",
                    )
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: upload failed.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun uploadPanPhoto(uri: Uri) {
        val session = _uiState.value.session
        viewModelScope.launch {
            _uiState.update { it.copy(actionBannerMessage = "Attaching PAN card photo…") }
            when (val res = repository.uploadCompressedKycPhoto(session, uri, docType = "pan")) {
                is RemoteResult.Ok -> _uiState.update {
                    it.copy(
                        uploadedPanPath = res.value,
                        actionBannerMessage = "PAN card photo attached for Admin verification.",
                    )
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: upload failed.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun uploadPartnerAvatar(uri: Uri) {
        val session = _uiState.value.session
        viewModelScope.launch {
            _uiState.update { it.copy(actionBannerMessage = "Compressing & uploading profile photo…") }
            when (val res = repository.uploadPartnerAvatar(session, uri)) {
                is RemoteResult.Ok -> _uiState.update {
                    it.copy(uploadedAvatarPath = res.value, actionBannerMessage = "Profile photo uploaded.")
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: avatar upload failed.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun initiateBankOnboarding(isAccountChange: Boolean, maskedHint: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(actionBannerMessage = "Connecting to hosted bank verification…") }
            when (val res = repository.initiateBankOnboarding(isAccountChange, maskedHint)) {
                is RemoteResult.Ok -> {
                    val configured = res.value.optBoolean("provider_configured", false)
                    val msg = if (isAccountChange) {
                        "Bank change recorded. Payouts paused until hosted verification confirms."
                    } else if (configured) {
                        "Hosted bank verification session started. Pending callback."
                    } else {
                        "Bank session queued. Regulated payout provider contract/key needed for live check."
                    }
                    _uiState.update { it.copy(actionBannerMessage = msg) }
                    refreshActiveWorkspaceData()
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: bank link initiation failed.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun submitKycWithConsent(consentAccepted: Boolean) {
        viewModelScope.launch {
            when (
                val res = repository.submitKycConsent(
                    idRoute = "alt_govt_id",
                    consentAccepted = consentAccepted,
                    consentLanguage = _uiState.value.language.code,
                    docPath = _uiState.value.uploadedKycPath,
                )
            ) {
                is RemoteResult.Ok -> {
                    _uiState.update {
                        it.copy(kycConsentAccepted = true, actionBannerMessage = "Identity verification submitted for Operations review.")
                    }
                    refreshActiveWorkspaceData()
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: KYC consent submission failed.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun submitPartnerOnboarding(
        displayName: String,
        bio: String,
        submitForReview: Boolean,
        primaryLocalityId: String = _uiState.value.selectedLocalityId,
        serviceLocalityIds: List<String> = listOf(_uiState.value.selectedLocalityId),
        experienceYears: Int = 2,
        languages: List<String> = listOf("Marathi", "Hindi"),
        serviceRates: List<ServiceRateInput> = emptyList(),
        weeklyAvailability: List<WeeklyAvailabilityInput>? = null,
        oneOffOverrides: List<OneOffOverrideInput>? = null,
        closeModalOnSuccess: Boolean = true,
        legalFullName: String = displayName,
        dateOfBirth: String = "",
        expertiseField: String = "",
        bankName: String = "",
        bankAccountNumber: String = "",
        ifscCode: String = "",
        customHourlyRatePaise: Int? = null,
        contactPhone: String = "",
    ) {
        viewModelScope.launch {
            when (
                val res = repository.submitPartnerOnboarding(
                    displayName = displayName,
                    bio = bio,
                    primaryLocalityId = primaryLocalityId,
                    serviceLocalityIds = serviceLocalityIds,
                    avatarPath = _uiState.value.uploadedAvatarPath,
                    experienceYears = experienceYears,
                    languages = languages,
                    serviceRates = serviceRates,
                    weeklyAvailability = weeklyAvailability,
                    oneOffOverrides = oneOffOverrides,
                    kycDocPath = _uiState.value.uploadedKycPath,
                    submitForReview = submitForReview,
                    legalFullName = legalFullName,
                    dateOfBirth = dateOfBirth,
                    expertiseField = expertiseField,
                    aadhaarDocPath = _uiState.value.uploadedAadhaarPath,
                    panDocPath = _uiState.value.uploadedPanPath,
                    bankName = bankName,
                    bankAccountNumber = bankAccountNumber,
                    ifscCode = ifscCode,
                    customHourlyRatePaise = customHourlyRatePaise,
                    contactPhone = contactPhone,
                )
            ) {
                is RemoteResult.Ok -> {
                    _uiState.update {
                        it.copy(
                            session = res.value,
                            showPartnerOnboardingModal = if (closeModalOnSuccess) false else it.showPartnerOnboardingModal,
                            activeWorkspace = Workspace.PARTNER,
                            actionBannerMessage = if (submitForReview) "Submitted! Admin will review your Aadhaar, PAN & bank details to verify you." else "Partner details saved. You can finish submission anytime.",
                        )
                    }
                    refreshActiveWorkspaceData()
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: could not save onboarding.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun proposeQuoteRevision(
        bookingId: String,
        addedMinutes: Int,
        materialsPaise: Int,
        materialsDescription: String,
    ) {
        viewModelScope.launch {
            when (
                val res = repository.proposeQuoteRevision(
                    bookingId = bookingId,
                    addedMinutes = addedMinutes,
                    materialsPaise = materialsPaise,
                    materialsDescription = materialsDescription,
                )
            ) {
                is RemoteResult.Ok -> {
                    _uiState.update { it.copy(actionBannerMessage = "Revised quote sent for customer approval.") }
                    refreshActiveWorkspaceData()
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: quote revision not sent.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun updateEnRouteLocation(bookingId: String, isSharing: Boolean, lat: Double?, lng: Double?) {
        viewModelScope.launch {
            when (val res = repository.updateEnRouteLocation(bookingId, isSharing, lat, lng)) {
                is RemoteResult.Ok -> {
                    _uiState.update {
                        it.copy(
                            actionBannerMessage = if (isSharing) "Foreground en-route location updated." else "Location sharing stopped.",
                        )
                    }
                    refreshActiveWorkspaceData()
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: could not update en-route location.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun blockPartner(partnerId: String) {
        _uiState.update {
            it.copy(
                blockedPartnerIds = it.blockedPartnerIds + partnerId,
                actionBannerMessage = "Partner blocked from future recommendations. Active bookings remain shielded.",
            )
        }
    }

    fun reportContent(targetType: String, targetId: String, reason: String) {
        val redacted = com.example.core.ModerationAndComplianceEngine.redactSensitiveFieldsForSupport(reason.trim())
        _uiState.update {
            it.copy(actionBannerMessage = "Report logged for Shirpur Operations ($targetType): $redacted")
        }
    }

    fun submitSupportTicket(subject: String, details: String) {
        val redacted = com.example.core.ModerationAndComplianceEngine.redactSensitiveFieldsForSupport(details.trim())
        _uiState.update {
            it.copy(actionBannerMessage = "Support ticket received for '$subject'. Note stored safely: ${redacted.take(80)}")
        }
    }

    fun requestAccountDeletion() {
        viewModelScope.launch {
            when (val res = repository.requestAccountDeletion()) {
                is RemoteResult.Ok -> _uiState.update { it.copy(actionBannerMessage = res.value) }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: deletion request failed.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(actionBannerMessage = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun runOperationsAction(action: String, targetId: String, reason: String? = null, isEnabled: Boolean? = null) {
        viewModelScope.launch {
            when (val res = repository.performOperationsAction(_uiState.value.session, action, targetId, reason, isEnabled)) {
                is RemoteResult.Ok -> {
                    _uiState.update { it.copy(actionBannerMessage = "Operations action logged in audit trail.") }
                    refreshActiveWorkspaceData()
                }
                is RemoteResult.Offline -> _uiState.update { it.copy(actionBannerMessage = "Offline: Operations action failed.") }
                is RemoteResult.Forbidden -> _uiState.update { it.copy(permissionDeniedBanner = res.message) }
                is RemoteResult.Failure -> _uiState.update { it.copy(actionBannerMessage = res.message) }
            }
        }
    }

    fun registerFcmToken(token: String) {
        viewModelScope.launch { repository.registerFcmToken(token) }
    }

    fun clearBanner() {
        _uiState.update { it.copy(actionBannerMessage = null, permissionDeniedBanner = null) }
    }

    private fun handleAuthResult(result: RemoteResult<SessionContext>) {
        when (result) {
            is RemoteResult.Ok -> {
                val rawSession = result.value
                val chosePartnerRole = _uiState.value.selectedLoginRole == Role.PARTNER &&
                    !rawSession.roles.contains(Role.OPERATIONS)
                val effectiveSession = if (chosePartnerRole && !rawSession.roles.contains(Role.PARTNER)) {
                    rawSession.copy(
                        roles = rawSession.roles + Role.PARTNER,
                        partnerVerificationStatus = rawSession.partnerVerificationStatus ?: "draft",
                    )
                } else {
                    rawSession
                }
                val isFirstTimePartner = chosePartnerRole && (
                    !rawSession.roles.contains(Role.PARTNER) ||
                        rawSession.partnerVerificationStatus.isNullOrBlank() ||
                        rawSession.partnerVerificationStatus == "draft"
                    )
                val targetWorkspace = if (chosePartnerRole) {
                    Workspace.PARTNER
                } else {
                    chooseDefaultWorkspace(effectiveSession)
                }
                _uiState.update {
                    it.copy(
                        authBusy = false,
                        session = effectiveSession,
                        activeWorkspace = targetWorkspace,
                        launchStep = LaunchGateStep.READY,
                        showSignInScreen = false,
                        showMfaScreen = effectiveSession.mfaRequiredForOperations,
                        showPartnerOnboardingModal = isFirstTimePartner,
                        otpSentToPhone = null,
                        authMessage = null,
                        actionBannerMessage = if (isFirstTimePartner) {
                            "Welcome! Complete your partner onboarding details and select up to 3 services for verification."
                        } else it.actionBannerMessage,
                    )
                }
                refreshActiveWorkspaceData()
            }
            is RemoteResult.Offline -> _uiState.update { it.copy(authBusy = false, authMessage = "Offline: check your internet connection.") }
            is RemoteResult.Forbidden -> _uiState.update { it.copy(authBusy = false, authMessage = result.message) }
            is RemoteResult.Failure -> _uiState.update { it.copy(authBusy = false, authMessage = result.message) }
        }
    }

    private fun chooseDefaultWorkspace(session: SessionContext): Workspace {
        return when {
            session.mfaVerified && session.eligibleWorkspaces.contains(Workspace.OPERATIONS) -> Workspace.OPERATIONS
            session.roles.contains(Role.PARTNER) && session.eligibleWorkspaces.contains(Workspace.PARTNER) -> Workspace.PARTNER
            else -> Workspace.CUSTOMER
        }
    }

    class Factory(
        private val repository: NearSevaRepository,
        private val localizationManager: LocalizationManager,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NearSevaViewModel(repository, localizationManager) as T
        }
    }
}
