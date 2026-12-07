package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FormatPaint
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Plumbing
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppEnvironmentConfig
import com.example.core.AppLanguage
import com.example.core.EnvironmentMode
import com.example.core.MoneyFormatter
import com.example.core.Workspace
import com.example.data.model.PublicPartner
import com.example.data.model.ServiceCategory
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.DevBannerBg
import com.example.ui.theme.DevBannerText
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
import com.example.ui.theme.SevaOrangeContainer
import com.example.ui.theme.SurfaceMuted
import com.example.ui.theme.StagingBannerBg
import com.example.ui.theme.StagingBannerText
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg

@Composable
fun EnvironmentBanner(envConfig: AppEnvironmentConfig) {
    if (envConfig.mode.isNonProductionBannerVisible) {
        val bg = if (envConfig.mode == EnvironmentMode.DEVELOPMENT) DevBannerBg else StagingBannerBg
        val fg = if (envConfig.mode == EnvironmentMode.DEVELOPMENT) DevBannerText else StagingBannerText
        val label = if (envConfig.mode == EnvironmentMode.DEVELOPMENT) {
            stringResource(R.string.env_banner_dev)
        } else {
            stringResource(R.string.env_banner_staging)
        }
        Surface(
            color = bg,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("environment_banner"),
        ) {
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }
    if (!envConfig.isFirebaseReady) {
        Surface(
            color = MintSoftSurface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.env_banner_unconfigured),
                color = OnMintContainer,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
    }
}

fun categoryIcon(iconKey: String): ImageVector = when (iconKey) {
    "bolt" -> Icons.Rounded.Bolt
    "plumbing" -> Icons.Rounded.Plumbing
    "ac_unit" -> Icons.Rounded.AcUnit
    "cleaning_services" -> Icons.Rounded.CleaningServices
    "carpenter" -> Icons.Rounded.Handyman
    "format_paint" -> Icons.Rounded.FormatPaint
    "pest_control" -> Icons.Rounded.BugReport
    "water_drop" -> Icons.Rounded.WaterDrop
    "spa" -> Icons.Rounded.Spa
    "security" -> Icons.Rounded.Security
    "home" -> Icons.Rounded.Home
    "tv" -> Icons.Rounded.Tv
    else -> Icons.Rounded.Build
}

@Composable
fun CompactPartnerCard(
    partner: PublicPartner,
    localityName: String,
    onViewProfile: () -> Unit,
    onBookClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val proximityText = if (partner.approxDistanceKm != null) {
        "~${String.format("%.1f", partner.approxDistanceKm)} km • $localityName"
    } else {
        localityName
    }
    val isVerifiedPro = partner.verificationStatus == "approved" || partner.verificationStatus == "verified"

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onViewProfile)
            .testTag("partner_card_${partner.partnerId}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderHairline),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(ObsidianDark, ObsidianElevated),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = partner.displayName.split(" ").take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString(""),
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = partner.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (isVerifiedPro) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = stringResource(R.string.verified_badge),
                                    tint = MintPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            color = MintSoftSurface,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MintContainer),
                        ) {
                            Text(
                                text = stringResource(R.string.pay_after_service_badge),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = OnMintContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = buildString {
                            append(proximityText)
                            if (partner.completedJobsCount > 0) {
                                append(" • ${partner.completedJobsCount}+ jobs")
                            } else if (partner.experienceYears > 0) {
                                append(" • ${partner.experienceYears} yrs exp")
                            }
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = InkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (partner.bio.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = partner.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderHairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = MoneyFormatter.formatPaise(partner.hourlyRatePaise),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary,
                        )
                        Text(
                            text = "/hr • Min ${partner.minBillableMinutes}m",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${partner.nextSlotIst} • ${partner.languages.joinToString(", ")}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (partner.isAvailableNow) StatusSuccess else InkSecondary,
                        fontWeight = if (partner.isAvailableNow) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onBookClick,
                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianDark, contentColor = PureWhite),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag("book_partner_button"),
                ) {
                    Text(
                        text = stringResource(R.string.book_now),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PartnerProfileSheet(
    language: AppLanguage,
    partner: PublicPartner,
    localityName: String,
    categories: List<ServiceCategory>,
    onDismiss: () -> Unit,
    onBookClick: () -> Unit,
    onBlockPartner: (String) -> Unit,
    onReportPartner: (String) -> Unit,
    onOpenServiceZoneInMaps: ((String) -> Unit)? = null,
) {
    val acceptedLabels = categories
        .filter { partner.acceptedCategories.isEmpty() || partner.acceptedCategories.contains(it.id) || partner.acceptedCategories.contains(it.slug) }
        .map { it.label(language) }
    val isVerifiedPro = partner.verificationStatus == "approved" || partner.verificationStatus == "verified"

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("partner_profile_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MintContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = partner.displayName.take(2).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = OnMintContainer,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = partner.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary,
                        )
                        if (isVerifiedPro) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(color = MintSoftSurface, shape = RoundedCornerShape(50)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.verified_badge), style = MaterialTheme.typography.labelMedium, color = OnMintContainer)
                                }
                            }
                        }
                    }
                    Text(
                        text = "$localityName • ${partner.experienceYears} yrs experience",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                }
            }

            if (partner.bio.isNotBlank()) {
                Text(text = partner.bio, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
            }

            Surface(
                color = MintSoftSurface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MintContainer),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pay_after_service_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = MintPrimary,
                        modifier = Modifier.size(20.dp),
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
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderHairline)

            Text(
                text = stringResource(
                    R.string.hourly_rate_label,
                    MoneyFormatter.formatPaise(partner.hourlyRatePaise),
                    partner.minBillableMinutes,
                ),
                style = MaterialTheme.typography.titleMedium,
                color = SevaOrange,
            )
            Text(
                text = "${stringResource(R.string.next_slot_label, partner.nextSlotIst)} • Experience: ${partner.experienceYears} yrs",
                style = MaterialTheme.typography.bodyMedium,
                color = InkPrimary,
            )
            Text(
                text = "Languages: ${partner.languages.joinToString(", ")}",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
            )

            Text(text = "Accepted services", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                acceptedLabels.forEach { label ->
                    Surface(
                        color = MintSoftSurface,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MintContainer),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = OnMintContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            ShirpurServiceZoneCard(
                highlightedLocalityIds = partner.serviceLocalityIds.ifEmpty {
                    listOfNotNull(partner.primaryLocalityId.takeIf { it.isNotBlank() })
                },
                onOpenInGoogleMaps = onOpenServiceZoneInMaps,
            )

            Button(
                onClick = onBookClick,
                colors = ButtonDefaults.buttonColors(containerColor = SevaOrange, contentColor = PureWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
            ) {
                Text(stringResource(R.string.book_service_title, partner.displayName))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onReportPartner(partner.partnerId) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("report_partner_button"),
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Report")
                }
                OutlinedButton(
                    onClick = { onBlockPartner(partner.partnerId) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("block_partner_button"),
                ) {
                    Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Block")
                }
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@Composable
fun BookingStatusPill(status: String) {
    val (bg, fg, labelRes) = when (status) {
        "accepted" -> Triple(MintSoftSurface, MintPrimary, R.string.booking_status_accepted)
        "en_route" -> Triple(MintContainer, OnMintContainer, R.string.booking_status_en_route)
        "arrived" -> Triple(MintContainer, OnMintContainer, R.string.booking_status_arrived)
        "in_progress" -> Triple(StatusWarningBg, StatusWarning, R.string.booking_status_in_progress)
        "completion_requested" -> Triple(StatusWarningBg, StatusWarning, R.string.booking_status_completion_requested)
        "completed" -> Triple(StatusSuccessBg, StatusSuccess, R.string.booking_status_completed)
        "declined" -> Triple(StatusDangerBg, StatusDanger, R.string.booking_status_declined)
        "expired" -> Triple(StatusDangerBg, StatusDanger, R.string.booking_status_expired)
        "cancelled" -> Triple(StatusDangerBg, StatusDanger, R.string.booking_status_cancelled)
        "disputed" -> Triple(StatusDangerBg, StatusDanger, R.string.booking_status_disputed)
        else -> Triple(MintContainer, OnMintContainer, R.string.booking_status_requested)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = stringResource(labelRes),
            color = fg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun LanguageSelectorCard(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Language, contentDescription = null, tint = MintPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.language_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppLanguage.entries.forEach { lang ->
                    val selected = lang == currentLanguage
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.nativeLabel) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MintContainer,
                            selectedLabelColor = OnMintContainer,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("lang_chip_${lang.code}"),
                    )
                }
            }
        }
    }
}

@Composable
fun WorkspaceSwitcherCard(
    eligibleWorkspaces: List<Workspace>,
    activeWorkspace: Workspace,
    onSwitchWorkspace: (Workspace) -> Unit,
) {
    if (eligibleWorkspaces.size <= 1) return
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.workspace_switcher_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                eligibleWorkspaces.forEach { workspace ->
                    val label = when (workspace) {
                        Workspace.CUSTOMER -> stringResource(R.string.workspace_customer)
                        Workspace.PARTNER -> stringResource(R.string.workspace_partner)
                        Workspace.OPERATIONS -> stringResource(R.string.workspace_operations)
                    }
                    FilterChip(
                        selected = workspace == activeWorkspace,
                        onClick = { onSwitchWorkspace(workspace) },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MintPrimary,
                            selectedLabelColor = PureWhite,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("workspace_switch_${workspace.key}"),
                    )
                }
            }
        }
    }
}

