package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.core.ApproxLocation
import com.example.core.CheckoutCalculator
import com.example.core.DateTimeUtil
import com.example.core.MoneyFormatter
import com.example.core.PricingRuleSnapshot
import com.example.core.ServiceabilityResult
import com.example.core.SessionContext
import com.example.core.Workspace
import com.example.data.model.ApprovedReferenceCatalog
import com.example.data.model.Booking
import com.example.data.model.BookingEvent
import com.example.data.model.Locality
import com.example.data.model.PaymentEvent
import com.example.data.model.PublicPartner
import com.example.data.model.QuoteRevisionRecord
import com.example.data.model.ServiceCategory
import com.example.data.model.UiState
import com.example.data.repository.CatalogSnapshot
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.CompactPartnerCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.LanguageSelectorCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.OfflineStateCard
import com.example.ui.components.PartnerProfileSheet
import com.example.ui.components.PermissionDeniedCard
import com.example.ui.components.ShirpurLocalityHeaderChip
import com.example.ui.components.ShirpurServiceZoneCard
import com.example.ui.components.StateIllustrationCard
import com.example.ui.components.WorkspaceSwitcherCard
import com.example.ui.components.categoryIcon
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoftSurface
import com.example.ui.theme.ObsidianDark
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.OnMintContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RatingGold
import com.example.ui.theme.SevaOrange
import com.example.ui.theme.SoftCanvas
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.SurfaceMuted
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerHomeScreen(
    language: AppLanguage,
    session: SessionContext,
    selectedLocalityId: String,
    selectedCategoryId: String?,
    searchQuery: String,
    sortBySoonest: Boolean,
    serviceabilityNotice: ServiceabilityResult?,
    blockedPartnerIds: Set<String>,
    catalogState: UiState<CatalogSnapshot>,
    onSelectLocality: (String) -> Unit,
    onCheckManualLocality: (String) -> Unit,
    onRequestApproxLocation: () -> Unit,
    onSelectCategory: (String?) -> Unit,
    onToggleSoonest: () -> Unit,
    onSearchChange: (String) -> Unit,
    onRetryCatalog: () -> Unit,
    onBookPartner: (PublicPartner, ServiceCategory) -> Unit,
    onBlockPartner: (String) -> Unit,
    onReportPartner: (String) -> Unit,
    onSignInClick: () -> Unit,
    onJoinAsPartner: () -> Unit,
    onSwitchWorkspace: (Workspace) -> Unit = {},
    authBusy: Boolean = false,
    onContinueWithGoogle: () -> Unit = onSignInClick,
    detectedLocation: ApproxLocation? = null,
    isDetectingLocation: Boolean = false,
    onVerifyInGoogleMaps: (Double, Double, String) -> Unit = { _, _, _ -> },
    onVerifyAreaInGoogleMaps: (String) -> Unit = {},
    onDemoSignInClick: () -> Unit = {},
) {
    var showLocalitySheet by remember { mutableStateOf(false) }
    var manualLocalityInput by remember { mutableStateOf("") }
    var inspectedPartner by remember { mutableStateOf<PublicPartner?>(null) }
    var showAllCategories by remember { mutableStateOf(false) }

    val snapshot = (catalogState as? UiState.Success)?.data
    val localities = snapshot?.localities ?: ApprovedReferenceCatalog.shirpurLocalities
    val selectedLocality = localities.firstOrNull { it.id == selectedLocalityId } ?: localities.first()
    val categories = snapshot?.categories ?: ApprovedReferenceCatalog.publishedCategories

    val filteredCategories = remember(categories, searchQuery, language) {
        if (searchQuery.isBlank()) categories
        else categories.filter { it.label(language).contains(searchQuery.trim(), ignoreCase = true) }
    }

    val visibleCategories = remember(filteredCategories, showAllCategories, searchQuery) {
        if (showAllCategories || searchQuery.isNotBlank()) filteredCategories
        else filteredCategories.take(3)
    }

    val filteredPartners = remember(snapshot, searchQuery, selectedCategoryId, sortBySoonest, blockedPartnerIds) {
        val all = snapshot?.partners.orEmpty().filterNot { blockedPartnerIds.contains(it.partnerId) }
        val byCat = if (selectedCategoryId == null) all
        else all.filter { it.acceptedCategories.isEmpty() || it.acceptedCategories.contains(selectedCategoryId) }
        val byQuery = if (searchQuery.isBlank()) byCat
        else byCat.filter {
            it.displayName.contains(searchQuery.trim(), ignoreCase = true) ||
                it.bio.contains(searchQuery.trim(), ignoreCase = true)
        }
        if (sortBySoonest) {
            byQuery.sortedWith(compareByDescending<PublicPartner> { it.isAvailableNow }.thenBy { it.hourlyRatePaise })
        } else {
            byQuery
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShirpurLocalityHeaderChip(
                    localityName = selectedLocality.label(language),
                    onClick = { showLocalitySheet = true },
                )
                if (!session.isAuthenticated) {
                    Button(
                        onClick = onSignInClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MintPrimary,
                            contentColor = PureWhite,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("home_sign_in_chip"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sign_in_title),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                } else {
                    Surface(
                        color = if (session.isDemoPreview) MintSoftSurface else PureWhite,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (session.isDemoPreview) MintPrimary else BorderHairline),
                    ) {
                        Text(
                            text = if (session.isDemoPreview) stringResource(R.string.demo_user_badge) else stringResource(R.string.app_name),
                            style = if (session.isDemoPreview) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                            color = MintPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        if (!session.isAuthenticated) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderHairline),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.sign_in_subtitle),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        ContinueWithGoogleButton(
                            enabled = !authBusy,
                            loading = authBusy,
                            onClick = onContinueWithGoogle,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onDemoSignInClick,
                            enabled = !authBusy,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("home_demo_user_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.demo_user_signin_cta),
                                color = MintPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(
                                onClick = onSignInClick,
                                modifier = Modifier.testTag("home_other_sign_in_link"),
                            ) {
                                Text(
                                    text = "${stringResource(R.string.phone_sign_in_title)} / ${stringResource(R.string.other_sign_in_options)}",
                                    color = MintPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (session.eligibleWorkspaces.size > 1) {
            item {
                WorkspaceSwitcherCard(
                    eligibleWorkspaces = session.eligibleWorkspaces,
                    activeWorkspace = Workspace.CUSTOMER,
                    onSwitchWorkspace = onSwitchWorkspace,
                )
            }
        }

        if (!session.isAuthenticated) {
            item {
                LocationVerificationCard(
                    language = language,
                    selectedLocality = selectedLocality,
                    detectedLocation = detectedLocation,
                    isDetectingLocation = isDetectingLocation,
                    serviceabilityNotice = serviceabilityNotice,
                    onAutoDetectClick = onRequestApproxLocation,
                    onSelectAreaClick = { showLocalitySheet = true },
                    onVerifyInGoogleMaps = onVerifyInGoogleMaps,
                    onVerifyAreaInGoogleMaps = onVerifyAreaInGoogleMaps,
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_services_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MintPrimary) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = null)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PureWhite, RoundedCornerShape(16.dp))
                    .testTag("service_search_input"),
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianDark),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(ObsidianDark, ObsidianElevated),
                            ),
                        )
                        .padding(18.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                color = PureWhite.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = MintContainer,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.pay_after_service_badge).uppercase(Locale.getDefault()),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PureWhite,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.city_badge_shirpur),
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite.copy(alpha = 0.72f),
                            )
                        }
                        Text(
                            text = stringResource(R.string.uc_assurance_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                        )
                        Text(
                            text = stringResource(R.string.uc_assurance_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite.copy(alpha = 0.8f),
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.explore_services_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = InkPrimary,
                )
                if (selectedCategoryId != null) {
                    TextButton(onClick = { onSelectCategory(null) }) {
                        Text("Show all", color = MintPrimary)
                    }
                }
            }
        }

        // First 3 services (Electrician, Plumber, Carpenter) + inline View more expansion
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                visibleCategories.chunked(3).forEach { rowCats ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowCats.forEach { cat ->
                            val isSelected = selectedCategoryId == cat.id
                            Surface(
                                color = if (isSelected) MintSoftSurface else PureWhite,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) MintPrimary else BorderHairline),
                                shadowElevation = if (isSelected) 2.dp else 0.5.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onSelectCategory(cat.id) }
                                    .minimumInteractiveComponentSize()
                                    .testTag("category_tile_${cat.slug}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Surface(
                                        color = if (isSelected) MintContainer else SurfaceMuted,
                                        shape = CircleShape,
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = categoryIcon(cat.iconKey),
                                                contentDescription = cat.label(language),
                                                tint = if (isSelected) MintPrimary else ObsidianDark,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = cat.label(language),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = InkPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "From ${MoneyFormatter.formatPaise(cat.basePricePaise)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = InkMuted,
                                    )
                                    if (cat.isNonMedicalDisclaimer || cat.slug == "beauty-wellness") {
                                        Text(
                                            text = "Wellness",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MintPrimary,
                                        )
                                    }
                                }
                            }
                        }
                        repeat(3 - rowCats.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                if (searchQuery.isBlank() && filteredCategories.size > 3) {
                    val hiddenCount = filteredCategories.size - 3
                    OutlinedButton(
                        onClick = { showAllCategories = !showAllCategories },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("view_more_categories_button"),
                    ) {
                        Text(
                            text = if (showAllCategories) {
                                stringResource(R.string.categories_view_less)
                            } else {
                                "${stringResource(R.string.categories_view_more)} (+$hiddenCount)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MintPrimary,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (showAllCategories) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MintPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.nearby_partners_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary,
                    )
                    if (snapshot?.usingSamplePartners == true) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = MintSoftSurface,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.sample_preview_badge),
                                style = MaterialTheme.typography.labelMedium,
                                color = MintPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                FilterChip(
                    selected = sortBySoonest,
                    onClick = onToggleSoonest,
                    leadingIcon = { Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(stringResource(R.string.soonest_available)) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MintContainer),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("soonest_filter_chip"),
                )
            }
        }

        when (catalogState) {
            is UiState.Loading -> item { LoadingStateCard() }
            is UiState.Offline -> item { OfflineStateCard(onRetry = onRetryCatalog) }
            is UiState.PermissionDenied -> item { PermissionDeniedCard(catalogState.reason) }
            is UiState.Error -> item { ErrorRetryCard(catalogState.message, onRetry = onRetryCatalog) }
            is UiState.Success -> {
                if (filteredPartners.isEmpty()) {
                    item {
                        StateIllustrationCard(
                            drawableRes = R.drawable.img_empty_bookings,
                            title = stringResource(R.string.state_empty_partners_title),
                            body = stringResource(R.string.state_empty_partners_body, selectedLocality.label(language)),
                            actionLabel = stringResource(R.string.select_another_area),
                            onAction = { showLocalitySheet = true },
                            testTag = "empty_partners_state",
                        )
                    }
                } else {
                    val activeCategory = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.first()
                    items(filteredPartners, key = { it.partnerId }) { partner ->
                        val locName = localities.firstOrNull { it.id == partner.primaryLocalityId }?.label(language)
                            ?: selectedLocality.label(language)
                        CompactPartnerCard(
                            partner = partner,
                            localityName = locName,
                            onViewProfile = { inspectedPartner = partner },
                            onBookClick = { onBookPartner(partner, activeCategory) },
                        )
                    }
                }
            }
        }
    }

    inspectedPartner?.let { partner ->
        val activeCategory = categories.firstOrNull { it.id == selectedCategoryId } ?: categories.first()
        val locName = localities.firstOrNull { it.id == partner.primaryLocalityId }?.label(language)
            ?: selectedLocality.label(language)
        PartnerProfileSheet(
            language = language,
            partner = partner,
            localityName = locName,
            categories = categories,
            onDismiss = { inspectedPartner = null },
            onBookClick = {
                inspectedPartner = null
                onBookPartner(partner, activeCategory)
            },
            onBlockPartner = { id ->
                inspectedPartner = null
                onBlockPartner(id)
            },
            onReportPartner = { id ->
                inspectedPartner = null
                onReportPartner(id)
            },
            onOpenServiceZoneInMaps = onVerifyAreaInGoogleMaps,
        )
    }

    if (showLocalitySheet) {
        ModalBottomSheet(onDismissRequest = { showLocalitySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.select_locality),
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                LocationVerificationCard(
                    language = language,
                    selectedLocality = selectedLocality,
                    detectedLocation = detectedLocation,
                    isDetectingLocation = isDetectingLocation,
                    serviceabilityNotice = serviceabilityNotice,
                    onAutoDetectClick = onRequestApproxLocation,
                    onSelectAreaClick = { },
                    onVerifyInGoogleMaps = onVerifyInGoogleMaps,
                    onVerifyAreaInGoogleMaps = onVerifyAreaInGoogleMaps,
                    showSelectAreaButton = false,
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = manualLocalityInput,
                    onValueChange = { manualLocalityInput = it },
                    label = { Text(stringResource(R.string.manual_locality_hint)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_locality_input"),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            onCheckManualLocality(manualLocalityInput)
                            showLocalitySheet = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("check_locality_button"),
                    ) {
                        Text("Check area")
                    }
                    OutlinedButton(
                        onClick = {
                            onRequestApproxLocation()
                            showLocalitySheet = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("use_approx_location_button"),
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.use_current_location), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                localities.forEach { loc: Locality ->
                    val chosen = loc.id == selectedLocalityId
                    Surface(
                        color = if (chosen) MintSoftSurface else PureWhite,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (chosen) MintPrimary else BorderHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectLocality(loc.id)
                                showLocalitySheet = false
                            }
                            .minimumInteractiveComponentSize()
                            .testTag("locality_option_${loc.slug}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = loc.label(language),
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Text(
                                text = loc.pincode,
                                style = MaterialTheme.typography.labelMedium,
                                color = InkMuted,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingCreateSheet(
    language: AppLanguage,
    partner: PublicPartner,
    initialCategory: ServiceCategory,
    categories: List<ServiceCategory>,
    locality: Locality,
    pricingRule: PricingRuleSnapshot = PricingRuleSnapshot(),
    detectedLocation: ApproxLocation? = null,
    onRequestApproxLocation: () -> Unit = {},
    onVerifyInGoogleMaps: (Double, Double, String) -> Unit = { _, _, _ -> },
    onVerifyAreaInGoogleMaps: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onConfirmBooking: (
        categoryId: String,
        address: String,
        slotUtcIso: String,
        durationMinutes: Int,
        isUrgent: Boolean,
        idempotencyKey: String,
        notes: String,
    ) -> Unit,
) {
    var chosenCategory by remember { mutableStateOf(initialCategory) }
    val slots = remember { DateTimeUtil.upcomingIstSlots() }
    var chosenSlot by remember { mutableStateOf(slots.first()) }
    var durationMinutes by remember { mutableIntStateOf(maxOf(60, partner.minBillableMinutes)) }
    var isUrgent by remember { mutableStateOf(false) }
    var address by remember(detectedLocation?.geocodedAddress) {
        mutableStateOf(detectedLocation?.geocodedAddress.orEmpty())
    }
    var notes by remember { mutableStateOf("") }
    val idempotencyKey = remember { UUID.randomUUID().toString() }

    val hourlyRate = if (partner.hourlyRatePaise > 0) partner.hourlyRatePaise else chosenCategory.basePricePaise
    val breakdown = remember(hourlyRate, durationMinutes, partner.minBillableMinutes, isUrgent, pricingRule) {
        CheckoutCalculator.calculate(
            hourlyRatePaise = hourlyRate,
            requestedMinutes = durationMinutes,
            minBillableMinutes = partner.minBillableMinutes,
            isUrgent = isUrgent,
            rule = pricingRule,
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("checkout_sheet"),
        ) {
            Text(
                text = stringResource(R.string.book_service_title, partner.displayName),
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                color = MintSoftSurface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MintContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_pay_after_service_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = MintPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.pay_after_service_badge),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = OnMintContainer,
                        )
                        Text(
                            text = stringResource(R.string.pay_after_service_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = stringResource(R.string.choose_service), style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories, key = { it.id }) { cat ->
                    FilterChip(
                        selected = cat.id == chosenCategory.id,
                        onClick = { chosenCategory = cat },
                        label = { Text(cat.label(language)) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MintContainer),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(text = "Scheduled duration (min ${partner.minBillableMinutes} min)", style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 90, 120).filter { it >= partner.minBillableMinutes }.forEach { mins ->
                    FilterChip(
                        selected = durationMinutes == mins,
                        onClick = { durationMinutes = mins },
                        label = { Text("${mins}m") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MintContainer),
                    )
                }
            }

            if (partner.isAvailableNow && pricingRule.urgencyEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MintSoftSurface),
                    border = BorderStroke(1.dp, MintContainer),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.urgent_booking), style = MaterialTheme.typography.titleMedium, color = OnMintContainer)
                            Text(
                                text = "${stringResource(R.string.urgent_eta_range)} (+${MoneyFormatter.formatPaise(pricingRule.urgencyFeePaise)})",
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary,
                            )
                        }
                        Switch(
                            checked = isUrgent,
                            onCheckedChange = { isUrgent = it },
                            modifier = Modifier.testTag("urgent_booking_switch"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(text = stringResource(R.string.choose_slot_ist), style = MaterialTheme.typography.labelLarge)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(slots, key = { it.startUtcIso }) { slot ->
                    FilterChip(
                        selected = slot.startUtcIso == chosenSlot.startUtcIso,
                        onClick = { chosenSlot = slot },
                        label = { Text(slot.displayLabelIst) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MintContainer),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(stringResource(R.string.service_address_label, locality.label(language))) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("booking_address_input"),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val gpsAddr = detectedLocation?.geocodedAddress
                        if (!gpsAddr.isNullOrBlank()) {
                            address = gpsAddr
                        } else {
                            onRequestApproxLocation()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("checkout_use_gps_button"),
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.location_fill_from_gps),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (detectedLocation != null) {
                            onVerifyInGoogleMaps(
                                detectedLocation.lat,
                                detectedLocation.lng,
                                "${locality.label(language)}, Shirpur",
                            )
                        } else {
                            onVerifyAreaInGoogleMaps("${locality.nameEn}, Shirpur, Maharashtra 425405")
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("checkout_verify_maps_button"),
                ) {
                    Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.location_verify_on_maps),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.booking_notes_label)) },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(10.dp))
            ShirpurServiceZoneCard(
                highlightedLocalityIds = partner.serviceLocalityIds.ifEmpty { listOf(locality.id) },
                onOpenInGoogleMaps = onVerifyAreaInGoogleMaps,
            )

            Spacer(modifier = Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderHairline),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.payment_summary), style = MaterialTheme.typography.titleMedium)
                        Surface(color = MintSoftSurface, shape = RoundedCornerShape(999.dp)) {
                            Text(
                                text = stringResource(R.string.pay_after_service_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = OnMintContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    PriceRow("Partner rate (${breakdown.billedMinutes} min)", MoneyFormatter.formatPaise(breakdown.labourPaise))
                    PriceRow("Platform fee", MoneyFormatter.formatPaise(breakdown.platformFeePaise))
                    if (breakdown.urgencyFeePaise > 0) {
                        PriceRow("Urgency priority fee", MoneyFormatter.formatPaise(breakdown.urgencyFeePaise))
                    }
                    PriceRow("GST (18%)", MoneyFormatter.formatPaise(breakdown.taxPaise))
                    HorizontalDivider(color = BorderHairline, modifier = Modifier.padding(vertical = 4.dp))
                    PriceRow("Total (Quote v${breakdown.quoteVersion})", MoneyFormatter.formatPaise(breakdown.totalPaise), bold = true)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = MintSoftSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.checkout_disclosure, partner.displayName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary,
                    )
                    if (!pricingRule.liveCheckoutEnabled) {
                        Text(
                            text = stringResource(R.string.checkout_live_disabled),
                            style = MaterialTheme.typography.labelMedium,
                            color = OnMintContainer,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    onConfirmBooking(
                        chosenCategory.id,
                        address.trim(),
                        chosenSlot.startUtcIso,
                        breakdown.billedMinutes,
                        isUrgent,
                        idempotencyKey,
                        notes.trim(),
                    )
                },
                enabled = address.trim().length >= 5,
                colors = ButtonDefaults.buttonColors(containerColor = SevaOrange, contentColor = PureWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("confirm_booking_button"),
            ) {
                Text(
                    text = stringResource(
                        R.string.confirm_booking_button,
                        MoneyFormatter.formatPaise(breakdown.totalPaise),
                    ),
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun PriceRow(label: String, amount: String, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (bold) InkPrimary else InkSecondary,
        )
        Text(
            text = amount,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (bold) SevaOrange else InkPrimary,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
fun CustomerBookingsScreen(
    session: SessionContext,
    bookingsState: UiState<List<Booking>>,
    onRetry: () -> Unit,
    onSignInClick: () -> Unit,
    onOpenBooking: (Booking) -> Unit,
) {
    if (!session.isAuthenticated) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SoftCanvas)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            StateIllustrationCard(
                drawableRes = R.drawable.img_empty_bookings,
                title = stringResource(R.string.sign_in_title),
                body = stringResource(R.string.state_empty_bookings_body),
                actionLabel = stringResource(R.string.sign_in_title),
                onAction = onSignInClick,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.nav_bookings),
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary,
            )
        }
        when (bookingsState) {
            is UiState.Loading -> item { LoadingStateCard() }
            is UiState.Offline -> item { OfflineStateCard(onRetry) }
            is UiState.PermissionDenied -> item { PermissionDeniedCard(bookingsState.reason) }
            is UiState.Error -> item { ErrorRetryCard(bookingsState.message, onRetry) }
            is UiState.Success -> {
                if (bookingsState.data.isEmpty()) {
                    item {
                        StateIllustrationCard(
                            drawableRes = R.drawable.img_empty_bookings,
                            title = stringResource(R.string.state_empty_bookings_title),
                            body = stringResource(R.string.state_empty_bookings_body),
                            testTag = "empty_bookings_state",
                        )
                    }
                } else {
                    items(bookingsState.data, key = { it.id }) { booking ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenBooking(booking) }
                                .testTag("booking_card_${booking.displayToken}"),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, BorderHairline),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = booking.displayToken,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkPrimary,
                                    )
                                    BookingStatusPill(booking.status)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = DateTimeUtil.formatUtcAsIst(booking.scheduledStartUtc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MintPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = booking.serviceAddress,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${MoneyFormatter.formatPaise(booking.quotedPricePaise)} • Quote v${booking.quoteVersion}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = SevaOrange,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BookingDetailScreen(
    booking: Booking,
    events: List<BookingEvent>,
    payments: List<PaymentEvent>,
    quoteRevisions: List<QuoteRevisionRecord>,
    customerJobOtp: Pair<String, String>?,
    onBack: () -> Unit,
    onRequestJobOtp: () -> Unit,
    onRespondRevision: (revisionId: String, approve: Boolean) -> Unit,
    onConfirmCompletion: () -> Unit,
    onCancelBooking: () -> Unit,
    onRaiseDispute: () -> Unit,
    onSubmitReview: (rating: Int, comment: String, acceptedRules: Boolean) -> Unit = { _, _, _ -> },
    onOpenSupport: () -> Unit,
) {
    var showCancelDialog by remember { mutableStateOf(false) }
    val cancelFeePaise = CheckoutCalculator.cancellationFeePaise(booking.status, isCustomer = true)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("booking_detail_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.booking_token_label, booking.displayToken),
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                )
                Text(text = booking.bookingCode, style = MaterialTheme.typography.labelMedium, color = InkMuted)
            }
            BookingStatusPill(booking.status)
        }

        if (booking.status in listOf("accepted", "en_route", "arrived")) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MintSoftSurface),
                border = BorderStroke(1.dp, MintContainer),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.job_otp_customer_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = OnMintContainer,
                    )
                    Text(
                        text = stringResource(R.string.job_otp_customer_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                    if (customerJobOtp != null) {
                        Text(
                            text = customerJobOtp.first,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MintPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("customer_job_otp_value"),
                        )
                        Text(
                            text = "Expires: ${DateTimeUtil.formatUtcAsIst(customerJobOtp.second)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                    }
                    Button(
                        onClick = onRequestJobOtp,
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("generate_job_otp_button"),
                    ) {
                        Text(if (customerJobOtp == null) "Generate 6-digit Job-Start OTP" else "Regenerate OTP (invalidates previous)")
                    }
                }
            }
        }

        if (booking.status == "en_route") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderHairline),
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocationSearching, contentDescription = null, tint = MintPrimary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Partner En Route", style = MaterialTheme.typography.titleMedium)
                        val updated = booking.enRouteUpdatedAtUtc?.let { DateTimeUtil.formatUtcAsIst(it) }
                            ?: "Partner location sharing inactive"
                        Text("Last updated: $updated", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                    }
                }
            }
        }

        val pendingRevision = quoteRevisions.lastOrNull { it.status == "pending_customer_approval" }
        if (pendingRevision != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pending_quote_revision_card"),
                colors = CardDefaults.cardColors(containerColor = StatusWarningBg),
                border = BorderStroke(1.dp, StatusWarning),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Revised Quote v${pendingRevision.quoteVersion} Awaits Approval", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "+${pendingRevision.addedMinutes} min labour (${MoneyFormatter.formatPaise(pendingRevision.addedLabourPaise)}) + Materials (${MoneyFormatter.formatPaise(pendingRevision.materialsPaise)}): ${pendingRevision.materialsDescription}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "New Total: ${MoneyFormatter.formatPaise(pendingRevision.newTotalPaise)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = SevaOrange,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onRespondRevision(pendingRevision.id, true) },
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("Approve Quote")
                        }
                        OutlinedButton(
                            onClick = { onRespondRevision(pendingRevision.id, false) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Text("Decline")
                        }
                    }
                }
            }
        }

        if (booking.status == "completion_requested") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = StatusSuccessBg),
                border = BorderStroke(1.dp, StatusSuccess),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Partner Marked Work Complete", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Confirm final amount ${MoneyFormatter.formatPaise(booking.quotedPricePaise)} or report an issue before closing.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(
                        onClick = onConfirmCompletion,
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("confirm_completion_button"),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Confirm Completion")
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = DateTimeUtil.formatUtcAsIst(booking.scheduledStartUtc),
                    style = MaterialTheme.typography.titleMedium,
                    color = MintPrimary,
                )
                Text(text = booking.serviceAddress, style = MaterialTheme.typography.bodyLarge)
                if (!booking.notes.isNullOrBlank()) {
                    Text(text = booking.notes, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = BorderHairline)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = stringResource(R.string.payment_summary), style = MaterialTheme.typography.titleMedium)
                    Surface(
                        color = MintSoftSurface,
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, MintContainer),
                    ) {
                        Text(
                            text = stringResource(R.string.pay_after_service_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = OnMintContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                if (booking.labourAmountPaise > 0) {
                    PriceRow("Labour (${booking.durationMinutes}m)", MoneyFormatter.formatPaise(booking.labourAmountPaise))
                    PriceRow("Platform fee", MoneyFormatter.formatPaise(booking.platformFeePaise))
                    if (booking.urgencyFeePaise > 0) PriceRow("Urgency fee", MoneyFormatter.formatPaise(booking.urgencyFeePaise))
                    PriceRow("Taxes", MoneyFormatter.formatPaise(booking.taxAmountPaise))
                }
                PriceRow(
                    "Total (${payments.firstOrNull()?.status ?: "pay after service"})",
                    MoneyFormatter.formatPaise(booking.quotedPricePaise),
                    bold = true,
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = stringResource(R.string.booking_timeline), style = MaterialTheme.typography.titleMedium)
                if (events.isEmpty()) {
                    Text(text = booking.status, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                } else {
                    events.forEach { ev ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${ev.toStatus} (${ev.actorRole})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = DateTimeUtil.formatUtcAsIst(ev.createdAt),
                                style = MaterialTheme.typography.labelMedium,
                                color = InkMuted,
                            )
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            if (booking.status in listOf("requested", "accepted", "en_route", "arrived")) {
                OutlinedButton(
                    onClick = { showCancelDialog = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("cancel_booking_button"),
                ) {
                    Text(stringResource(R.string.cancel_booking))
                }
            }
            if (booking.status in listOf("in_progress", "completion_requested", "completed")) {
                OutlinedButton(
                    onClick = onRaiseDispute,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("raise_dispute_button"),
                ) {
                    Text(stringResource(R.string.raise_dispute))
                }
            }
        }

        TextButton(onClick = onOpenSupport, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Icon(Icons.Rounded.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.support_legal_title))
        }
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text(stringResource(R.string.cancel_booking)) },
            text = {
                Text(
                    if (cancelFeePaise > 0) {
                        "Because your partner has already accepted or started travelling, a cancellation fee of ${MoneyFormatter.formatPaise(cancelFeePaise)} applies."
                    } else {
                        "No cancellation fee applies before partner acceptance."
                    },
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelDialog = false
                        onCancelBooking()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                ) {
                    Text("Confirm Cancel")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) { Text(stringResource(R.string.back)) }
            },
        )
    }
}

@Composable
fun CustomerProfileScreen(
    language: AppLanguage,
    session: SessionContext,
    activeWorkspace: Workspace,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSwitchWorkspace: (Workspace) -> Unit,
    onJoinAsPartner: () -> Unit,
    onRequestNotifications: () -> Unit,
    onOpenSupportAndLegal: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOut: () -> Unit,
    authBusy: Boolean = false,
    onContinueWithGoogle: () -> Unit = onSignInClick,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = stringResource(R.string.nav_profile),
            style = MaterialTheme.typography.headlineMedium,
            color = InkPrimary,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = ObsidianDark),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.linearGradient(colors = listOf(ObsidianDark, ObsidianElevated)))
                    .padding(18.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        color = PureWhite.copy(alpha = 0.14f),
                        shape = CircleShape,
                        modifier = Modifier.size(54.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = PureWhite)
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (session.isDemoPreview) {
                                stringResource(R.string.demo_user_badge)
                            } else {
                                session.phone ?: session.email ?: stringResource(R.string.sign_in_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (session.isAuthenticated) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = RatingGold,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = if (session.isAuthenticated) {
                                    "Customer Account • ${stringResource(R.string.city_badge_shirpur)}"
                                } else stringResource(R.string.sign_in_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = PureWhite.copy(alpha = 0.8f),
                            )
                        }
                    }
                    if (!session.isAuthenticated) {
                        Button(
                            onClick = onSignInClick,
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = PureWhite),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.sign_in_title))
                        }
                    }
                }
                if (!session.isAuthenticated) {
                    Spacer(modifier = Modifier.height(14.dp))
                    ContinueWithGoogleButton(
                        enabled = !authBusy,
                        loading = authBusy,
                        onClick = onContinueWithGoogle,
                    )
                }
            }
        }

        WorkspaceSwitcherCard(
            eligibleWorkspaces = session.eligibleWorkspaces,
            activeWorkspace = activeWorkspace,
            onSwitchWorkspace = onSwitchWorkspace,
        )

        LanguageSelectorCard(currentLanguage = language, onSelectLanguage = onSelectLanguage)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MintPrimary)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(text = stringResource(R.string.notif_permission_title), style = MaterialTheme.typography.titleMedium)
                }
                OutlinedButton(
                    onClick = onRequestNotifications,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.notif_permission_cta))
                }
            }
        }

        OutlinedButton(
            onClick = onOpenSupportAndLegal,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("open_support_legal_button"),
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.support_legal_title))
        }

        if (session.isAuthenticated) {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("sign_out_button"),
            ) {
                Text(stringResource(R.string.sign_out), color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun LocationVerificationCard(
    language: AppLanguage,
    selectedLocality: Locality,
    detectedLocation: ApproxLocation?,
    isDetectingLocation: Boolean,
    serviceabilityNotice: ServiceabilityResult?,
    onAutoDetectClick: () -> Unit,
    onSelectAreaClick: () -> Unit,
    onVerifyInGoogleMaps: (Double, Double, String) -> Unit,
    onVerifyAreaInGoogleMaps: (String) -> Unit,
    showSelectAreaButton: Boolean = true,
) {
    val isOutOfCoverage = serviceabilityNotice != null && !serviceabilityNotice.isServiceable
    val isVerified = serviceabilityNotice?.isServiceable == true && detectedLocation != null
    val cardBg = when {
        isOutOfCoverage -> StatusWarningBg
        isVerified -> MintSoftSurface
        else -> PureWhite
    }
    val cardBorder = when {
        isOutOfCoverage -> StatusWarning
        isVerified -> MintPrimary
        else -> BorderHairline
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (isOutOfCoverage) "out_of_shirpur_banner" else "location_verification_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, cardBorder),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (isDetectingLocation) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MintPrimary,
                    )
                    Text(
                        text = stringResource(R.string.location_detecting),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                    )
                }
            } else if (isOutOfCoverage) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.LocationSearching, contentDescription = null, tint = StatusWarning)
                    Text(
                        text = stringResource(R.string.outside_shirpur_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = StatusWarning,
                    )
                }
                Text(
                    text = serviceabilityNotice?.message ?: stringResource(R.string.outside_shirpur_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkPrimary,
                )
                if (detectedLocation != null) {
                    val accSuffix = detectedLocation.accuracyMeters?.let { " • ±${it.toInt()}m" }.orEmpty()
                    val modeTag = if (detectedLocation.isPrecise) "Precise GPS" else "Approximate Mode"
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.4f° N, %.4f° E%s • %s (%s)",
                            detectedLocation.lat,
                            detectedLocation.lng,
                            accSuffix,
                            modeTag,
                            detectedLocation.source,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                    )
                    if (detectedLocation.isEmulatorDefaultGps) {
                        Text(
                            text = stringResource(R.string.location_emulator_gps_note),
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary,
                        )
                    } else if (!detectedLocation.isPrecise) {
                        Text(
                            text = "Approximate location is enabled (±2–10 km offset). Tap Re-detect to allow Precise GPS.",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusWarning,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (detectedLocation != null) {
                        OutlinedButton(
                            onClick = {
                                onVerifyInGoogleMaps(
                                    detectedLocation.lat,
                                    detectedLocation.lng,
                                    detectedLocation.geocodedAddress ?: "Detected Location",
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("verify_on_google_maps_button"),
                        ) {
                            Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.location_verify_on_maps),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Button(
                        onClick = onAutoDetectClick,
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("refresh_location_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.location_redetect),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (showSelectAreaButton) {
                    OutlinedButton(
                        onClick = onSelectAreaClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("select_shirpur_area_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.location_select_area_cta),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else if (isVerified && detectedLocation != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = StatusSuccess)
                        Text(
                            text = stringResource(R.string.location_verified_badge),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = OnMintContainer,
                        )
                    }
                    Surface(
                        color = StatusSuccessBg,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = "425405",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = StatusSuccess,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }

                val dist = serviceabilityNotice?.distanceKm ?: 0.2
                Text(
                    text = stringResource(
                        R.string.location_distance_away,
                        selectedLocality.label(language),
                        dist,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = InkPrimary,
                )

                val detailAddress = detectedLocation.geocodedAddress?.takeIf { it.isNotBlank() }
                if (detailAddress != null) {
                    Text(
                        text = detailAddress,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                val accuracyText = detectedLocation.accuracyMeters?.let { " • ±${it.toInt()}m" }.orEmpty()
                Text(
                    text = String.format(
                        Locale.US,
                        "%.4f° N, %.4f° E%s (%s)",
                        detectedLocation.lat,
                        detectedLocation.lng,
                        accuracyText,
                        detectedLocation.source,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                )
                if (!detectedLocation.isPrecise) {
                    Text(
                        text = "Approximate mode active. Tap Re-detect to grant Precise GPS.",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusWarning,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            onVerifyInGoogleMaps(
                                detectedLocation.lat,
                                detectedLocation.lng,
                                "${selectedLocality.nameEn}, Shirpur",
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("verify_on_google_maps_button"),
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.location_verify_on_maps),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = onAutoDetectClick,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("refresh_location_button"),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.location_redetect))
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = MintSoftSurface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = MintPrimary)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.location_auto_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = InkPrimary,
                        )
                        Text(
                            text = stringResource(R.string.location_auto_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onAutoDetectClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("auto_detect_location_button"),
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.location_detect_cta),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onVerifyAreaInGoogleMaps("${selectedLocality.nameEn}, Shirpur, Maharashtra 425405")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("verify_on_google_maps_button"),
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.location_verify_on_maps),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
