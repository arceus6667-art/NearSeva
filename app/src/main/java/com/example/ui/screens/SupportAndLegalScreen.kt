package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.SessionContext
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SoftCanvas
import com.example.ui.theme.StatusDanger

@Composable
fun SupportAndLegalScreen(
    session: SessionContext,
    onBack: () -> Unit,
    onSubmitTicket: (subject: String, details: String) -> Unit,
    onRequestDeletion: () -> Unit,
) {
    var subject by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    var confirmDeleteDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("support_legal_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(
                text = stringResource(R.string.support_legal_title),
                style = MaterialTheme.typography.titleLarge,
                color = InkPrimary,
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = MintPrimary)
                    Text(
                        text = stringResource(R.string.privacy_policy_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                Text(
                    text = "NearSeva collects only the minimum account, Shirpur locality, booking, and consent-verified KYC/bank status data needed to connect customers with independent local partners. Approximate location is optional; full Aadhaar numbers, OTPs, and biometrics are never stored.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
                HorizontalDivider(color = BorderHairline)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Gavel, contentDescription = null, tint = MintPrimary)
                    Text(
                        text = stringResource(R.string.marketplace_terms_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                Text(
                    text = "NearSeva acts as the technology marketplace connector. The selected Partner is the independent provider of the in-person service. Beauty & Wellness offerings are strictly non-medical.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
                HorizontalDivider(color = BorderHairline)
                Text(
                    text = stringResource(R.string.cancellation_policy_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Customer cancellations before Partner acceptance incur ₹0 fee. Cancellations after acceptance, en-route, or arrival carry a ₹49 cancellation fee to compensate Partner travel in Shirpur. Partner-declined or expired holds carry ₹0 customer charge.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = MintPrimary)
                    Text(
                        text = "Shirpur Support & Grievance Desk",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                Text(
                    text = "Hours: 08:00 AM – 09:00 PM IST • Support email: support@nearseva.in • External deletion portal: https://nearseva.in/delete-account",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Subject (e.g. Booking token NS-XXXX-YYYY)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text("Describe your issue (avoid sharing OTPs or ID numbers)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        onSubmitTicket(subject, details)
                        subject = ""
                        details = ""
                    },
                    enabled = subject.trim().length >= 3 && details.trim().length >= 5,
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("submit_support_ticket_button"),
                ) {
                    Text("Send to Shirpur Support")
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = StatusDanger)
                    Text(
                        text = stringResource(R.string.delete_account_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = StatusDanger,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                Text(
                    text = "Requests succeed once active bookings and pending payouts are settled. Tax/invoice and ledger retention policies remain intact per Indian law.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
                OutlinedButton(
                    onClick = { confirmDeleteDialog = true },
                    enabled = session.isAuthenticated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("request_account_deletion_button"),
                ) {
                    Text(
                        text = if (session.isAuthenticated) stringResource(R.string.delete_account_button)
                        else "Sign in to submit in-app deletion request",
                        color = StatusDanger,
                    )
                }
            }
        }
    }

    if (confirmDeleteDialog) {
        AlertDialog(
            onDismissRequest = { confirmDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_account_title)) },
            text = { Text("Are you sure? Active bookings or unsettled payouts will block deletion until resolved.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteDialog = false
                        onRequestDeletion()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                ) {
                    Text(stringResource(R.string.delete_account_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDialog = false }) {
                    Text(stringResource(R.string.back))
                }
            },
        )
    }
}
