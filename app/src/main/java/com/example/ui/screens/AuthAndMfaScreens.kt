package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.ui.components.LanguageSelectorCard
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.MintContainer
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoftSurface
import com.example.ui.theme.OnMintContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SevaOrange
import com.example.ui.theme.SoftCanvas
import com.example.ui.theme.StatusDangerBg

@Composable
fun SignInScreen(
    language: AppLanguage,
    otpSentToPhone: String?,
    authBusy: Boolean,
    authMessage: String?,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSendOtp: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onResetOtpPhone: () -> Unit,
    onEmailSignIn: (String, String) -> Unit,
    onCustomerEmailSignUp: (String, String, String) -> Unit,
    onJoinAsPartnerClick: () -> Unit,
    onBrowseGuestClick: () -> Unit,
    onSupportClick: () -> Unit = {},
) {
    var phoneInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
    var showOtherOptions by remember { mutableStateOf(false) }
    var isCreateAccount by remember { mutableStateOf(false) }
    var fullNameInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.widthIn(max = 560.dp)) {
            Image(
                painter = painterResource(id = R.drawable.img_nearseva_hero),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderHairline),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = stringResource(R.string.sign_in_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = InkPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.sign_in_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    if (!authMessage.isNullOrBlank()) {
                        Surface(
                            color = StatusDangerBg,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = authMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    if (otpSentToPhone == null) {
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it.filter { ch -> ch.isDigit() }.take(10) },
                            label = { Text(stringResource(R.string.phone_label)) },
                            placeholder = { Text(stringResource(R.string.phone_hint)) },
                            leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phone_input"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { onSendOtp(phoneInput) },
                            enabled = !authBusy && phoneInput.length == 10,
                            colors = ButtonDefaults.buttonColors(containerColor = SevaOrange, contentColor = PureWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("send_otp_button"),
                        ) {
                            if (authBusy) CircularProgressIndicator(color = PureWhite, strokeWidth = 2.dp)
                            else Text(stringResource(R.string.send_otp_button))
                        }
                    } else {
                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { otpInput = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text(stringResource(R.string.otp_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_input"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { onVerifyOtp(otpInput) },
                            enabled = !authBusy && otpInput.length == 6,
                            colors = ButtonDefaults.buttonColors(containerColor = SevaOrange, contentColor = PureWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("verify_otp_button"),
                        ) {
                            Text(stringResource(R.string.verify_otp_button))
                        }
                        TextButton(
                            onClick = onResetOtpPhone,
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Text(stringResource(R.string.resend_otp))
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Unbranded "Other sign-in options" for email/password & staff MFA credentials
                    TextButton(
                        onClick = { showOtherOptions = !showOtherOptions },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("other_sign_in_options_toggle"),
                    ) {
                        Text(
                            text = stringResource(R.string.other_sign_in_options),
                            color = MintPrimary,
                        )
                        Icon(
                            imageVector = if (showOtherOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MintPrimary,
                        )
                    }

                    AnimatedVisibility(visible = showOtherOptions) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        ) {
                            if (isCreateAccount) {
                                OutlinedTextField(
                                    value = fullNameInput,
                                    onValueChange = { fullNameInput = it },
                                    label = { Text(stringResource(R.string.full_name_label)) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            OutlinedTextField(
                                value = emailInput,
                                onValueChange = { emailInput = it },
                                label = { Text(stringResource(R.string.email_label)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("email_input"),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = passwordInput,
                                onValueChange = { passwordInput = it },
                                label = { Text(stringResource(R.string.password_label)) },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("password_input"),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    if (isCreateAccount) {
                                        onCustomerEmailSignUp(emailInput, passwordInput, fullNameInput)
                                    } else {
                                        onEmailSignIn(emailInput, passwordInput)
                                    }
                                },
                                enabled = !authBusy && emailInput.isNotBlank() && passwordInput.length >= 6,
                                colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = PureWhite),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("email_auth_submit_button"),
                            ) {
                                Text(
                                    if (isCreateAccount) stringResource(R.string.email_sign_up_button)
                                    else stringResource(R.string.email_sign_in_button),
                                )
                            }
                            TextButton(
                                onClick = { isCreateAccount = !isCreateAccount },
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                            ) {
                                Text(
                                    if (isCreateAccount) stringResource(R.string.email_sign_in_button)
                                    else stringResource(R.string.email_sign_up_button),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Explicitly required: "Put 'Join as a partner' below the public sign-in form"
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MintSoftSurface),
                border = BorderStroke(1.dp, MintContainer),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Handyman,
                            contentDescription = null,
                            tint = OnMintContainer,
                        )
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
                    OutlinedButton(
                        onClick = onJoinAsPartnerClick,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("join_as_partner_signin_button"),
                    ) {
                        Text(stringResource(R.string.join_as_partner))
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = onBrowseGuestClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("browse_guest_button"),
            ) {
                Text(stringResource(R.string.continue_browsing))
            }

            Spacer(modifier = Modifier.height(14.dp))
            LanguageSelectorCard(currentLanguage = language, onSelectLanguage = onSelectLanguage)
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = onSupportClick,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("signin_support_legal_button"),
            ) {
                Text(stringResource(R.string.support_legal_title))
            }
        }
    }
}

@Composable
fun MfaChallengeScreen(
    authBusy: Boolean,
    authMessage: String?,
    onVerifyMfa: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    var code by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SoftCanvas)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            modifier = Modifier.widthIn(max = 480.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, BorderHairline),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = MintPrimary)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.mfa_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = InkPrimary,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.mfa_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                )
                Spacer(modifier = Modifier.height(14.dp))
                if (!authMessage.isNullOrBlank()) {
                    Text(
                        text = authMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text(stringResource(R.string.mfa_code_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mfa_code_input"),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { onVerifyMfa(code) },
                    enabled = !authBusy && code.length == 6,
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = PureWhite),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("mfa_verify_button"),
                ) {
                    Text(stringResource(R.string.mfa_verify_button))
                }
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = onSignOut,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                ) {
                    Text(stringResource(R.string.sign_out))
                }
            }
        }
    }
}
