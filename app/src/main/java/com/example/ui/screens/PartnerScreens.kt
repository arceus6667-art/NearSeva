package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.core.BookingStateMachine
import com.example.core.DateTimeUtil
import com.example.core.MoneyFormatter
import com.example.core.PartnerCommissionCalculator
import com.example.core.PartnerServiceCategoryValidator
import com.example.core.PartnerVerificationState
import com.example.data.model.ApprovedReferenceCatalog
import com.example.data.model.Booking
import com.example.data.model.UiState
import com.example.data.repository.OneOffOverrideInput
import com.example.data.repository.PartnerWorkspaceSnapshot
import com.example.data.repository.ServiceRateInput
import com.example.data.repository.WeeklyAvailabilityInput
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.OfflineStateCard
import com.example.ui.components.PermissionDeniedCard
import com.example.ui.components.ShirpurServiceZoneCard
import com.example.ui.components.StateIllustrationCard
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
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

private enum class PartnerJobTab { ALL, INCOMING, UPCOMING, HISTORY }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PartnerJobsScreen(
    partnerState: UiState<PartnerWorkspaceSnapshot>,
    onRetry: () -> Unit,
    onTransitionJob: (bookingId: String, toStatus: String) -> Unit,
    onVerifyJobOtp: (bookingId: String, otpCode: String) -> Unit,
    onShareEnRouteLocation: (bookingId: String) -> Unit,
    onProposeQuoteRevision: (bookingId: String, addedMins: Int, materialsPaise: Int, description: String) -> Unit,
    onOpenOnboarding: () -> Unit = {},
) {
    var otpTargetBooking by remember { mutableStateOf<Booking?>(null) }
    var revisionTargetBooking by remember { mutableStateOf<Booking?>(null) }
    var selectedTab by remember { mutableStateOf(PartnerJobTab.ALL) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.partner_jobs_title),
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary,
            )
        }
        when (partnerState) {
            is UiState.Loading -> item { LoadingStateCard() }
            is UiState.Offline -> item { OfflineStateCard(onRetry) }
            is UiState.PermissionDenied -> item { PermissionDeniedCard(partnerState.reason) }
            is UiState.Error -> item { ErrorRetryCard(partnerState.message, onRetry) }
            is UiState.Success -> {
                val verifState = PartnerVerificationState.fromKey(partnerState.data.verification?.status)
                val isSuspended = partnerState.data.partnerProfile?.isSuspended == true
                val isVerified = verifState == PartnerVerificationState.VERIFIED && !isSuspended

                if (!isVerified) {
                    val isChangesRequired = verifState == PartnerVerificationState.ACTION_REQUIRED ||
                        verifState == PartnerVerificationState.REJECTED || isSuspended
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("partner_jobs_verification_gate"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(
                                1.dp,
                                if (isChangesRequired) StatusDanger.copy(alpha = 0.4f) else StatusWarning.copy(alpha = 0.4f),
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = null,
                                            tint = if (isChangesRequired) StatusDanger else StatusWarning,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Text(
                                            text = stringResource(R.string.partner_jobs_locked_title),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = InkPrimary,
                                        )
                                    }
                                }
                                Surface(
                                    color = if (isChangesRequired) StatusDangerBg else StatusWarningBg,
                                    shape = RoundedCornerShape(999.dp),
                                ) {
                                    Text(
                                        text = localizedVerifLabel(verifState),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isChangesRequired) StatusDanger else StatusWarning,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.partner_jobs_locked_body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary,
                                )
                                val hint = partnerState.data.verification?.nextActionHint
                                    ?: PartnerVerificationState.nextActionDescription(verifState)
                                Text(
                                    text = hint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkPrimary,
                                )
                                if (!partnerState.data.verification?.rejectionReason.isNullOrBlank()) {
                                    Text(
                                        text = "Requested changes: ${partnerState.data.verification.rejectionReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusDanger,
                                    )
                                }
                                Button(
                                    onClick = onOpenOnboarding,
                                    colors = ButtonDefaults.buttonColors(containerColor = SevaOrange),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("partner_resume_onboarding_button"),
                                ) {
                                    Text(stringResource(R.string.partner_resume_onboarding_cta))
                                }
                            }
                        }
                    }
                } else {
                    val allJobs = partnerState.data.jobs
                    val incoming = allJobs.filter { it.status == "requested" }
                    val upcoming = allJobs.filter { it.status in setOf("accepted", "en_route", "arrived", "in_progress", "completion_requested") }
                    val history = allJobs.filter { it.status in setOf("completed", "declined", "expired", "cancelled", "disputed") }

                    item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedTab == PartnerJobTab.ALL,
                            onClick = { selectedTab = PartnerJobTab.ALL },
                            label = { Text("All (${allJobs.size})") },
                        )
                        FilterChip(
                            selected = selectedTab == PartnerJobTab.INCOMING,
                            onClick = { selectedTab = PartnerJobTab.INCOMING },
                            label = { Text("${stringResource(R.string.partner_jobs_incoming)} (${incoming.size})") },
                        )
                        FilterChip(
                            selected = selectedTab == PartnerJobTab.UPCOMING,
                            onClick = { selectedTab = PartnerJobTab.UPCOMING },
                            label = { Text("${stringResource(R.string.partner_jobs_upcoming)} (${upcoming.size})") },
                        )
                        FilterChip(
                            selected = selectedTab == PartnerJobTab.HISTORY,
                            onClick = { selectedTab = PartnerJobTab.HISTORY },
                            label = { Text("${stringResource(R.string.partner_jobs_history)} (${history.size})") },
                        )
                    }
                }

                val filtered = when (selectedTab) {
                    PartnerJobTab.ALL -> allJobs
                    PartnerJobTab.INCOMING -> incoming
                    PartnerJobTab.UPCOMING -> upcoming
                    PartnerJobTab.HISTORY -> history
                }

                if (filtered.isEmpty()) {
                    item {
                        StateIllustrationCard(
                            drawableRes = R.drawable.img_partner_onboarding,
                            title = stringResource(R.string.state_empty_jobs_title),
                            body = stringResource(R.string.state_empty_jobs_body),
                            testTag = "empty_partner_jobs_state",
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { job ->
                        val grossLabour = if (job.labourAmountPaise > 0) job.labourAmountPaise else job.quotedPricePaise
                        val perOrder = PartnerCommissionCalculator.calculatePerOrder(grossLabour)
                        val gross = perOrder.orderAmountPaise
                        val fee = perOrder.totalDeductionPaise
                        val net = perOrder.partnerNetPaise
                        val addressVisible = BookingStateMachine.isAddressReleasedToPartner(job.status)

                        Card(
                            modifier = Modifier.fillMaxWidth().testTag("partner_job_card_${job.displayToken}"),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, BorderHairline),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(text = job.displayToken, style = MaterialTheme.typography.titleMedium)
                                    BookingStatusPill(job.status)
                                }
                                Text(
                                    text = DateTimeUtil.formatUtcAsIst(job.scheduledStartUtc),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MintPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (job.status == "requested" && !job.acceptanceDeadlineUtc.isNullOrBlank()) {
                                    Surface(color = StatusDangerBg, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            text = stringResource(
                                                R.string.partner_deadline_label,
                                                DateTimeUtil.formatUtcAsIst(job.acceptanceDeadlineUtc),
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = StatusDanger,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = if (addressVisible) job.serviceAddress else "Shirpur locality only — full street address releases after acceptance.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (addressVisible) InkPrimary else InkMuted,
                                )
                                Surface(
                                    color = MintSoftSurface,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.partner_fee_preview,
                                            MoneyFormatter.formatPaise(gross),
                                            MoneyFormatter.formatPaise(fee),
                                            MoneyFormatter.formatPaise(net),
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = OnMintContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                when (job.status) {
                                    "requested" -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = { onTransitionJob(job.id, "accepted") },
                                                colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("partner_accept_job_button"),
                                            ) {
                                                Text(stringResource(R.string.partner_accept_job))
                                            }
                                            OutlinedButton(
                                                onClick = { onTransitionJob(job.id, "declined") },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                            ) {
                                                Text(stringResource(R.string.partner_decline_job))
                                            }
                                        }
                                    }
                                    "accepted" -> {
                                        Button(
                                            onClick = { onTransitionJob(job.id, "en_route") },
                                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        ) {
                                            Text(stringResource(R.string.partner_en_route_job))
                                        }
                                    }
                                    "en_route" -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { onShareEnRouteLocation(job.id) },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                            ) {
                                                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Share Location", maxLines = 1)
                                            }
                                            Button(
                                                onClick = { onTransitionJob(job.id, "arrived") },
                                                colors = ButtonDefaults.buttonColors(containerColor = SevaOrange),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                            ) {
                                                Text(stringResource(R.string.partner_arrived_job))
                                            }
                                        }
                                    }
                                    "arrived" -> {
                                        Button(
                                            onClick = { otpTargetBooking = job },
                                            colors = ButtonDefaults.buttonColors(containerColor = SevaOrange),
                                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("partner_enter_otp_button"),
                                        ) {
                                            Text(stringResource(R.string.partner_start_job))
                                        }
                                    }
                                    "in_progress" -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { revisionTargetBooking = job },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                            ) {
                                                Text("Revise Quote")
                                            }
                                            Button(
                                                onClick = { onTransitionJob(job.id, "completion_requested") },
                                                colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                            ) {
                                                Text(stringResource(R.string.partner_complete_job))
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
        }
    }

    otpTargetBooking?.let { job ->
        var otpCode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { otpTargetBooking = null },
            title = { Text(stringResource(R.string.job_otp_partner_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.job_otp_partner_hint), style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { otpCode = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text(stringResource(R.string.otp_label)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("partner_job_otp_input"),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = otpCode.length == 6,
                    onClick = {
                        val id = job.id
                        otpTargetBooking = null
                        onVerifyJobOtp(id, otpCode)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SevaOrange),
                ) {
                    Text(stringResource(R.string.verify_otp_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { otpTargetBooking = null }) { Text(stringResource(R.string.back)) }
            },
        )
    }

    revisionTargetBooking?.let { job ->
        var minsInput by remember { mutableStateOf("30") }
        var matRupees by remember { mutableStateOf("0") }
        var matDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { revisionTargetBooking = null },
            title = { Text("Propose Itemized Revision") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Changes require explicit customer approval before updating the quote.", style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(
                        value = minsInput,
                        onValueChange = { minsInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Extra minutes") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = matRupees,
                        onValueChange = { matRupees = it.filter { c -> c.isDigit() } },
                        label = { Text("Materials amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = matDesc,
                        onValueChange = { matDesc = it },
                        label = { Text("Materials / scope note") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val id = job.id
                        val mins = minsInput.toIntOrNull() ?: 0
                        val mats = (matRupees.toIntOrNull() ?: 0) * 100
                        revisionTargetBooking = null
                        onProposeQuoteRevision(id, mins, mats, matDesc.trim())
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                ) {
                    Text("Send to Customer")
                }
            },
            dismissButton = {
                TextButton(onClick = { revisionTargetBooking = null }) { Text(stringResource(R.string.back)) }
            },
        )
    }
}

@Composable
fun PartnerAvailabilityScreen(
    language: AppLanguage,
    partnerState: UiState<PartnerWorkspaceSnapshot>,
    onRetry: () -> Unit,
    onOpenServiceZoneInMaps: ((String) -> Unit)? = null,
    onSaveScheduleAndRates: (
        displayName: String,
        bio: String,
        primaryLocalityId: String,
        serviceLocalityIds: List<String>,
        rates: List<ServiceRateInput>,
        weekly: List<WeeklyAvailabilityInput>,
        oneOff: List<OneOffOverrideInput>,
    ) -> Unit,
) {
    val snapshot = (partnerState as? UiState.Success)?.data
    val profile = snapshot?.partnerProfile
    var availableNow by remember(profile?.isAvailableNow) { mutableStateOf(profile?.isAvailableNow ?: true) }
    var overrideDate by remember { mutableStateOf("2026-12-10") }
    var overrideStart by remember { mutableStateOf("10:00") }
    var overrideEnd by remember { mutableStateOf("17:00") }
    var overrideNote by remember { mutableStateOf("") }
    var overrideAvailable by remember { mutableStateOf(true) }

    val maxServices = PartnerServiceCategoryValidator.MAX_PARTNER_SERVICE_CATEGORIES
    val dayRates = remember(snapshot?.serviceRates) {
        mutableStateMapOf<String, String>().apply {
            val saved = snapshot?.serviceRates.orEmpty()
            if (saved.isNotEmpty()) {
                saved.filter { it.isActive }
                    .distinctBy { it.categoryId }
                    .take(maxServices)
                    .forEach { put(it.categoryId, (it.pricePaise / 100).toString()) }
            } else {
                val first = ApprovedReferenceCatalog.publishedCategories.first()
                put(first.id, (first.basePricePaise / 100).toString())
            }
        }
    }
    val weeklyEnabled = remember(snapshot?.availability) {
        mutableStateListOf<Boolean>().apply {
            val saved = snapshot?.availability.orEmpty()
            for (day in 1..7) {
                add(saved.firstOrNull { it.dayOfWeek == day }?.isAvailable ?: (day <= 6))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.partner_availability_title),
            style = MaterialTheme.typography.headlineMedium,
            color = InkPrimary,
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MintSoftSurface),
            border = BorderStroke(1.dp, MintContainer),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.partner_online_toggle),
                    style = MaterialTheme.typography.titleMedium,
                    color = OnMintContainer,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = availableNow, onCheckedChange = { availableNow = it })
            }
        }

        // Visual Shirpur Service Area Coverage Map
        ShirpurServiceZoneCard(
            highlightedLocalityIds = profile?.serviceLocalityIds.orEmpty(),
            title = stringResource(R.string.partner_service_area_map_title),
            onOpenInGoogleMaps = onOpenServiceZoneInMaps,
        )

        // Per-service hourly rates owned by Partner (strict max 3 categories)
        val limitReached = dayRates.size >= maxServices
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.partner_service_rates_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        color = if (limitReached) StatusWarningBg else MintSoftSurface,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("availability_service_count_badge"),
                    ) {
                        Text(
                            text = stringResource(R.string.partner_services_limit_counter, dayRates.size),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (limitReached) StatusWarning else OnMintContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (limitReached) R.string.partner_services_limit_reached
                        else R.string.partner_services_limit_hint,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (limitReached) StatusWarning else InkSecondary,
                )
                Text(stringResource(R.string.partner_rate_future_note), style = MaterialTheme.typography.labelMedium, color = InkMuted)
                ApprovedReferenceCatalog.publishedCategories.forEach { cat ->
                    val isSelected = dayRates.containsKey(cat.id)
                    val canToggle = isSelected || dayRates.size < maxServices
                    val rateStr = dayRates[cat.id] ?: (cat.basePricePaise / 100).toString()
                    val ratePaise = (rateStr.toIntOrNull() ?: (cat.basePricePaise / 100)) * 100
                    val perOrder = PartnerCommissionCalculator.calculatePerOrder(ratePaise)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Checkbox(
                                checked = isSelected,
                                enabled = canToggle,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (dayRates.size < maxServices) {
                                            dayRates[cat.id] = (cat.basePricePaise / 100).toString()
                                        }
                                    } else if (dayRates.size > 1) {
                                        dayRates.remove(cat.id)
                                    }
                                },
                                modifier = Modifier.testTag("availability_service_checkbox_${cat.slug}"),
                            )
                            Text(
                                text = cat.label(language),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (canToggle) InkPrimary else InkMuted,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                OutlinedTextField(
                                    value = rateStr,
                                    onValueChange = { dayRates[cat.id] = it.filter { c -> c.isDigit() }.take(5) },
                                    label = { Text("₹/hr") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.width(104.dp),
                                )
                            }
                        }
                        if (isSelected) {
                            Text(
                                text = stringResource(
                                    R.string.partner_fee_preview,
                                    MoneyFormatter.formatPaise(perOrder.orderAmountPaise),
                                    MoneyFormatter.formatPaise(perOrder.totalDeductionPaise),
                                    MoneyFormatter.formatPaise(perOrder.partnerNetPaise),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary,
                            )
                        }
                    }
                }
            }
        }

        when (partnerState) {
            is UiState.Loading -> LoadingStateCard()
            is UiState.Offline -> OfflineStateCard(onRetry)
            is UiState.PermissionDenied -> PermissionDeniedCard(partnerState.reason)
            is UiState.Error -> ErrorRetryCard(partnerState.message, onRetry)
            is UiState.Success -> {
                val slots = partnerState.data.availability
                val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                days.forEachIndexed { idx, dayName ->
                    val slot = slots.firstOrNull { it.dayOfWeek == idx + 1 }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MintPrimary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(text = dayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (slot != null) "${slot.startTimeIst} – ${slot.endTimeIst} IST" else "09:00 – 19:30 IST",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary,
                                    )
                                }
                            }
                            Switch(
                                checked = weeklyEnabled[idx],
                                onCheckedChange = { weeklyEnabled[idx] = it },
                            )
                        }
                    }
                }

                // One-Off Date Overrides
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, BorderHairline),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = SevaOrange)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.partner_one_off_title), style = MaterialTheme.typography.titleMedium)
                        }
                        partnerState.data.oneOffAvailability.forEach { ov ->
                            Text(
                                text = "• ${ov.dateIst}: ${if (ov.isAvailable) "${ov.startTimeIst}–${ov.endTimeIst} IST" else "Day Off"} ${ov.note.orEmpty()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                        }
                        OutlinedTextField(
                            value = overrideDate,
                            onValueChange = { overrideDate = it },
                            label = { Text("Date IST (YYYY-MM-DD)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = overrideStart,
                                onValueChange = { overrideStart = it },
                                label = { Text("Start IST") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = overrideEnd,
                                onValueChange = { overrideEnd = it },
                                label = { Text("End IST") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Available on override date", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = overrideAvailable, onCheckedChange = { overrideAvailable = it })
                        }
                        OutlinedTextField(
                            value = overrideNote,
                            onValueChange = { overrideNote = it },
                            label = { Text("Override note (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Button(
                    onClick = {
                        val rates = dayRates.entries.map { (catId, value) ->
                            ServiceRateInput(
                                categoryId = catId,
                                hourlyRatePaise = ((value.toIntOrNull() ?: 249).coerceAtLeast(100)) * 100,
                            )
                        }
                        val weekly = weeklyEnabled.mapIndexed { idx, enabled ->
                            WeeklyAvailabilityInput(
                                dayOfWeek = idx + 1,
                                startTimeIst = "09:00",
                                endTimeIst = "19:30",
                                isAvailable = enabled,
                            )
                        }
                        val overrides = if (overrideDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) {
                            listOf(OneOffOverrideInput(overrideDate, overrideStart, overrideEnd, overrideAvailable, overrideNote.ifBlank { null }))
                        } else emptyList()
                        val localityId = profile?.primaryLocalityId?.takeIf { it.isNotBlank() }
                            ?: ApprovedReferenceCatalog.shirpurLocalities.first().id
                        onSaveScheduleAndRates(
                            profile?.displayName?.ifBlank { "Shirpur Partner" } ?: "Shirpur Partner",
                            profile?.bio.orEmpty(),
                            localityId,
                            profile?.serviceLocalityIds?.ifEmpty { listOf(localityId) } ?: listOf(localityId),
                            rates,
                            weekly,
                            overrides,
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("save_schedule_rates_button"),
                ) {
                    Text(stringResource(R.string.submit_verification_button))
                }
            }
        }
    }
}

@Composable
fun PartnerEarningsScreen(
    partnerState: UiState<PartnerWorkspaceSnapshot>,
    onRetry: () -> Unit,
    onInitiateBankOnboarding: (isAccountChange: Boolean, maskedHint: String) -> Unit,
) {
    var bankDialogOpen by remember { mutableStateOf(false) }
    var maskedHintInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas)
            .testTag("partner_earnings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.partner_earnings_title),
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary,
            )
        }
        when (partnerState) {
            is UiState.Loading -> item { LoadingStateCard() }
            is UiState.Offline -> item { OfflineStateCard(onRetry) }
            is UiState.PermissionDenied -> item { PermissionDeniedCard(partnerState.reason) }
            is UiState.Error -> item { ErrorRetryCard(partnerState.message, onRetry) }
            is UiState.Success -> {
                val payoutAccount = partnerState.data.payoutAccount
                val profile = partnerState.data.partnerProfile
                val bankState = PartnerVerificationState.fromKey(payoutAccount?.status ?: "pending")
                val captured = partnerState.data.payments.filter { it.status == "captured" || it.status == "paid" }
                val summary = PartnerCommissionCalculator.calculatePartnerSummary(
                    partnerId = profile?.userId ?: "partner",
                    displayName = profile?.legalFullName?.ifBlank { profile.displayName } ?: "Partner",
                    orderAmountsPaise = captured.map { it.amountPaise },
                )
                val completedCount = partnerState.data.jobs.count { it.status == "completed" }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = MintPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Payout Account: ${payoutAccount?.maskedAccountLabel ?: "Not linked"}",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                            if (!payoutAccount?.ifscCode.isNullOrBlank() || !payoutAccount?.bankName.isNullOrBlank()) {
                                Text(
                                    text = "${payoutAccount?.bankName.orEmpty()} • IFSC: ${payoutAccount?.ifscCode.orEmpty()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = InkSecondary,
                                )
                            }
                            Text(
                                text = "${localizedVerifLabel(bankState)} • ${payoutAccount?.nextActionHint?.takeIf { it.isNotBlank() } ?: PartnerVerificationState.nextActionDescription(bankState, isBank = true)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (payoutAccount?.payoutsPaused == true) StatusDanger else StatusSuccess,
                            )
                            OutlinedButton(
                                onClick = { bankDialogOpen = true },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            ) {
                                Text(
                                    if (bankState == PartnerVerificationState.VERIFIED) stringResource(R.string.partner_bank_change_cta)
                                    else stringResource(R.string.partner_bank_verify_cta),
                                )
                            }
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(stringResource(R.string.partner_total_earned), color = InkSecondary)
                                    Text(
                                        text = MoneyFormatter.formatPaise(summary.partnerNetEarningsPaise),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MintPrimary,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(stringResource(R.string.partner_completed_jobs), color = InkSecondary)
                                    Text(
                                        text = "$completedCount",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = SevaOrange,
                                    )
                                }
                            }
                            Surface(
                                color = MintSoftSurface,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Commission Breakdown (Gross ${MoneyFormatter.formatPaise(summary.totalGrossEarningsPaise)})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = OnMintContainer,
                                    )
                                    Text(
                                        text = "• 5% Admin Commission (orders): -${MoneyFormatter.formatPaise(summary.fivePercentAdminPaise)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkPrimary,
                                    )
                                    Text(
                                        text = "• App Base Fee (₹20 × ${summary.totalOrders} orders): -${MoneyFormatter.formatPaise(summary.ownerFixedTotalPaise)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkPrimary,
                                    )
                                    Text(
                                        text = if (summary.thresholdBonusTriggered) {
                                            "• After ₹15,000 Owner Commission: -₹1,000 (Active)"
                                        } else {
                                            "• After ₹15,000 Owner Commission: ₹0 (${MoneyFormatter.formatPaise(summary.remainingToThresholdPaise)} away)"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (summary.thresholdBonusTriggered) StatusDanger else InkSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                if (partnerState.data.payoutEvents.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.partner_payout_history_title),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                    items(partnerState.data.payoutEvents, key = { it.id }) { ev ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, BorderHairline),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(ev.eventType.replace('_', ' ').uppercase(), style = MaterialTheme.typography.labelLarge)
                                    if (ev.amountPaise > 0) {
                                        Text(MoneyFormatter.formatPaise(ev.amountPaise), style = MaterialTheme.typography.titleSmall, color = MintPrimary)
                                    }
                                }
                                if (!ev.maskedDestination.isNullOrBlank()) {
                                    Text(ev.maskedDestination, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                if (!ev.detail.isNullOrBlank()) {
                                    Text(ev.detail, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                                }
                            }
                        }
                    }
                }

                if (partnerState.data.payments.isEmpty()) {
                    item {
                        StateIllustrationCard(
                            drawableRes = R.drawable.img_empty_bookings,
                            title = stringResource(R.string.state_empty_bookings_title),
                            body = stringResource(R.string.state_empty_jobs_body),
                        )
                    }
                } else {
                    items(partnerState.data.payments, key = { it.id }) { pay ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, BorderHairline),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(text = pay.method.uppercase(), style = MaterialTheme.typography.labelLarge)
                                    Text(text = pay.status, style = MaterialTheme.typography.bodyMedium, color = InkMuted)
                                }
                                Text(
                                    text = MoneyFormatter.formatPaise(pay.amountPaise),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = InkPrimary,
                                )
                            }
                        }
                    }
                }

                if (bankDialogOpen) {
                    val isChange = bankState == PartnerVerificationState.VERIFIED
                    item {
                        AlertDialog(
                            onDismissRequest = { bankDialogOpen = false },
                            title = { Text(if (isChange) stringResource(R.string.partner_bank_change_cta) else stringResource(R.string.partner_bank_verify_cta)) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Hosted verification stores only a masked account label and provider reference.", style = MaterialTheme.typography.bodyMedium)
                                    OutlinedTextField(
                                        value = maskedHintInput,
                                        onValueChange = { maskedHintInput = it.take(16) },
                                        label = { Text("Display label (e.g. SBI ••••4821)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        val hint = maskedHintInput.ifBlank { "Bank •••• pending" }
                                        bankDialogOpen = false
                                        onInitiateBankOnboarding(isChange, hint)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                                ) {
                                    Text("Start Hosted Check")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { bankDialogOpen = false }) { Text(stringResource(R.string.back)) }
                            },
                        )
                    }
                }
            }
        }
    }
}
