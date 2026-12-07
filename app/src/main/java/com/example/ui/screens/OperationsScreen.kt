package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AccessGuard
import com.example.core.AppLanguage
import com.example.core.AuthorizationDecision
import com.example.core.DateTimeUtil
import com.example.core.MoneyFormatter
import com.example.core.SessionContext
import com.example.core.Workspace
import com.example.data.model.ApprovedReferenceCatalog
import com.example.data.model.UiState
import com.example.data.repository.OperationsSnapshot
import com.example.ui.components.BookingStatusPill
import com.example.ui.components.ErrorRetryCard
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

@Composable
fun OperationsPortalScreen(
    language: AppLanguage,
    session: SessionContext,
    activeWorkspace: Workspace,
    operationsState: UiState<OperationsSnapshot>,
    onRetry: () -> Unit,
    onSwitchWorkspace: (Workspace) -> Unit,
    onAction: (action: String, targetId: String, reason: String?, isEnabled: Boolean?) -> Unit,
    onSignOut: () -> Unit,
) {
    // Defense-in-depth UI gate: strictly require Operations role + MFA + Shirpur city scope
    val decision = AccessGuard.canAccessWorkspace(
        Workspace.OPERATIONS,
        session,
        ApprovedReferenceCatalog.SHIRPUR_CITY_ID,
    )
    if (decision !is AuthorizationDecision.Allowed) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(SoftCanvas)
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            PermissionDeniedCard(
                reason = stringResource(R.string.state_permission_denied_body),
                onBack = { onSwitchWorkspace(Workspace.CUSTOMER) },
            )
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var bookingTokenQuery by remember { mutableStateOf("") }
    val tabs = listOf(
        stringResource(R.string.ops_tab_verifications),
        stringResource(R.string.ops_tab_bookings),
        stringResource(R.string.ops_tab_disputes),
        stringResource(R.string.ops_tab_finance),
        stringResource(R.string.ops_tab_serviceability),
        stringResource(R.string.ops_tab_audit),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas)
            .testTag("operations_portal_root"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.ops_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary,
                    )
                    Surface(
                        color = MintContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.ops_scope_label,
                                ApprovedReferenceCatalog.shirpurCity.label(language),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = OnMintContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
                OutlinedButton(onClick = onSignOut, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.sign_out))
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            WorkspaceSwitcherCard(
                eligibleWorkspaces = session.eligibleWorkspaces,
                activeWorkspace = activeWorkspace,
                onSwitchWorkspace = onSwitchWorkspace,
            )
        }

        ScrollableTabRow(selectedTabIndex = selectedTab, containerColor = PureWhite, edgePadding = 12.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) },
                )
            }
        }

        when (operationsState) {
            is UiState.Loading -> LoadingStateCard()
            is UiState.Offline -> OfflineStateCard(onRetry)
            is UiState.PermissionDenied -> PermissionDeniedCard(operationsState.reason)
            is UiState.Error -> ErrorRetryCard(operationsState.message, onRetry)
            is UiState.Success -> {
                val snap = operationsState.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (selectedTab) {
                        0 -> {
                            if (snap.verifications.isEmpty()) {
                                item {
                                    StateIllustrationCard(
                                        drawableRes = R.drawable.img_partner_onboarding,
                                        title = stringResource(R.string.state_empty_ops_title),
                                        body = stringResource(R.string.state_empty_ops_body),
                                    )
                                }
                            } else {
                                items(snap.verifications, key = { it.partnerId }) { v ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                                        border = BorderStroke(1.dp, BorderHairline),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(text = "Partner: ${v.partnerId.take(8)}… (${v.idRoute})", style = MaterialTheme.typography.titleMedium)
                                            Text(text = "Status: ${v.status}", color = MintPrimary)
                                            v.opaqueProviderRef?.let {
                                                Text(text = "Provider Ref: $it", style = MaterialTheme.typography.labelMedium, color = InkMuted)
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Button(
                                                    onClick = { onAction("approve_partner", v.partnerId, "KYC & bank verified", null) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                ) {
                                                    Text(stringResource(R.string.ops_approve))
                                                }
                                                OutlinedButton(
                                                    onClick = { onAction("reject_partner", v.partnerId, "ID photo unclear", null) },
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                ) {
                                                    Text(stringResource(R.string.ops_reject))
                                                }
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                OutlinedButton(
                                                    onClick = { onAction("suspend_partner", v.partnerId, "Policy hold", true) },
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                ) {
                                                    Text(stringResource(R.string.ops_suspend), color = StatusDanger)
                                                }
                                                OutlinedButton(
                                                    onClick = { onAction("reinstate_partner", v.partnerId, "Reviewed & reinstated", false) },
                                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                                ) {
                                                    Text(stringResource(R.string.ops_reinstate))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        1 -> {
                            item {
                                OutlinedTextField(
                                    value = bookingTokenQuery,
                                    onValueChange = { bookingTokenQuery = it },
                                    label = { Text("Lookup by booking token (e.g. NS-XXXX-YYYY)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ops_booking_token_search"),
                                )
                            }
                            val matched = if (bookingTokenQuery.isBlank()) snap.bookings
                            else snap.bookings.filter {
                                it.displayToken.contains(bookingTokenQuery.trim(), ignoreCase = true) ||
                                    it.bookingCode.contains(bookingTokenQuery.trim(), ignoreCase = true)
                            }
                            if (matched.isEmpty()) {
                                item {
                                    StateIllustrationCard(
                                        drawableRes = R.drawable.img_empty_bookings,
                                        title = stringResource(R.string.state_empty_bookings_title),
                                        body = stringResource(R.string.state_empty_ops_body),
                                    )
                                }
                            } else {
                                items(matched, key = { it.id }) { b ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                                        border = BorderStroke(1.dp, BorderHairline),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(text = b.displayToken, style = MaterialTheme.typography.titleMedium)
                                                BookingStatusPill(b.status)
                                            }
                                            Text(text = DateTimeUtil.formatUtcAsIst(b.scheduledStartUtc), style = MaterialTheme.typography.bodyMedium, color = MintPrimary)
                                            Text(text = "Total: ${MoneyFormatter.formatPaise(b.quotedPricePaise)} • Quote v${b.quoteVersion}", style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                            }
                        }
                        2 -> {
                            if (snap.disputes.isEmpty() && snap.reports.isEmpty()) {
                                item {
                                    StateIllustrationCard(
                                        drawableRes = R.drawable.img_empty_bookings,
                                        title = stringResource(R.string.state_empty_ops_title),
                                        body = stringResource(R.string.state_empty_ops_body),
                                    )
                                }
                            } else {
                                items(snap.disputes, key = { it.id }) { d ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                                        border = BorderStroke(1.dp, BorderHairline),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text(text = "Dispute: ${d.reason}", style = MaterialTheme.typography.titleMedium)
                                            Text(text = d.description, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                            Text(text = "Status: ${d.status}", color = SevaOrange)
                                            if (d.status != "resolved") {
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Button(
                                                    onClick = { onAction("resolve_dispute", d.id, "Resolved by Shirpur Ops", null) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                                                    modifier = Modifier.heightIn(min = 48.dp),
                                                ) {
                                                    Text(stringResource(R.string.ops_resolve_dispute))
                                                }
                                            }
                                        }
                                    }
                                }
                                items(snap.reports, key = { it.id }) { rep ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                                        border = BorderStroke(1.dp, BorderHairline),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text(text = "Reported ${rep.targetType}: ${rep.reason}", style = MaterialTheme.typography.titleMedium)
                                            Text(text = rep.details, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                            Text(text = "Moderation status: ${rep.status}", color = StatusDanger)
                                        }
                                    }
                                }
                            }
                        }
                        3 -> {
                            if (snap.payoutAccounts.isEmpty()) {
                                item {
                                    StateIllustrationCard(
                                        drawableRes = R.drawable.img_offline_shield,
                                        title = "Finance & Payout Queue Clear",
                                        body = "No pending partner bank exceptions, refunds, or failed settlements in Shirpur.",
                                    )
                                }
                            } else {
                                items(snap.payoutAccounts, key = { it.id.ifBlank { it.partnerId } }) { p ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                                        border = BorderStroke(1.dp, BorderHairline),
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text("Partner ${p.partnerId.take(8)}… • ${p.maskedAccountLabel}", style = MaterialTheme.typography.titleMedium)
                                            Text("Status: ${p.status} • Paused: ${p.payoutsPaused}", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                        }
                                    }
                                }
                            }
                        }
                        4 -> {
                            item {
                                Surface(
                                    color = MintSoftSurface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("Marketplace Pricing & Launch Flags", style = MaterialTheme.typography.titleMedium, color = OnMintContainer)
                                        Text("Default commission: 8.00% (800 bps) • Snapshotted per booking", style = MaterialTheme.typography.bodyMedium)
                                        Text("Premium listings: Disabled for launch • Subscriptions: Disabled (billing review pending)", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                    }
                                }
                            }
                            items(snap.localities, key = { it.id }) { loc ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                                    border = BorderStroke(1.dp, BorderHairline),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column {
                                            Text(text = loc.label(language), style = MaterialTheme.typography.titleMedium)
                                            Text(text = loc.pincode, style = MaterialTheme.typography.labelMedium, color = InkMuted)
                                        }
                                        Switch(
                                            checked = loc.isServiceable,
                                            onCheckedChange = { enabled ->
                                                onAction("toggle_locality_serviceability", loc.id, null, enabled)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        else -> {
                            if (snap.auditEvents.isEmpty()) {
                                item {
                                    StateIllustrationCard(
                                        drawableRes = R.drawable.img_offline_shield,
                                        title = stringResource(R.string.state_empty_ops_title),
                                        body = stringResource(R.string.state_empty_ops_body),
                                    )
                                }
                            } else {
                                items(snap.auditEvents, key = { it.id }) { ev ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                                        border = BorderStroke(1.dp, BorderHairline),
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(text = ev.action, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "${ev.actorRole} • ${ev.targetTable} • ${DateTimeUtil.formatUtcAsIst(ev.createdAt)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = InkSecondary,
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
}
