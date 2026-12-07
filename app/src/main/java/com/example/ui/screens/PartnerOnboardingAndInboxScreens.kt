package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.core.DateTimeUtil
import com.example.core.MoneyFormatter
import com.example.core.PartnerPublishGate
import com.example.core.PartnerServiceCategoryValidator
import com.example.core.PartnerVerificationState
import com.example.core.SessionContext
import com.example.core.Workspace
import com.example.data.model.ApprovedReferenceCatalog
import com.example.data.model.UiState
import com.example.data.repository.PartnerWorkspaceSnapshot
import com.example.data.repository.ServiceRateInput
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.LanguageSelectorCard
import com.example.ui.components.LoadingStateCard
import com.example.ui.components.OfflineStateCard
import com.example.ui.components.PermissionDeniedCard
import com.example.ui.components.ShirpurServiceZoneCard
import com.example.ui.components.StateIllustrationCard
import com.example.ui.components.WorkspaceSwitcherCard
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
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@Composable
fun PartnerInboxScreen(
    partnerState: UiState<PartnerWorkspaceSnapshot>,
    onRetry: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = stringResource(R.string.partner_inbox_title),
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
                val items = partnerState.data.inbox
                if (items.isEmpty()) {
                    item {
                        StateIllustrationCard(
                            drawableRes = R.drawable.img_empty_bookings,
                            title = stringResource(R.string.nav_inbox),
                            body = stringResource(R.string.partner_inbox_empty),
                            testTag = "empty_partner_inbox_state",
                        )
                    }
                } else {
                    items(items, key = { it.id }) { msg ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = PureWhite),
                            border = BorderStroke(1.dp, BorderHairline),
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MintPrimary)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(text = msg.title, style = MaterialTheme.typography.titleMedium)
                                        Surface(color = MintSoftSurface, shape = RoundedCornerShape(999.dp)) {
                                            Text(
                                                text = msg.type.replace('_', ' ').uppercase(),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnMintContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                    Text(text = msg.body, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                    if (msg.createdAt.isNotBlank()) {
                                        Text(
                                            text = DateTimeUtil.formatUtcAsIst(msg.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkMuted,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PartnerProfileScreen(
    language: AppLanguage,
    session: SessionContext,
    activeWorkspace: Workspace,
    partnerState: UiState<PartnerWorkspaceSnapshot>,
    uploadedKycPath: String?,
    uploadedAvatarPath: String?,
    kycConsentAccepted: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSwitchWorkspace: (Workspace) -> Unit,
    onUploadAvatarUri: (Uri) -> Unit,
    onUploadKycUri: (Uri) -> Unit,
    onSubmitKycConsent: (Boolean) -> Unit,
    onInitiateBankOnboarding: (isAccountChange: Boolean, maskedHint: String) -> Unit,
    onSubmitOnboarding: (
        displayName: String,
        bio: String,
        submitForReview: Boolean,
        primaryLocalityId: String,
        serviceLocalityIds: List<String>,
        experienceYears: Int,
        languages: List<String>,
        serviceRates: List<ServiceRateInput>,
    ) -> Unit,
    onOpenSupportAndLegal: () -> Unit,
    onSignOut: () -> Unit,
    uploadedAadhaarPath: String? = null,
    uploadedPanPath: String? = null,
    onUploadAadhaarUri: (Uri) -> Unit = onUploadKycUri,
    onUploadPanUri: (Uri) -> Unit = onUploadKycUri,
    onOpenServiceZoneInMaps: ((String) -> Unit)? = null,
    onSubmitExtendedRegistration: (
        legalFullName: String,
        dateOfBirth: String,
        expertiseField: String,
        bio: String,
        submitForReview: Boolean,
        primaryLocalityId: String,
        serviceLocalityIds: List<String>,
        experienceYears: Int,
        languages: List<String>,
        serviceRates: List<ServiceRateInput>,
        bankName: String,
        bankAccountNumber: String,
        ifscCode: String,
        hourlyRatePaise: Int,
        contactPhone: String,
    ) -> Unit = { legalName, _, _, bio, submitForReview, primaryLocId, localityIds, expYears, languages, rates, _, _, _, _, _ ->
        onSubmitOnboarding(legalName, bio, submitForReview, primaryLocId, localityIds, expYears, languages, rates)
    },
) {
    val snapshot = (partnerState as? UiState.Success)?.data
    val profile = snapshot?.partnerProfile
    val verification = snapshot?.verification
    val payout = snapshot?.payoutAccount

    val idState = PartnerVerificationState.fromKey(verification?.status ?: session.partnerVerificationStatus)
    val bankState = PartnerVerificationState.fromKey(payout?.status ?: "pending")
    val opsApproved = profile?.isPublished == true || idState == PartnerVerificationState.VERIFIED
    val isSuspended = profile?.isSuspended == true
    val hasActiveService = (snapshot?.serviceRates?.any { it.isActive } == true)
    val hasActiveSlot = (snapshot?.availability?.any { it.isAvailable } == true)

    val publishGate = PartnerPublishGate.evaluate(
        phoneVerified = session.phoneVerified,
        identityStatus = idState,
        bankStatus = bankState,
        opsApproved = opsApproved,
        hasActiveService = hasActiveService,
        hasActiveSlot = hasActiveSlot,
        isSuspended = isSuspended,
    )

    var displayName by remember(profile?.legalFullName, profile?.displayName) {
        mutableStateOf(profile?.legalFullName?.ifBlank { profile.displayName }.orEmpty())
    }
    var contactPhone by remember(session.phone) {
        mutableStateOf(session.phone?.filter { it.isDigit() }?.takeLast(10).orEmpty())
    }
    var dateOfBirth by remember(profile?.dateOfBirth) { mutableStateOf(profile?.dateOfBirth.orEmpty()) }
    var expertiseField by remember(profile?.expertiseField) { mutableStateOf(profile?.expertiseField.orEmpty()) }
    var bio by remember(profile?.bio) { mutableStateOf(profile?.bio.orEmpty()) }
    var customHourlyRateText by remember(profile?.hourlyRatePaise) {
        mutableStateOf(((profile?.hourlyRatePaise ?: 29900) / 100).toString())
    }
    var bankName by remember(profile?.bankName, payout?.bankName) {
        mutableStateOf(profile?.bankName?.ifBlank { payout?.bankName.orEmpty() }.orEmpty())
    }
    var bankAccountNumber by remember(profile?.bankAccountNumber) {
        mutableStateOf(profile?.bankAccountNumber.orEmpty())
    }
    var ifscCode by remember(profile?.ifscCode, payout?.ifscCode) {
        mutableStateOf(profile?.ifscCode?.ifBlank { payout?.ifscCode.orEmpty() }.orEmpty())
    }
    var experienceYearsText by remember(profile?.experienceYears) {
        mutableStateOf((profile?.experienceYears ?: 2).toString())
    }
    val selectedLanguages = remember(profile?.languages) {
        mutableStateOf((profile?.languages ?: listOf("Marathi", "Hindi")).toSet())
    }
    var primaryLocalityId by remember(profile?.primaryLocalityId) {
        mutableStateOf(
            profile?.primaryLocalityId?.takeIf { it.isNotBlank() }
                ?: ApprovedReferenceCatalog.shirpurLocalities.first().id,
        )
    }
    val selectedLocalityIds = remember(profile?.serviceLocalityIds) {
        val initial = profile?.serviceLocalityIds.orEmpty().ifEmpty {
            listOf(ApprovedReferenceCatalog.shirpurLocalities.first().id)
        }
        mutableStateOf(initial.toSet())
    }
    val selectedCategoryRates = remember(snapshot?.serviceRates) {
        mutableStateMapOf<String, String>().apply {
            val saved = snapshot?.serviceRates.orEmpty()
            if (saved.isNotEmpty()) {
                saved.filter { it.isActive }
                    .distinctBy { it.categoryId }
                    .take(PartnerServiceCategoryValidator.MAX_PARTNER_SERVICE_CATEGORIES)
                    .forEach { put(it.categoryId, (it.pricePaise / 100).toString()) }
            } else {
                val firstCat = ApprovedReferenceCatalog.publishedCategories.first()
                put(firstCat.id, (firstCat.basePricePaise / 100).toString())
            }
        }
    }

    var consentChecked by remember(kycConsentAccepted) { mutableStateOf(kycConsentAccepted) }
    var bankChangeDialog by remember { mutableStateOf(false) }
    var maskedBankHint by remember { mutableStateOf("") }

    val aadhaarDone = uploadedAadhaarPath != null || !profile?.aadhaarDocPath.isNullOrBlank() || !verification?.aadhaarDocPath.isNullOrBlank()
    val panDone = uploadedPanPath != null || !profile?.panDocPath.isNullOrBlank() || !verification?.panDocPath.isNullOrBlank()
    val kycDone = uploadedKycPath != null || aadhaarDone || panDone || !verification?.kycDocPath.isNullOrBlank()
    val avatarDone = uploadedAvatarPath != null || !profile?.avatarPath.isNullOrBlank()

    val aadhaarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onUploadAadhaarUri(uri) }

    val panPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onUploadPanUri(uri) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onUploadAvatarUri(uri) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.partner_onboarding_title),
                style = MaterialTheme.typography.headlineMedium,
                color = InkPrimary,
            )
            if (publishGate.showVerifiedBadge) {
                Surface(color = MintSoftSurface, shape = RoundedCornerShape(999.dp), modifier = Modifier.testTag("partner_verified_badge")) {
                    Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Verified, contentDescription = stringResource(R.string.verified_badge), tint = MintPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.verified_badge), style = MaterialTheme.typography.labelMedium, color = OnMintContainer)
                    }
                }
            }
        }

        if (isSuspended) {
            Surface(color = StatusDangerBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().testTag("partner_suspended_banner")) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = StatusDanger)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${stringResource(R.string.partner_suspended_banner)} ${profile.suspendedReason.orEmpty()}".trim(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = StatusDanger,
                    )
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(ObsidianDark, ObsidianElevated)))
                        .padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = stringResource(R.string.partner_onboarding_title),
                            tint = RatingGold,
                            modifier = Modifier.size(28.dp),
                        )
                        Column {
                            Text(
                                text = "SHIRPUR PRO PARTNER STUDIO",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite.copy(alpha = 0.8f),
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Verify ID & Bank to Go Live",
                                style = MaterialTheme.typography.titleMedium,
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Publish Gate & Next Action Card (4 clear states: Incomplete, Pending verification, Verified, Changes required)
                val statusBgColor = when (idState) {
                    PartnerVerificationState.VERIFIED -> MintSoftSurface
                    PartnerVerificationState.ACTION_REQUIRED, PartnerVerificationState.REJECTED -> StatusDangerBg
                    else -> StatusWarningBg
                }
                val statusAccentColor = when (idState) {
                    PartnerVerificationState.VERIFIED -> OnMintContainer
                    PartnerVerificationState.ACTION_REQUIRED, PartnerVerificationState.REJECTED -> StatusDanger
                    else -> StatusWarning
                }
                Surface(
                    color = statusBgColor,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("publish_gate_card"),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.partner_publish_gate_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary,
                            )
                            Surface(
                                color = PureWhite,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, statusAccentColor.copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("partner_verification_status_pill"),
                            ) {
                                Text(
                                    text = localizedVerifLabel(idState),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = statusAccentColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Text(
                            text = "Identity: ${localizedVerifLabel(idState)} • Bank: ${localizedVerifLabel(bankState)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkPrimary,
                        )
                        Text(
                            text = verification?.nextActionHint ?: PartnerVerificationState.nextActionDescription(idState),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary,
                        )
                        if (!verification?.rejectionReason.isNullOrBlank()) {
                            Text(
                                text = "Requested changes: ${verification.rejectionReason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusDanger,
                            )
                        }
                        if (!publishGate.canPublish) {
                            publishGate.blockingReasons.forEach { reason ->
                                Text(text = "• $reason", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                        }
                    }
                }

                ChecklistStepRow(stringResource(R.string.onboarding_step_profile), session.phoneVerified && displayName.isNotBlank())
                ChecklistStepRow(stringResource(R.string.onboarding_step_services), selectedCategoryRates.isNotEmpty())
                ChecklistStepRow("${stringResource(R.string.onboarding_step_kyc)} (${localizedVerifLabel(idState)})", idState == PartnerVerificationState.VERIFIED || kycDone)
                ChecklistStepRow("${stringResource(R.string.onboarding_step_bank)} (${localizedVerifLabel(bankState)})", bankState == PartnerVerificationState.VERIFIED)
                ChecklistStepRow(stringResource(R.string.onboarding_step_schedule), hasActiveSlot)
                ChecklistStepRow(stringResource(R.string.onboarding_step_review), opsApproved && !isSuspended)

                HorizontalDivider(color = BorderHairline)

                // Step 1: Photo, Name, Experience, Languages
                OutlinedButton(
                    onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (avatarDone) "${stringResource(R.string.select_avatar_button)} ✓" else stringResource(R.string.select_avatar_button))
                }
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Full Name (as per Government ID)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it.filter { c -> c.isDigit() }.take(10) },
                    label = { Text("Contact Mobile Number (+91)") },
                    placeholder = { Text("9876543210") },
                    supportingText = if (!session.email.isNullOrBlank()) {
                        { Text("Signed-in email: ${session.email}") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("partner_profile_contact_phone_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateOfBirth,
                        onValueChange = { dateOfBirth = it.take(14) },
                        label = { Text("Date of Birth") },
                        placeholder = { Text("DD/MM/YYYY") },
                        singleLine = true,
                        modifier = Modifier.weight(0.5f),
                    )
                    OutlinedTextField(
                        value = customHourlyRateText,
                        onValueChange = { customHourlyRateText = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("Your Price (₹/hr)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.5f),
                    )
                }
                OutlinedTextField(
                    value = expertiseField,
                    onValueChange = { expertiseField = it },
                    label = { Text("Expertise in Field (e.g. Electrician & AC Repair)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = experienceYearsText,
                        onValueChange = { experienceYearsText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Experience (yrs)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.42f),
                    )
                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it },
                        label = { Text("Short work bio") },
                        modifier = Modifier.weight(0.58f),
                    )
                }

                Text("Languages spoken", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Marathi", "Hindi", "English").forEach { langName ->
                        val chosen = selectedLanguages.value.contains(langName)
                        FilterChip(
                            selected = chosen,
                            onClick = {
                                val next = selectedLanguages.value.toMutableSet()
                                if (chosen && next.size > 1) next.remove(langName) else next.add(langName)
                                selectedLanguages.value = next
                            },
                            label = { Text(langName) },
                        )
                    }
                }

                // Step 2: Shirpur Service Areas + Map Coverage Preview
                Text("Shirpur service localities", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApprovedReferenceCatalog.shirpurLocalities.forEach { loc ->
                        val chosen = selectedLocalityIds.value.contains(loc.id)
                        FilterChip(
                            selected = chosen,
                            onClick = {
                                val next = selectedLocalityIds.value.toMutableSet()
                                if (chosen && next.size > 1) next.remove(loc.id) else next.add(loc.id)
                                selectedLocalityIds.value = next
                                if (!next.contains(primaryLocalityId)) primaryLocalityId = next.first()
                            },
                            label = { Text(loc.label(language)) },
                        )
                    }
                }
                ShirpurServiceZoneCard(
                    highlightedLocalityIds = selectedLocalityIds.value.toList(),
                    title = stringResource(R.string.partner_service_area_map_title),
                    onOpenInGoogleMaps = onOpenServiceZoneInMaps,
                )

                // Step 3: Per-Service Categories & Rates (Strict max 3 distinct services)
                val maxServices = PartnerServiceCategoryValidator.MAX_PARTNER_SERVICE_CATEGORIES
                val limitReached = selectedCategoryRates.size >= maxServices
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.partner_service_rates_title),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        color = if (limitReached) StatusWarningBg else MintSoftSurface,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.testTag("partner_profile_service_count_badge"),
                    ) {
                        Text(
                            text = stringResource(R.string.partner_services_limit_counter, selectedCategoryRates.size),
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
                    modifier = Modifier.testTag("partner_profile_service_limit_note"),
                )
                ApprovedReferenceCatalog.publishedCategories.forEach { cat ->
                    val enabled = selectedCategoryRates.containsKey(cat.id)
                    val canToggle = enabled || selectedCategoryRates.size < maxServices
                    val rateStr = selectedCategoryRates[cat.id] ?: customHourlyRateText.ifBlank { (cat.basePricePaise / 100).toString() }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = enabled,
                            enabled = canToggle,
                            onCheckedChange = { checked ->
                                if (checked) {
                                    if (selectedCategoryRates.size < maxServices) {
                                        selectedCategoryRates[cat.id] = rateStr
                                    }
                                } else if (selectedCategoryRates.size > 1) {
                                    selectedCategoryRates.remove(cat.id)
                                }
                            },
                            modifier = Modifier.testTag("partner_service_checkbox_${cat.slug}"),
                        )
                        Text(
                            text = cat.label(language),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (canToggle) InkPrimary else InkMuted,
                        )
                        if (enabled) {
                            OutlinedTextField(
                                value = rateStr,
                                onValueChange = { selectedCategoryRates[cat.id] = it.filter { c -> c.isDigit() }.take(5) },
                                label = { Text("₹/hr") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(104.dp),
                            )
                        }
                    }
                }
                Text(stringResource(R.string.partner_rate_future_note), style = MaterialTheme.typography.labelSmall, color = InkMuted)

                HorizontalDivider(color = BorderHairline)

                // Step 4: Aadhaar & PAN Photo KYC for Admin Verification
                Text(text = "Government ID Photos (Aadhaar & PAN)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Upload clear photos of your Aadhaar Card and PAN Card. Your request goes directly to the Admin for analysis and verification.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            aadhaarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("upload_kyc_photo_button"),
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (aadhaarDone) "Aadhaar ✓" else "Aadhaar Photo")
                    }
                    OutlinedButton(
                        onClick = {
                            panPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("upload_pan_photo_button"),
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (panDone) "PAN Card ✓" else "PAN Photo")
                    }
                }

                // Step 5: Bank Account Details (Bank Name, Account Number, IFSC Code)
                Text(text = "Bank Details for Payouts", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text("Bank Name (e.g. State Bank of India)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bankAccountNumber,
                        onValueChange = { bankAccountNumber = it.filter { c -> c.isDigit() }.take(18) },
                        label = { Text("Account Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(0.55f),
                    )
                    OutlinedTextField(
                        value = ifscCode,
                        onValueChange = { ifscCode = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(11) },
                        label = { Text("IFSC Code") },
                        placeholder = { Text("SBIN0001234") },
                        singleLine = true,
                        modifier = Modifier.weight(0.45f),
                    )
                }

                // Commission Policy Transparency Card
                Surface(
                    color = MintSoftSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MintContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Platform Commission Structure", style = MaterialTheme.typography.titleSmall, color = OnMintContainer)
                        Text("• 5% overall order commission (Admin only)", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                        Text("• ₹20 fixed base fee per completed order (App)", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                        Text("• ₹1,000 Owner commission after ₹15,000 earnings", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = consentChecked,
                        onCheckedChange = { consentChecked = it },
                        modifier = Modifier.testTag("kyc_consent_checkbox"),
                    )
                    Text(
                        text = "I confirm my Legal Name, DOB, Aadhaar/PAN photos, and Bank/IFSC details are accurate for Admin review.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                Surface(
                    color = SoftCanvas,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = MintPrimary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Bank: ${payout?.maskedAccountLabel ?: "Not linked"} (${localizedVerifLabel(bankState)})",
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        if (payout?.payoutsPaused == true) {
                            Text(
                                text = stringResource(R.string.partner_bank_paused_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusDanger,
                            )
                        }
                        OutlinedButton(
                            onClick = { bankChangeDialog = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("bank_onboarding_button"),
                        ) {
                            Text(
                                if (bankState == PartnerVerificationState.VERIFIED) stringResource(R.string.partner_bank_change_cta)
                                else stringResource(R.string.partner_bank_verify_cta),
                            )
                        }
                    }
                }

                val buildRateInputs = {
                    val fallbackRate = (customHourlyRateText.toIntOrNull() ?: 299).coerceAtLeast(100) * 100
                    selectedCategoryRates.entries.map { (catId, rateText) ->
                        ServiceRateInput(
                            categoryId = catId,
                            hourlyRatePaise = ((rateText.toIntOrNull() ?: (fallbackRate / 100)).coerceAtLeast(100)) * 100,
                        )
                    }
                }
                val resolvedHourlyPaise = ((customHourlyRateText.toIntOrNull() ?: 299).coerceAtLeast(100)) * 100
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onSubmitExtendedRegistration(
                                displayName.ifBlank { session.phone ?: "Shirpur Partner" },
                                dateOfBirth.trim(),
                                expertiseField.trim(),
                                bio.trim(),
                                false,
                                primaryLocalityId,
                                selectedLocalityIds.value.toList(),
                                experienceYearsText.toIntOrNull() ?: 2,
                                selectedLanguages.value.toList(),
                                buildRateInputs().take(PartnerServiceCategoryValidator.MAX_PARTNER_SERVICE_CATEGORIES),
                                bankName.trim(),
                                bankAccountNumber.trim(),
                                ifscCode.trim(),
                                resolvedHourlyPaise,
                                contactPhone.trim(),
                            )
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_draft_button"),
                    ) {
                        Text(stringResource(R.string.resume_later_save), maxLines = 2)
                    }
                    Button(
                        enabled = consentChecked && selectedCategoryRates.size in 1..PartnerServiceCategoryValidator.MAX_PARTNER_SERVICE_CATEGORIES,
                        onClick = {
                            onSubmitKycConsent(true)
                            onSubmitExtendedRegistration(
                                displayName.ifBlank { session.phone ?: "Shirpur Partner" },
                                dateOfBirth.trim(),
                                expertiseField.trim(),
                                bio.trim(),
                                true,
                                primaryLocalityId,
                                selectedLocalityIds.value.toList(),
                                experienceYearsText.toIntOrNull() ?: 2,
                                selectedLanguages.value.toList(),
                                buildRateInputs().take(PartnerServiceCategoryValidator.MAX_PARTNER_SERVICE_CATEGORIES),
                                bankName.trim(),
                                bankAccountNumber.trim(),
                                ifscCode.trim(),
                                resolvedHourlyPaise,
                                contactPhone.trim(),
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SevaOrange),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("submit_verification_button"),
                    ) {
                        Text(stringResource(R.string.submit_verification_button))
                    }
                }
            }
        }

        WorkspaceSwitcherCard(
            eligibleWorkspaces = session.eligibleWorkspaces,
            activeWorkspace = activeWorkspace,
            onSwitchWorkspace = onSwitchWorkspace,
        )

        LanguageSelectorCard(currentLanguage = language, onSelectLanguage = onSelectLanguage)

        OutlinedButton(
            onClick = onOpenSupportAndLegal,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.support_legal_title))
        }

        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(stringResource(R.string.sign_out), color = MaterialTheme.colorScheme.error)
        }
    }

    if (bankChangeDialog) {
        val isChange = bankState == PartnerVerificationState.VERIFIED
        AlertDialog(
            onDismissRequest = { bankChangeDialog = false },
            title = { Text(if (isChange) stringResource(R.string.partner_bank_change_cta) else stringResource(R.string.partner_bank_verify_cta)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isChange) {
                            "Changing your bank destination pauses new payouts until the regulated payout provider completes reverification."
                        } else {
                            "NearSeva uses a regulated hosted payout check and stores only a masked account label and provider reference."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = maskedBankHint,
                        onValueChange = { maskedBankHint = it.take(16) },
                        label = { Text("Display label (e.g. SBI ••••4821)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val hint = maskedBankHint.ifBlank { "Bank •••• pending" }
                        bankChangeDialog = false
                        onInitiateBankOnboarding(isChange, hint)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                ) {
                    Text("Start Hosted Check")
                }
            },
            dismissButton = {
                TextButton(onClick = { bankChangeDialog = false }) { Text(stringResource(R.string.back)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PartnerOnboardingSheet(
    language: AppLanguage = AppLanguage.ENGLISH,
    initialEmail: String? = null,
    initialPhone: String? = null,
    uploadedKycPath: String?,
    uploadedAadhaarPath: String? = null,
    uploadedPanPath: String? = null,
    onDismiss: () -> Unit,
    onUploadKycUri: (Uri) -> Unit,
    onUploadAadhaarUri: (Uri) -> Unit = onUploadKycUri,
    onUploadPanUri: (Uri) -> Unit = onUploadKycUri,
    onSubmitKycConsent: (Boolean) -> Unit,
    onOpenServiceZoneInMaps: ((String) -> Unit)? = null,
    onSubmitOnboarding: (
        legalFullName: String,
        contactPhone: String,
        dateOfBirth: String,
        expertiseField: String,
        hourlyRatePaise: Int,
        selectedCategoryIds: List<String>,
        serviceLocalityIds: List<String>,
        bankName: String,
        bankAccountNumber: String,
        ifscCode: String,
        submitForReview: Boolean,
    ) -> Unit,
) {
    var legalFullName by remember { mutableStateOf("") }
    var contactPhone by remember(initialPhone) {
        mutableStateOf(initialPhone?.filter { it.isDigit() }?.takeLast(10).orEmpty())
    }
    var dateOfBirth by remember { mutableStateOf("") }
    var expertiseField by remember { mutableStateOf("") }
    var hourlyRateText by remember { mutableStateOf("299") }
    var bankName by remember { mutableStateOf("") }
    var bankAccountNumber by remember { mutableStateOf("") }
    var ifscCode by remember { mutableStateOf("") }
    val selectedCategories = remember {
        mutableStateOf(setOf(ApprovedReferenceCatalog.publishedCategories.first().id))
    }
    val selectedLocalityIds = remember {
        mutableStateOf(setOf(ApprovedReferenceCatalog.shirpurLocalities.first().id))
    }
    var consentChecked by remember { mutableStateOf(false) }

    val aadhaarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onUploadAadhaarUri(uri) }

    val panPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onUploadPanUri(uri) }

    val hasAadhaar = uploadedAadhaarPath != null || uploadedKycPath != null
    val hasPan = uploadedPanPath != null
    val maxServices = PartnerServiceCategoryValidator.MAX_PARTNER_SERVICE_CATEGORIES
    val limitReached = selectedCategories.value.size >= maxServices
    val parsedRatePaise = ((hourlyRateText.toIntOrNull() ?: 299).coerceAtLeast(100)) * 100
    val isBankValid = bankName.trim().length >= 2 &&
        bankAccountNumber.filter { it.isDigit() }.length >= 8 &&
        ifscCode.trim().length >= 8
    val isReadyForSubmit = legalFullName.trim().length >= 3 &&
        dateOfBirth.trim().length >= 6 &&
        selectedCategories.value.size in 1..maxServices &&
        selectedLocalityIds.value.isNotEmpty() &&
        hasAadhaar &&
        hasPan &&
        isBankValid &&
        consentChecked

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(ObsidianDark, ObsidianElevated)))
                    .padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = RatingGold, modifier = Modifier.size(28.dp))
                    Column {
                        Text(
                            text = "PARTNER KYC & REGISTRATION",
                            style = MaterialTheme.typography.labelMedium,
                            color = PureWhite.copy(alpha = 0.8f),
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Complete profile for Admin approval",
                            style = MaterialTheme.typography.titleMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Section 1: Legal Identity, Contact Details & DOB
            Text("1. Full Name, Contact Details & DOB", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
            OutlinedTextField(
                value = legalFullName,
                onValueChange = { legalFullName = it },
                label = { Text("Full Name (according to Govt ID)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("partner_legal_name_input"),
            )
            OutlinedTextField(
                value = contactPhone,
                onValueChange = { contactPhone = it.filter { c -> c.isDigit() }.take(10) },
                label = { Text("Contact Mobile Number (+91)") },
                placeholder = { Text("9876543210") },
                supportingText = if (!initialEmail.isNullOrBlank()) {
                    { Text("Account email: $initialEmail") }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("partner_contact_phone_input"),
            )
            OutlinedTextField(
                value = dateOfBirth,
                onValueChange = { dateOfBirth = it.take(14) },
                label = { Text("Date of Birth (DD/MM/YYYY)") },
                placeholder = { Text("15/08/1994") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("partner_dob_input"),
            )

            // Section 2: Shirpur Service Area + Coverage Map
            Text("2. Shirpur Service Area", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ApprovedReferenceCatalog.shirpurLocalities.forEach { loc ->
                    val chosen = selectedLocalityIds.value.contains(loc.id)
                    FilterChip(
                        selected = chosen,
                        onClick = {
                            val next = selectedLocalityIds.value.toMutableSet()
                            if (chosen && next.size > 1) next.remove(loc.id) else next.add(loc.id)
                            selectedLocalityIds.value = next
                        },
                        label = { Text(loc.label(language)) },
                    )
                }
            }
            ShirpurServiceZoneCard(
                highlightedLocalityIds = selectedLocalityIds.value.toList(),
                title = stringResource(R.string.partner_service_area_map_title),
                onOpenInGoogleMaps = onOpenServiceZoneInMaps,
            )

            // Section 3: Expertise, Up to 3 Service Categories & Custom Hourly Rate
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("3. Services & Hourly Rate", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
                Surface(
                    color = if (limitReached) StatusWarningBg else MintSoftSurface,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("sheet_service_count_badge"),
                ) {
                    Text(
                        text = stringResource(R.string.partner_services_limit_counter, selectedCategories.value.size),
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
                modifier = Modifier.testTag("sheet_service_limit_note"),
            )
            OutlinedTextField(
                value = expertiseField,
                onValueChange = { expertiseField = it },
                label = { Text("Expertise in the field (e.g. AC & TV Repair)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("partner_expertise_input"),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ApprovedReferenceCatalog.publishedCategories.forEach { cat ->
                    val chosen = selectedCategories.value.contains(cat.id)
                    val canSelect = chosen || selectedCategories.value.size < maxServices
                    FilterChip(
                        selected = chosen,
                        enabled = canSelect,
                        onClick = {
                            val next = selectedCategories.value.toMutableSet()
                            if (chosen) {
                                if (next.size > 1) next.remove(cat.id)
                            } else if (next.size < maxServices) {
                                next.add(cat.id)
                            }
                            selectedCategories.value = next
                        },
                        label = { Text(cat.label(language)) },
                        modifier = Modifier.testTag("sheet_service_chip_${cat.slug}"),
                    )
                }
            }
            OutlinedTextField(
                value = hourlyRateText,
                onValueChange = { hourlyRateText = it.filter { ch -> ch.isDigit() }.take(5) },
                label = { Text("Your Price per Hour (₹/hr)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("partner_hourly_rate_input"),
            )

            // Section 4: Aadhaar Card Photo + PAN Card Photo
            Text("4. Aadhaar & PAN Card Photos", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { aadhaarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("sheet_aadhaar_photo_button"),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasAadhaar) "Aadhaar ✓" else "Aadhaar Photo")
                }
                OutlinedButton(
                    onClick = { panPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("sheet_pan_photo_button"),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasPan) "PAN Card ✓" else "PAN Photo")
                }
            }

            // Section 5: Bank Account, Bank Name, IFSC Code
            Text("5. Bank Account Details", style = MaterialTheme.typography.titleSmall, color = InkPrimary)
            OutlinedTextField(
                value = bankName,
                onValueChange = { bankName = it },
                label = { Text("Bank Name (e.g. SBI, HDFC, Bank of Baroda)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("partner_bank_name_input"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = bankAccountNumber,
                    onValueChange = { bankAccountNumber = it.filter { c -> c.isDigit() }.take(18) },
                    label = { Text("Bank Account Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.56f).testTag("partner_bank_account_input"),
                )
                OutlinedTextField(
                    value = ifscCode,
                    onValueChange = { ifscCode = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(11) },
                    label = { Text("IFSC Code") },
                    placeholder = { Text("SBIN0001234") },
                    singleLine = true,
                    modifier = Modifier.weight(0.44f).testTag("partner_ifsc_input"),
                )
            }

            // Transparent Commission Summary
            Surface(
                color = MintSoftSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MintContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Partner Commission Terms", style = MaterialTheme.typography.titleSmall, color = OnMintContainer)
                    Text("• 5% overall order commission -> Admin only", style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                    Text("• ₹20 fixed base fee per order -> App", style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                    Text("• After ₹15,000 earnings: ₹1,000 -> Owner", style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = consentChecked, onCheckedChange = { consentChecked = it })
                Text(
                    text = "I authorize Admin to review my Aadhaar, PAN, and Bank details for Partner verification.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        onSubmitOnboarding(
                            legalFullName.trim().ifBlank { "Shirpur Partner" },
                            contactPhone.trim(),
                            dateOfBirth.trim(),
                            expertiseField.trim(),
                            parsedRatePaise,
                            selectedCategories.value.take(maxServices),
                            selectedLocalityIds.value.toList(),
                            bankName.trim(),
                            bankAccountNumber.trim(),
                            ifscCode.trim(),
                            false,
                        )
                    },
                    modifier = Modifier.weight(0.42f).heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.resume_later_save), maxLines = 1)
                }
                Button(
                    onClick = {
                        onSubmitKycConsent(true)
                        onSubmitOnboarding(
                            legalFullName.trim(),
                            contactPhone.trim(),
                            dateOfBirth.trim(),
                            expertiseField.trim(),
                            parsedRatePaise,
                            selectedCategories.value.take(maxServices),
                            selectedLocalityIds.value.toList(),
                            bankName.trim(),
                            bankAccountNumber.trim(),
                            ifscCode.trim(),
                            true,
                        )
                    },
                    enabled = isReadyForSubmit,
                    colors = ButtonDefaults.buttonColors(containerColor = SevaOrange),
                    modifier = Modifier.weight(0.58f).heightIn(min = 50.dp).testTag("sheet_submit_partner_button"),
                ) {
                    Text("Submit to Admin")
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
internal fun localizedVerifLabel(state: PartnerVerificationState): String = when (state) {
    PartnerVerificationState.DRAFT -> stringResource(R.string.verif_state_incomplete)
    PartnerVerificationState.PENDING,
    PartnerVerificationState.UNDER_REVIEW -> stringResource(R.string.verif_state_pending_verification)
    PartnerVerificationState.VERIFIED -> stringResource(R.string.verif_state_verified)
    PartnerVerificationState.ACTION_REQUIRED,
    PartnerVerificationState.REJECTED -> stringResource(R.string.verif_state_changes_required)
}

@Composable
private fun ChecklistStepRow(title: String, completed: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (completed) StatusSuccess else InkMuted,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            color = if (completed) InkPrimary else InkSecondary,
        )
    }
}