@Composable
fun LoadingStateCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = MintPrimary)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.state_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = InkSecondary,
        )
    }
}

@Composable
fun OfflineStateCard(onRetry: () -> Unit) {
    StateIllustrationCard(
        drawableRes = R.drawable.img_offline_shield,
        title = stringResource(R.string.state_offline_title),
        body = stringResource(R.string.state_offline_body),
        actionLabel = stringResource(R.string.state_retry),
        onAction = onRetry,
        testTag = "offline_state_card",
    )
}

@Composable
fun PermissionDeniedCard(reason: String? = null, onBack: (() -> Unit)? = null) {
    StateIllustrationCard(
        drawableRes = R.drawable.img_offline_shield,
        title = stringResource(R.string.state_permission_denied_title),
        body = reason ?: stringResource(R.string.state_permission_denied_body),
        actionLabel = onBack?.let { stringResource(R.string.back) },
        onAction = onBack,
        testTag = "permission_denied_card",
    )
}

@Composable
fun ErrorRetryCard(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("error_retry_card"),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, StatusDangerBg),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = StatusDanger)
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onRetry,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.state_retry))
            }
        }
    }
}

@Composable
fun StateIllustrationCard(
    drawableRes: Int,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    testTag: String = "empty_state_card",
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                color = SurfaceMuted,
                shape = CircleShape,
                modifier = Modifier.size(64.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Build,
                        contentDescription = title,
                        tint = MintPrimary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianDark, contentColor = PureWhite),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ShirpurLocalityHeaderChip(
    localityName: String,
    onClick: () -> Unit,
) {
    Surface(
        color = PureWhite,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderHairline),
        shadowElevation = 1.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag("shirpur_locality_selector"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = MintContainer,
                shape = CircleShape,
                modifier = Modifier.size(30.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOn,
                        contentDescription = stringResource(R.string.select_locality),
                        tint = MintPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = localityName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = InkPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.city_badge_shirpur),
                    style = MaterialTheme.typography.labelMedium,
                    color = InkMuted,
                )
            }
        }
    }
}
