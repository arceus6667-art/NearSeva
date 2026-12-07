package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.core.DateTimeUtil
import com.example.core.MoneyFormatter
import com.example.core.PartnerPublishGate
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
import com.example.ui.components.StateIllustrationCard
import com.example.ui.components.WorkspaceSwitcherCard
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

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName.orEmpty()) }
    var bio by remember(profile?.bio) { mutableStateOf(profile?.bio.orEmpty()) }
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
                saved.filter { it.isActive }.forEach { put(it.categoryId, (it.pricePaise / 100).toString()) }
            } else {
                val firstCat = ApprovedReferenceCatalog.publishedCategories.first()
                put(firstCat.id, (firstCat.basePricePaise / 100).toString())
            }
        }
    }

    var consentChecked by remember(kycConsentAccepted) { mutableStateOf(kycConsentAccepted) }
    var bankChangeDialog by remember { mutableStateOf(false) }
    var maskedBankHint by remember { mutableStateOf("") }

    val kycDone = uploadedKycPath != null || !verification?.kycDocPath.isNullOrBlank()
    val avatarDone = uploadedAvatarPath != null || !profile?.avatarPath.isNullOrBlank()

    val kycPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onUploadKycUri(uri) }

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
                Image(
                    painter = painterResource(id = R.drawable.img_partner_onboarding),
                    contentDescription = stringResource(R.string.partner_onboarding_title),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                )

                // Publish Gate & Next Action Card
                Surface(
                    color = if (publishGate.canPublish) MintSoftSurface else StatusWarningBg,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().testTag("publish_gate_card"),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "${stringResource(R.string.partner_publish_gate_title)}: ${if (publishGate.canPublish) "LIVE" else "NOT PUBLISHED"}",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (publishGate.canPublish) OnMintContainer else StatusWarning,
                        )
                        Text(
                            text = "ID: ${localizedVerifLabel(idState)} • Bank: ${localizedVerifLabel(bankState)}",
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
                                text = "Reason: ${verification.rejectionReason}",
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
                    label = { Text(stringResource(R.string.full_name_label)) },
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
                        label = { Text(stringResource(R.string.booking_notes_label)) },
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

                // Step 2: Shirpur Service Areas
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

                // Step 3: Per-Service Categories & Rates
                Text(stringResource(R.string.partner_service_rates_title), style = MaterialTheme.typography.titleSmall)
                ApprovedReferenceCatalog.publishedCategories.forEach { cat ->
                    val enabled = selectedCategoryRates.containsKey(cat.id)
                    val rateStr = selectedCategoryRates[cat.id] ?: (cat.basePricePaise / 100).toString()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Checkbox(
                            checked = enabled,
                            onCheckedChange = { checked ->
                                if (checked) selectedCategoryRates[cat.id] = rateStr
                                else if (selectedCategoryRates.size > 1) selectedCategoryRates.remove(cat.id)
                            },
                        )
                        Text(text = cat.label(language), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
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

                // Step 4: Localized Pre-Consent KYC & Voluntary Aadhaar Gate
                Text(text = stringResource(R.string.id_consent_title), style = MaterialTheme.typography.titleMedium)
                Text(text = stringResource(R.string.id_consent_body), style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                Surface(color = SoftCanvas, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.kyc_data_shared_label), style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                        Text(stringResource(R.string.kyc_purpose_label), style = MaterialTheme.typography.labelSmall, color = InkPrimary)
                        Text(stringResource(R.string.kyc_alternatives_label), style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    }
                }
                Surface(color = StatusDangerBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.id_aadhaar_disabled),
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusDanger,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = consentChecked,
                        onCheckedChange = { consentChecked = it },
                        modifier = Modifier.testTag("kyc_consent_checkbox"),
                    )
                    Text(
                        text = "I consent to submitting my alternate Government ID photo for authorized Shirpur verification.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }

                OutlinedButton(
                    onClick = {
                        kycPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("upload_kyc_photo_button"),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (kycDone) "${stringResource(R.string.upload_kyc_button)} ✓" else stringResource(R.string.upload_kyc_button))
                }

                // Step 5: Bank Payout Verification Trigger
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

                // Resume Later Draft vs Full Submission
                val buildRateInputs = {
                    selectedCategoryRates.entries.map { (catId, rateText) ->
                        ServiceRateInput(
                            categoryId = catId,
                            hourlyRatePaise = ((rateText.toIntOrNull() ?: 249).coerceAtLeast(100)) * 100,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            onSubmitOnboarding(
                                displayName.ifBlank { session.phone ?: "Shirpur Partner" },
                                bio.trim(),
                                false,
                                primaryLocalityId,
                                selectedLocalityIds.value.toList(),
                                experienceYearsText.toIntOrNull() ?: 2,
                                selectedLanguages.value.toList(),
                                buildRateInputs(),
                            )
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_draft_button"),
                    ) {
                        Text(stringResource(R.string.resume_later_save), maxLines = 2)
                    }
                    Button(
                        enabled = consentChecked,
                        onClick = {
                            onSubmitKycConsent(true)
                            onSubmitOnboarding(
                                displayName.ifBlank { session.phone ?: "Shirpur Partner" },
                                bio.trim(),
                                true,
                                primaryLocalityId,
                                selectedLocalityIds.value.toList(),
                                experienceYearsText.toIntOrNull() ?: 2,
                                selectedLanguages.value.toList(),
                                buildRateInputs(),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnerOnboardingSheet(
    uploadedKycPath: String?,
    onDismiss: () -> Unit,
    onUploadKycUri: (Uri) -> Unit,
    onSubmitKycConsent: (Boolean) -> Unit,
    onSubmitOnboarding: (displayName: String, bio: String, submitForReview: Boolean) -> Unit,
) {
    var displayName by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var consentChecked by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) onUploadKycUri(uri) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = stringResource(R.string.partner_onboarding_title), style = MaterialTheme.typography.titleLarge)
            Text(text = stringResource(R.string.id_consent_body), style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
            Surface(color = SoftCanvas, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.kyc_data_shared_label), style = MaterialTheme.typography.labelSmall)
                    Text(stringResource(R.string.kyc_purpose_label), style = MaterialTheme.typography.labelSmall)
                    Text(stringResource(R.string.kyc_alternatives_label), style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                }
            }
            Surface(color = StatusDangerBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.id_aadhaar_disabled),
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusDanger,
                    modifier = Modifier.padding(10.dp),
                )
            }
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text(stringResource(R.string.full_name_label)) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text(stringResource(R.string.booking_notes_label)) },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (uploadedKycPath != null) "${stringResource(R.string.upload_kyc_button)} ✓" else stringResource(R.string.upload_kyc_button))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = consentChecked, onCheckedChange = { consentChecked = it })
                Text("I consent to alternate Government ID verification.", style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSubmitOnboarding(displayName.trim().ifBlank { "Shirpur Partner" }, bio.trim(), false) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.resume_later_save))
                }
                Button(
                    onClick = {
                        onSubmitKycConsent(true)
                        onSubmitOnboarding(displayName.trim(), bio.trim(), true)
                    },
                    enabled = displayName.trim().length >= 3 && consentChecked,
                    colors = ButtonDefaults.buttonColors(containerColor = SevaOrange),
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                ) {
                    Text(stringResource(R.string.submit_verification_button))
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
internal fun localizedVerifLabel(state: PartnerVerificationState): String = when (state) {
    PartnerVerificationState.PENDING -> stringResource(R.string.verif_state_pending)
    PartnerVerificationState.VERIFIED -> stringResource(R.string.verif_state_verified)
    PartnerVerificationState.ACTION_REQUIRED -> stringResource(R.string.verif_state_action_required)
    PartnerVerificationState.REJECTED -> stringResource(R.string.verif_state_rejected)
    PartnerVerificationState.UNDER_REVIEW -> stringResource(R.string.verif_state_under_review)
    PartnerVerificationState.DRAFT -> stringResource(R.string.verif_state_pending)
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
