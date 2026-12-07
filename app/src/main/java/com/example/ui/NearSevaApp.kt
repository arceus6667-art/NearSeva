package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.GoogleAuthManager
import com.example.core.LocationHelper
import com.example.core.Workspace
import com.example.core.findActivity
import com.example.data.model.ApprovedReferenceCatalog
import com.example.data.model.PublicPartner
import com.example.data.model.ServiceCategory
import com.example.data.model.UiState
import com.example.notifications.FcmTokenSync
import com.example.ui.components.EnvironmentBanner
import com.example.ui.components.PermissionDeniedCard
import com.example.ui.screens.BookingCreateSheet
import com.example.ui.screens.BookingDetailScreen
import com.example.ui.screens.CustomerBookingsScreen
import com.example.ui.screens.CustomerHomeScreen
import com.example.ui.screens.CustomerProfileScreen
import com.example.core.PartnerVerificationState
import com.example.ui.screens.LanguageOnboardingScreen
import com.example.ui.screens.MfaChallengeScreen
import com.example.ui.screens.OperationsPortalScreen
import com.example.ui.screens.PartnerAvailabilityScreen
import com.example.ui.screens.PartnerEarningsScreen
import com.example.ui.screens.PartnerInboxScreen
import com.example.ui.screens.PartnerJobsScreen
import com.example.ui.screens.PartnerOnboardingSheet
import com.example.ui.screens.PartnerProfileScreen
import com.example.ui.screens.RoleSelectionScreen
import com.example.ui.screens.SignInScreen
import com.example.ui.screens.SplashLogoScreen
import com.example.ui.screens.SupportAndLegalScreen
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.PureWhite
import com.example.ui.viewmodel.LaunchGateStep
import com.example.ui.viewmodel.NearSevaViewModel
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

private object PortalRoutes {
    const val CUSTOMER_HOME = "customer_home"
    const val CUSTOMER_BOOKINGS = "customer_bookings"
    const val CUSTOMER_PROFILE = "customer_profile"
    const val PARTNER_JOBS = "partner_jobs"
    const val PARTNER_AVAILABILITY = "partner_availability"
    const val PARTNER_EARNINGS = "partner_earnings"
    const val PARTNER_INBOX = "partner_inbox"
    const val PARTNER_PROFILE = "partner_profile"
    const val OPERATIONS_ROOT = "operations_root"
}

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String,
)

