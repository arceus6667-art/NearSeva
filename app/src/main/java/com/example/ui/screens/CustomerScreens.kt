package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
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
import com.example.ui.theme.OnMintContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SevaOrange
import com.example.ui.theme.SoftCanvas
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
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
) {
    var showLocalitySheet by remember { mutableStateOf(false) }
    var manualLocalityInput by remember { mutableStateOf("") }
    var inspectedPartner by remember { mutableStateOf<PublicPartner?>(null) }

    val snapshot = (catalogState as? UiState.Success)?.data
    val localities = snapshot?.localities ?: ApprovedReferenceCatalog.shirpurLocalities
    val selectedLocality = localities.firstOrNull { it.id == selectedLocalityId } ?: localities.first()
    val categories = snapshot?.categories ?: ApprovedReferenceCatalog.publishedCategories

    val filteredCategories = remember(categories, searchQuery, language) {
        if (searchQuery.isBlank()) categories
        else categories.filter { it.label(language).contains(searchQuery.trim(), ignoreCase = true) }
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
                    OutlinedButton(
                        onClick = onSignInClick,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("home_sign_in_chip"),
                    ) {
                        Text(stringResource(R.string.sign_in_title))
                    }
                } else {
                    Surface(
                        color = PureWhite,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleMedium,
                            color = MintPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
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

        if (serviceabilityNotice != null && !serviceabilityNotice.isServiceable) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("out_of_shirpur_banner"),
                    colors = CardDefaults.cardColors(containerColor = StatusWarningBg),
                    border = BorderStroke(1.dp, StatusWarning),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = stringResource(R.string.outside_shirpur_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = StatusWarning,
                        )
                        Text(
                            text = serviceabilityNotice.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary,
                        )
                    }
                }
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
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderHairline),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.city_badge_shirpur),
                            style = MaterialTheme.typography.labelLarge,
                            color = MintPrimary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.sign_in_subtitle),
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.expansion_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Image(
                        painter = painterResource(id = R.drawable.img_nearseva_hero),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.categories_title),
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary,
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filteredCategories, key = { it.id }) { cat ->
                    val isSelected = selectedCategoryId == cat.id
                    Surface(
                        color = if (isSelected) MintContainer else PureWhite,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, if (isSelected) MintPrimary else BorderHairline),
                        modifier = Modifier
                            .width(126.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectCategory(cat.id) }
                            .minimumInteractiveComponentSize()
                            .testTag("category_tile_${cat.slug}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Surface(
                                color = if (isSelected) PureWhite else MintSoftSurface,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = categoryIcon(cat.iconKey),
                                        contentDescription = cat.label(language),
                                        tint = MintPrimary,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = cat.label(language),
                                style = MaterialTheme.typography.labelLarge,
                                color = InkPrimary,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (cat.isNonMedicalDisclaimer || cat.slug == "beauty-wellness") {
                                Text(
                                    text = stringResource(R.string.non_medical_badge),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MintPrimary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = MoneyFormatter.formatPaise(cat.basePricePaise),
                                style = MaterialTheme.typography.labelMedium,
                                color = SevaOrange,
                            )
                        }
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
                    text = stringResource(R.string.nearby_partners_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                )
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
                            actionLabel = stringResource(R.string.join_as_partner),
                            onAction = onJoinAsPartner,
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
                Spacer(modifier = Modifier.height(6.dp))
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
    var address by remember { mutableStateOf("") }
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
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.booking_notes_label)) },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(12.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderHairline),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.payment_summary), style = MaterialTheme.typography.titleMedium)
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
    onSubmitReview: (rating: Int, comment: String, acceptedRules: Boolean) -> Unit,
    onOpenSupport: () -> Unit,
) {
    var showCancelDialog by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }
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
                Text(text = stringResource(R.string.payment_summary), style = MaterialTheme.typography.titleMedium)
                if (booking.labourAmountPaise > 0) {
                    PriceRow("Labour (${booking.durationMinutes}m)", MoneyFormatter.formatPaise(booking.labourAmountPaise))
                    PriceRow("Platform fee", MoneyFormatter.formatPaise(booking.platformFeePaise))
                    if (booking.urgencyFeePaise > 0) PriceRow("Urgency fee", MoneyFormatter.formatPaise(booking.urgencyFeePaise))
                    PriceRow("Taxes", MoneyFormatter.formatPaise(booking.taxAmountPaise))
                }
                PriceRow(
                    "Total (${payments.firstOrNull()?.status ?: "pending"})",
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

        if (booking.status == "completed") {
            Button(
                onClick = { showReviewDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = SevaOrange),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("leave_review_button"),
            ) {
                Icon(Icons.Rounded.Star, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.leave_review))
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

    if (showReviewDialog) {
        var rating by remember { mutableIntStateOf(5) }
        var comment by remember { mutableStateOf("") }
        var acceptedRules by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showReviewDialog = false },
            title = { Text(stringResource(R.string.leave_review)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..5).forEach { stars ->
                            FilterChip(
                                selected = rating == stars,
                                onClick = { rating = stars },
                                label = { Text("$stars★") },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = comment,
                        onValueChange = { comment = it },
                        label = { Text("Share honest service feedback") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = acceptedRules, onCheckedChange = { acceptedRules = it })
                        Text(
                            "I confirm this is genuine feedback following NearSeva content rules.",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = acceptedRules,
                    onClick = {
                        showReviewDialog = false
                        onSubmitReview(rating, comment.trim(), acceptedRules)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                ) {
                    Text("Publish Review")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReviewDialog = false }) { Text(stringResource(R.string.back)) }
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
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    color = MintContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = OnMintContainer)
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.phone ?: session.email ?: stringResource(R.string.sign_in_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                    )
                    Text(
                        text = if (session.isAuthenticated) stringResource(R.string.city_badge_shirpur)
                        else stringResource(R.string.sign_in_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                }
                if (!session.isAuthenticated) {
                    Button(
                        onClick = onSignInClick,
                        colors = ButtonDefaults.buttonColors(containerColor = SevaOrange),
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.sign_in_title))
                    }
                }
            }
        }

        WorkspaceSwitcherCard(
            eligibleWorkspaces = session.eligibleWorkspaces,
            activeWorkspace = activeWorkspace,
            onSwitchWorkspace = onSwitchWorkspace,
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MintSoftSurface),
            border = BorderStroke(1.dp, MintContainer),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Handyman, contentDescription = null, tint = OnMintContainer)
                    Column(modifier = Modifier.padding(start = 10.dp)) {
                        Text(
                            text = stringResource(R.string.join_as_partner),
                            style = MaterialTheme.typography.titleMedium,
                            color = OnMintContainer,
                        )
                        Text(
                            text = stringResource(R.string.join_as_partner_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                        )
                    }
                }
                Button(
                    onClick = onJoinAsPartner,
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("join_as_partner_profile_button"),
                ) {
                    Text(stringResource(R.string.join_as_partner))
                }
            }
        }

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