@Composable
fun NearSevaApp(viewModel: NearSevaViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val firebaseAuth = remember { FirebaseAuth.getInstance() }
    val snackbarHostState = remember { SnackbarHostState() }

    val triggerGoogleSignIn: () -> Unit = {
        viewModel.startGoogleSignIn()
        GoogleAuthManager.onGoogleSignInClicked(
            context = context,
            auth = firebaseAuth,
            credentialManager = credentialManager,
            scope = coroutineScope,
            onAuthSuccess = { user -> viewModel.onGoogleUserAuthenticated(user) },
            onAuthError = { msg -> viewModel.onGoogleAuthError(msg) },
            onAuthCancelled = { viewModel.onGoogleAuthCancelled() },
        )
    }

    var pendingBookingTarget by remember { mutableStateOf<Pair<PublicPartner, ServiceCategory>?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            FcmTokenSync.syncIfFirebaseConfigured(context) { token ->
                viewModel.registerFcmToken(token)
            }
        }
    }

    val activity = remember(context) { context.findActivity() }
    var promptedFineLocationThisSession by remember { mutableStateOf(false) }

    val triggerAutoLocationDetection: () -> Unit = {
        if (LocationHelper.hasLocationPermission(context)) {
            viewModel.startLocationDetection()
            coroutineScope.launch {
                val detected = LocationHelper.detectCurrentLocation(context)
                viewModel.applyApproxLocation(detected)
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            triggerAutoLocationDetection()
        } else {
            viewModel.onLocationPermissionDenied()
        }
    }

    val requestOrDetectLocation: () -> Unit = {
        val hasAny = LocationHelper.hasLocationPermission(context)
        val hasFine = LocationHelper.hasFineLocationPermission(context)
        if (hasAny && (hasFine || promptedFineLocationThisSession)) {
            triggerAutoLocationDetection()
        } else {
            promptedFineLocationThisSession = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                )
            )
        }
    }

    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            triggerAutoLocationDetection()
        }
    }

    LaunchedEffect(state.actionBannerMessage) {
        val msg = state.actionBannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    LaunchedEffect(state.session.isAuthenticated) {
        if (state.session.isAuthenticated) {
            FcmTokenSync.syncIfFirebaseConfigured(context) { token ->
                viewModel.registerFcmToken(token)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        EnvironmentBanner(state.envConfig)

        when {
            state.launchStep == LaunchGateStep.SPLASH -> {
                SplashLogoScreen(onFinished = viewModel::onSplashFinished)
            }
            state.showSupportAndLegalSheet -> {
                BackHandler { viewModel.closeSupportAndLegal() }
                SupportAndLegalScreen(
                    session = state.session,
                    onBack = viewModel::closeSupportAndLegal,
                    onSubmitTicket = viewModel::submitSupportTicket,
                    onRequestDeletion = viewModel::requestAccountDeletion,
                )
            }
            state.launchStep == LaunchGateStep.LANGUAGE -> {
                LanguageOnboardingScreen(
                    selectedLanguage = state.pendingOnboardingLanguage,
                    onSelectLanguage = viewModel::previewOnboardingLanguage,
                    onContinue = viewModel::confirmOnboardingLanguage,
                )
            }
            state.launchStep == LaunchGateStep.ROLE -> {
                RoleSelectionScreen(
                    selectedRole = state.pendingOnboardingRole,
                    onSelectRole = viewModel::selectOnboardingRole,
                    onContinue = viewModel::confirmOnboardingRole,
                    onChangeLanguage = viewModel::backToLanguageSelection,
                )
            }
            state.showMfaScreen -> {
                BackHandler { viewModel.signOut() }
                MfaChallengeScreen(
                    authBusy = state.authBusy,
                    authMessage = state.authMessage,
                    onVerifyMfa = viewModel::verifyStaffMfa,
                    onSignOut = viewModel::signOut,
                )
            }
            state.launchStep == LaunchGateStep.SIGN_IN || state.showSignInScreen -> {
                val mustSignIn = state.launchStep == LaunchGateStep.SIGN_IN || !state.session.isAuthenticated
                BackHandler {
                    if (mustSignIn) viewModel.backToRoleSelection() else viewModel.continueAsGuest()
                }
                SignInScreen(
                    language = state.language,
                    otpSentToPhone = state.otpSentToPhone,
                    authBusy = state.authBusy,
                    authMessage = state.authMessage,
                    selectedLoginRole = state.selectedLoginRole,
                    requireSignIn = mustSignIn,
                    onSelectLoginRole = viewModel::selectLoginRole,
                    onSelectLanguage = viewModel::setLanguage,
                    onContinueWithGoogle = triggerGoogleSignIn,
                    onSendOtp = { phone -> viewModel.sendOtp(phone, activity) },
                    onVerifyOtp = viewModel::verifyOtp,
                    onResendOtp = { viewModel.resendOtp(activity) },
                    onResetOtpPhone = viewModel::resetOtpPhone,
                    onEmailSignIn = viewModel::signInEmail,
                    onCustomerEmailSignUp = viewModel::signUpCustomerEmail,
                    onJoinAsPartnerClick = viewModel::openJoinAsPartner,
                    onBrowseGuestClick = viewModel::continueAsGuest,
                    onBackToRoleClick = viewModel::backToRoleSelection,
                    onSupportClick = viewModel::openSupportAndLegal,
                    onDemoSignInClick = viewModel::signInAsDemoUser,
                )
            }
            else -> {
                val navController = rememberNavController()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                val navItems = remember(state.activeWorkspace) {
                    when (state.activeWorkspace) {
                        Workspace.CUSTOMER -> listOf(
                            NavDestinationItem(PortalRoutes.CUSTOMER_HOME, R.string.nav_home, Icons.Rounded.Home, "nav_customer_home"),
                            NavDestinationItem(PortalRoutes.CUSTOMER_BOOKINGS, R.string.nav_bookings, Icons.Rounded.CalendarMonth, "nav_customer_bookings"),
                            NavDestinationItem(PortalRoutes.CUSTOMER_PROFILE, R.string.nav_profile, Icons.Rounded.Person, "nav_customer_profile"),
                        )
                        Workspace.PARTNER -> listOf(
                            NavDestinationItem(PortalRoutes.PARTNER_JOBS, R.string.nav_jobs, Icons.Rounded.Work, "nav_partner_jobs"),
                            NavDestinationItem(PortalRoutes.PARTNER_AVAILABILITY, R.string.nav_availability, Icons.Rounded.Schedule, "nav_partner_availability"),
                            NavDestinationItem(PortalRoutes.PARTNER_EARNINGS, R.string.nav_earnings, Icons.Rounded.AccountBalanceWallet, "nav_partner_earnings"),
                            NavDestinationItem(PortalRoutes.PARTNER_INBOX, R.string.nav_inbox, Icons.Rounded.Notifications, "nav_partner_inbox"),
                            NavDestinationItem(PortalRoutes.PARTNER_PROFILE, R.string.nav_profile, Icons.Rounded.Person, "nav_partner_profile"),
                        )
                        Workspace.OPERATIONS -> listOf(
                            NavDestinationItem(PortalRoutes.OPERATIONS_ROOT, R.string.nav_operations, Icons.Rounded.AdminPanelSettings, "nav_operations"),
                        )
                    }
                }

                LaunchedEffect(state.activeWorkspace, state.session.partnerVerificationStatus, currentRoute) {
                    val partnerVerified = PartnerVerificationState.fromKey(state.session.partnerVerificationStatus) ==
                        PartnerVerificationState.VERIFIED
                    val targetRoute = if (state.activeWorkspace == Workspace.PARTNER && !partnerVerified) {
                        PortalRoutes.PARTNER_PROFILE
                    } else {
                        navItems.first().route
                    }
                    if (currentRoute != null && navItems.none { it.route == currentRoute }) {
                        navController.navigate(targetRoute) {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }

                BoxWithConstraints(modifier = Modifier.weight(1f)) {
                    val isWideScreen = maxWidth >= 680.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!isWideScreen && state.selectedBooking == null && navItems.size > 1) {
                                NavigationBar(containerColor = PureWhite) {
                                    navItems.forEach { item ->
                                        NavigationBarItem(
                                            selected = currentRoute == item.route,
                                            onClick = {
                                                navController.navigate(item.route) {
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(item.icon, contentDescription = stringResource(item.labelRes)) },
                                            label = { Text(stringResource(item.labelRes)) },
                                            modifier = Modifier.testTag(item.testTag),
                                        )
                                    }
                                }
                            }
                        },
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            if (isWideScreen && state.selectedBooking == null && navItems.size > 1) {
                                NavigationRail(containerColor = PureWhite) {
                                    navItems.forEach { item ->
                                        NavigationRailItem(
                                            selected = currentRoute == item.route,
                                            onClick = {
                                                navController.navigate(item.route) {
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            },
                                            icon = { Icon(item.icon, contentDescription = stringResource(item.labelRes), tint = MintPrimary) },
                                            label = { Text(stringResource(item.labelRes)) },
                                            modifier = Modifier.testTag(item.testTag),
                                        )
                                    }
                                }
                            }

                            Box(modifier = Modifier.weight(1f)) {
                                if (state.permissionDeniedBanner != null) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        PermissionDeniedCard(
                                            reason = state.permissionDeniedBanner,
                                            onBack = viewModel::clearBanner,
                                        )
                                    }
                                } else if (state.selectedBooking != null) {
                                    val booking = state.selectedBooking!!
                                    BackHandler { viewModel.closeBookingDetail() }
                                    BookingDetailScreen(
                                        booking = booking,
                                        events = state.selectedBookingEvents,
                                        payments = state.selectedBookingPayments,
                                        quoteRevisions = state.selectedBookingRevisions,
                                        customerJobOtp = state.customerJobStartOtp,
                                        onBack = viewModel::closeBookingDetail,
                                        onRequestJobOtp = { viewModel.requestCustomerJobOtp(booking.id) },
                                        onRespondRevision = { revId, approve ->
                                            viewModel.respondToQuoteRevision(booking.id, revId, approve)
                                        },
                                        onConfirmCompletion = {
                                            viewModel.transitionBookingStatus(booking.id, "completed", "Confirmed by customer")
                                        },
                                        onCancelBooking = {
                                            viewModel.transitionBookingStatus(booking.id, "cancelled", "Cancelled by customer")
                                        },
                                        onRaiseDispute = {
                                            viewModel.transitionBookingStatus(booking.id, "disputed", "Customer raised issue")
                                        },
                                        onSubmitReview = { rating, comment, acceptedRules ->
                                            viewModel.submitBookingReview(booking.id, rating, comment, acceptedRules)
                                        },
                                        onOpenSupport = viewModel::openSupportAndLegal,
                                    )
                                } else {
                                    val initialStartRoute = remember {
                                        when (state.activeWorkspace) {
                                            Workspace.CUSTOMER -> PortalRoutes.CUSTOMER_HOME
                                            Workspace.PARTNER -> {
                                                val verified = PartnerVerificationState.fromKey(state.session.partnerVerificationStatus) ==
                                                    PartnerVerificationState.VERIFIED
                                                if (verified) PortalRoutes.PARTNER_JOBS else PortalRoutes.PARTNER_PROFILE
                                            }
                                            Workspace.OPERATIONS -> PortalRoutes.OPERATIONS_ROOT
                                        }
                                    }
                                    NavHost(
                                        navController = navController,
                                        startDestination = initialStartRoute,
                                    ) {
                                        composable(PortalRoutes.CUSTOMER_HOME) {
                                            CustomerHomeScreen(
                                                language = state.language,
                                                session = state.session,
                                                selectedLocalityId = state.selectedLocalityId,
                                                selectedCategoryId = state.selectedCategoryId,
                                                searchQuery = state.searchQuery,
                                                sortBySoonest = state.sortBySoonest,
                                                serviceabilityNotice = state.serviceabilityNotice,
                                                blockedPartnerIds = state.blockedPartnerIds,
                                                catalogState = state.catalogState,
                                                onSelectLocality = viewModel::selectLocality,
                                                onCheckManualLocality = viewModel::checkManualLocalityInput,
                                                onRequestApproxLocation = requestOrDetectLocation,
                                                onSelectCategory = viewModel::selectCategory,
                                                onToggleSoonest = viewModel::toggleSoonestFilter,
                                                onSearchChange = viewModel::updateSearchQuery,
                                                onRetryCatalog = viewModel::refreshPublicCatalog,
                                                onBookPartner = { partner, category ->
                                                    if (!state.session.isAuthenticated) {
                                                        viewModel.openSignIn()
                                                    } else {
                                                        pendingBookingTarget = partner to category
                                                    }
                                                },
                                                onBlockPartner = viewModel::blockPartner,
                                                onReportPartner = { partnerId ->
                                                    viewModel.reportContent("partner", partnerId, "Reported from profile")
                                                },
                                                onSignInClick = { viewModel.openSignIn() },
                                                onJoinAsPartner = viewModel::openJoinAsPartner,
                                                onSwitchWorkspace = viewModel::switchWorkspace,
                                                authBusy = state.authBusy,
                                                onContinueWithGoogle = triggerGoogleSignIn,
                                                detectedLocation = state.detectedLocation,
                                                isDetectingLocation = state.isDetectingLocation,
                                                onVerifyInGoogleMaps = { lat, lng, label ->
                                                    LocationHelper.openInGoogleMaps(context, lat, lng, label)
                                                },
                                                onVerifyAreaInGoogleMaps = { query ->
                                                    LocationHelper.openAreaInGoogleMaps(context, query)
                                                },
                                                onDemoSignInClick = viewModel::signInAsDemoUser,
                                            )
                                        }
                                        composable(PortalRoutes.CUSTOMER_BOOKINGS) {
                                            CustomerBookingsScreen(
                                                session = state.session,
                                                bookingsState = state.bookingsState,
                                                onRetry = viewModel::refreshActiveWorkspaceData,
                                                onSignInClick = { viewModel.openSignIn() },
                                                onOpenBooking = viewModel::openBookingDetail,
                                            )
                                        }
                                        composable(PortalRoutes.CUSTOMER_PROFILE) {
                                            CustomerProfileScreen(
                                                language = state.language,
                                                session = state.session,
                                                activeWorkspace = state.activeWorkspace,
                                                onSelectLanguage = viewModel::setLanguage,
                                                onSwitchWorkspace = viewModel::switchWorkspace,
                                                onJoinAsPartner = viewModel::openJoinAsPartner,
                                                onRequestNotifications = {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    } else {
                                                        FcmTokenSync.syncIfFirebaseConfigured(context) { token ->
                                                            viewModel.registerFcmToken(token)
                                                        }
                                                    }
                                                },
                                                onOpenSupportAndLegal = viewModel::openSupportAndLegal,
                                                onSignInClick = { viewModel.openSignIn() },
                                                onSignOut = viewModel::signOut,
                                                authBusy = state.authBusy,
                                                onContinueWithGoogle = triggerGoogleSignIn,
                                            )
                                        }
                                        composable(PortalRoutes.PARTNER_JOBS) {
                                            PartnerJobsScreen(
                                                partnerState = state.partnerState,
                                                onRetry = viewModel::refreshActiveWorkspaceData,
                                                onTransitionJob = { bookingId, toStatus ->
                                                    viewModel.transitionBookingStatus(bookingId, toStatus)
                                                },
                                                onVerifyJobOtp = viewModel::verifyPartnerJobOtp,
                                                onShareEnRouteLocation = { bookingId ->
                                                    coroutineScope.launch {
                                                        val loc = LocationHelper.detectCurrentLocation(context)
                                                            ?: LocationHelper.getLastApproximateLocation(context)
                                                        viewModel.updateEnRouteLocation(bookingId, true, loc?.lat, loc?.lng)
                                                    }
                                                },
                                                onProposeQuoteRevision = viewModel::proposeQuoteRevision,
                                                onOpenOnboarding = {
                                                    navController.navigate(PortalRoutes.PARTNER_PROFILE) {
                                                        launchSingleTop = true
                                                    }
                                                },
                                            )
                                        }
                                        composable(PortalRoutes.PARTNER_AVAILABILITY) {
                                            PartnerAvailabilityScreen(
                                                language = state.language,
                                                partnerState = state.partnerState,
                                                onRetry = viewModel::refreshActiveWorkspaceData,
                                                onOpenServiceZoneInMaps = { query ->
                                                    LocationHelper.openAreaInGoogleMaps(context, query)
                                                },
                                                onSaveScheduleAndRates = { displayName, bio, primaryLocId, localityIds, rates, weekly, oneOff ->
                                                    viewModel.submitPartnerOnboarding(
                                                        displayName = displayName,
                                                        bio = bio,
                                                        submitForReview = false,
                                                        primaryLocalityId = primaryLocId,
                                                        serviceLocalityIds = localityIds,
                                                        serviceRates = rates,
                                                        weeklyAvailability = weekly,
                                                        oneOffOverrides = oneOff,
                                                        closeModalOnSuccess = false,
                                                    )
                                                },
                                            )
                                        }
                                        composable(PortalRoutes.PARTNER_EARNINGS) {
                                            PartnerEarningsScreen(
                                                partnerState = state.partnerState,
                                                onRetry = viewModel::refreshActiveWorkspaceData,
                                                onInitiateBankOnboarding = viewModel::initiateBankOnboarding,
                                            )
                                        }
                                        composable(PortalRoutes.PARTNER_INBOX) {
                                            PartnerInboxScreen(
                                                partnerState = state.partnerState,
                                                onRetry = viewModel::refreshActiveWorkspaceData,
                                            )
                                        }
                                        composable(PortalRoutes.PARTNER_PROFILE) {
                                            PartnerProfileScreen(
                                                language = state.language,
                                                session = state.session,
                                                activeWorkspace = state.activeWorkspace,
                                                partnerState = state.partnerState,
                                                uploadedKycPath = state.uploadedKycPath,
                                                uploadedAvatarPath = state.uploadedAvatarPath,
                                                kycConsentAccepted = state.kycConsentAccepted,
                                                onSelectLanguage = viewModel::setLanguage,
                                                onSwitchWorkspace = viewModel::switchWorkspace,
                                                onUploadAvatarUri = viewModel::uploadPartnerAvatar,
                                                onUploadKycUri = viewModel::uploadKycPhoto,
                                                onSubmitKycConsent = viewModel::submitKycWithConsent,
                                                onInitiateBankOnboarding = viewModel::initiateBankOnboarding,
                                                onSubmitOnboarding = { displayName, bio, submitForReview, primaryLocId, localityIds, expYears, languages, rates ->
                                                    viewModel.submitPartnerOnboarding(
                                                        displayName = displayName,
                                                        bio = bio,
                                                        submitForReview = submitForReview,
                                                        primaryLocalityId = primaryLocId,
                                                        serviceLocalityIds = localityIds,
                                                        experienceYears = expYears,
                                                        languages = languages,
                                                        serviceRates = rates,
                                                    )
                                                },
                                                onOpenSupportAndLegal = viewModel::openSupportAndLegal,
                                                onSignOut = viewModel::signOut,
                                                uploadedAadhaarPath = state.uploadedAadhaarPath,
                                                uploadedPanPath = state.uploadedPanPath,
                                                onUploadAadhaarUri = viewModel::uploadAadhaarPhoto,
                                                onUploadPanUri = viewModel::uploadPanPhoto,
                                                onOpenServiceZoneInMaps = { query ->
                                                    LocationHelper.openAreaInGoogleMaps(context, query)
                                                },
                                                onSubmitExtendedRegistration = { legalFullName, dob, expertise, bio, submitForReview, primaryLocId, localityIds, expYears, languages, rates, bName, bAcc, ifsc, hourlyPaise, contactPhone ->
                                                    viewModel.submitPartnerOnboarding(
                                                        displayName = legalFullName,
                                                        bio = bio,
                                                        submitForReview = submitForReview,
                                                        primaryLocalityId = primaryLocId,
                                                        serviceLocalityIds = localityIds,
                                                        experienceYears = expYears,
                                                        languages = languages,
                                                        serviceRates = rates,
                                                        legalFullName = legalFullName,
                                                        dateOfBirth = dob,
                                                        expertiseField = expertise,
                                                        bankName = bName,
                                                        bankAccountNumber = bAcc,
                                                        ifscCode = ifsc,
                                                        customHourlyRatePaise = hourlyPaise,
                                                        contactPhone = contactPhone,
                                                    )
                                                },
                                            )
                                        }
                                        composable(PortalRoutes.OPERATIONS_ROOT) {
                                            OperationsPortalScreen(
                                                language = state.language,
                                                session = state.session,
                                                activeWorkspace = state.activeWorkspace,
                                                operationsState = state.operationsState,
                                                onRetry = viewModel::refreshActiveWorkspaceData,
                                                onSwitchWorkspace = viewModel::switchWorkspace,
                                                onAction = viewModel::runOperationsAction,
                                                onSignOut = viewModel::signOut,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingBookingTarget?.let { (partner, category) ->
        val catalog = (state.catalogState as? UiState.Success)?.data
        val localities = catalog?.localities ?: ApprovedReferenceCatalog.shirpurLocalities
        val locality = localities.firstOrNull { it.id == state.selectedLocalityId } ?: localities.first()
        val categories = catalog?.categories ?: ApprovedReferenceCatalog.publishedCategories

        BookingCreateSheet(
            language = state.language,
            partner = partner,
            initialCategory = category,
            categories = categories,
            locality = locality,
            detectedLocation = state.detectedLocation,
            onRequestApproxLocation = requestOrDetectLocation,
            onVerifyInGoogleMaps = { lat, lng, label ->
                LocationHelper.openInGoogleMaps(context, lat, lng, label)
            },
            onVerifyAreaInGoogleMaps = { query ->
                LocationHelper.openAreaInGoogleMaps(context, query)
            },
            onDismiss = { pendingBookingTarget = null },
            onConfirmBooking = { categoryId, address, slotUtcIso, durationMins, isUrgent, idempotencyKey, notes ->
                viewModel.createBooking(
                    partner = partner,
                    categoryId = categoryId,
                    address = address,
                    slotUtcIso = slotUtcIso,
                    durationMinutes = durationMins,
                    isUrgent = isUrgent,
                    idempotencyKey = idempotencyKey,
                    notes = notes,
                ) {
                    pendingBookingTarget = null
                }
            },
        )
    }

    if (state.showPartnerOnboardingModal) {
        PartnerOnboardingSheet(
            language = state.language,
            initialEmail = state.session.email,
            initialPhone = state.session.phone,
            uploadedKycPath = state.uploadedKycPath,
            uploadedAadhaarPath = state.uploadedAadhaarPath,
            uploadedPanPath = state.uploadedPanPath,
            onDismiss = viewModel::closeJoinAsPartner,
            onUploadKycUri = viewModel::uploadKycPhoto,
            onUploadAadhaarUri = viewModel::uploadAadhaarPhoto,
            onUploadPanUri = viewModel::uploadPanPhoto,
            onSubmitKycConsent = viewModel::submitKycWithConsent,
            onOpenServiceZoneInMaps = { query ->
                LocationHelper.openAreaInGoogleMaps(context, query)
            },
            onSubmitOnboarding = { legalFullName, contactPhone, dob, expertise, hourlyPaise, categoryIds, localityIds, bankName, bankAcc, ifsc, submitForReview ->
                val rates = categoryIds.distinct().take(3).map { catId ->
                    com.example.data.repository.ServiceRateInput(
                        categoryId = catId,
                        hourlyRatePaise = hourlyPaise,
                    )
                }
                val primaryLoc = localityIds.firstOrNull() ?: state.selectedLocalityId
                viewModel.submitPartnerOnboarding(
                    displayName = legalFullName,
                    bio = expertise,
                    submitForReview = submitForReview,
                    primaryLocalityId = primaryLoc,
                    serviceLocalityIds = localityIds.ifEmpty { listOf(primaryLoc) },
                    serviceRates = rates,
                    legalFullName = legalFullName,
                    dateOfBirth = dob,
                    expertiseField = expertise,
                    bankName = bankName,
                    bankAccountNumber = bankAcc,
                    ifscCode = ifsc,
                    customHourlyRatePaise = hourlyPaise,
                    contactPhone = contactPhone,
                )
            },
        )
    }
}
