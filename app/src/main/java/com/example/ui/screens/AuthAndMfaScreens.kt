package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AppLanguage
import com.example.core.Role
import com.example.ui.components.LanguageSelectorCard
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
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.SurfaceMuted

@Composable
fun GoogleGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val strokeWidth = size.minDimension * 0.20f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Red (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        // Yellow (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        // Green (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        // Blue (right)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -10f,
            sweepAngle = 60f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        // Blue horizontal bar
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width - inset, size.height * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt,
        )
    }
}

@Composable
fun ContinueWithGoogleButton(
    enabled: Boolean,
    loading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, BorderHairline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = PureWhite,
            contentColor = InkPrimary,
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("continue_with_google_button"),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MintPrimary,
            )
            Spacer(modifier = Modifier.width(12.dp))
        } else {
            GoogleGMark()
            Spacer(modifier = Modifier.width(12.dp))
        }
        Text(
            text = stringResource(R.string.continue_with_google),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = InkPrimary,
        )
    }
}

@Composable
fun SignInScreen(
    language: AppLanguage,
    otpSentToPhone: String?,
    authBusy: Boolean,
    authMessage: String?,
    selectedLoginRole: Role = Role.CUSTOMER,
    requireSignIn: Boolean = true,
    onSelectLoginRole: (Role) -> Unit = {},
    onSelectLanguage: (AppLanguage) -> Unit,
    onContinueWithGoogle: () -> Unit = {},
    onSendOtp: (String) -> Unit,
    onVerifyOtp: (String) -> Unit,
    onResetOtpPhone: () -> Unit,
    onResendOtp: () -> Unit = {},
    onEmailSignIn: (String, String) -> Unit,
    onCustomerEmailSignUp: (String, String, String) -> Unit,
    onJoinAsPartnerClick: () -> Unit,
    onBrowseGuestClick: () -> Unit,
    onBackToRoleClick: () -> Unit = onBrowseGuestClick,
    onSupportClick: () -> Unit = {},
    onDemoSignInClick: () -> Unit = {},
) {
    var phoneInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }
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
        Column(
            modifier = Modifier.widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar with Back / Change role action and Shirpur Connect logo
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    IconButton(
                        onClick = if (requireSignIn) onBackToRoleClick else onBrowseGuestClick,
                        modifier = Modifier.testTag("signin_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (requireSignIn) {
                                stringResource(R.string.onboarding_change_role)
                            } else {
                                stringResource(R.string.back)
                            },
                            tint = InkPrimary,
                        )
                    }
                    Image(
                        painter = painterResource(id = R.drawable.shirpur_logo_badge),
                        contentDescription = stringResource(R.string.app_name),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape),
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        color = MintPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    color = MintSoftSurface,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MintContainer),
                ) {
                    Text(
                        text = stringResource(R.string.city_badge_shirpur),
                        style = MaterialTheme.typography.labelMedium,
                        color = OnMintContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            // Sleek Urban Company Obsidian Studio Header
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianDark),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(ObsidianDark, ObsidianElevated),
                            ),
                        )
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = RatingGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "SHIRPUR HOME EXPERTS",
                                style = MaterialTheme.typography.labelMedium,
                                color = PureWhite.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = if (selectedLoginRole == Role.PARTNER) {
                                "Partner Portal • Join & Earn"
                            } else {
                                stringResource(R.string.sign_in_title)
                            },
                            style = MaterialTheme.typography.headlineMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (selectedLoginRole == Role.PARTNER) {
                                "Dedicated Partner workspace for Shirpur technicians & pros. Once registered, your account stays strictly Partner-only."
                            } else {
                                stringResource(R.string.sign_in_subtitle)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite.copy(alpha = 0.78f),
                        )
                    }
                }
            }

            // Pre-Login Role Selector (Decided strictly BEFORE Login)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.role_choose_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = InkPrimary,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val isCustomer = selectedLoginRole == Role.CUSTOMER
                    Surface(
                        color = if (isCustomer) PureWhite else SurfaceMuted,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(if (isCustomer) 2.dp else 1.dp, if (isCustomer) MintPrimary else BorderHairline),
                        shadowElevation = if (isCustomer) 2.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectLoginRole(Role.CUSTOMER) }
                            .minimumInteractiveComponentSize()
                            .testTag("role_select_customer"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                color = if (isCustomer) MintContainer else PureWhite,
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = if (isCustomer) MintPrimary else InkSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.role_customer_label),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                            )
                            Text(
                                text = stringResource(R.string.role_customer_desc),
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary,
                            )
                        }
                    }

                    val isPartner = selectedLoginRole == Role.PARTNER
                    Surface(
                        color = if (isPartner) PureWhite else SurfaceMuted,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(if (isPartner) 2.dp else 1.dp, if (isPartner) MintPrimary else BorderHairline),
                        shadowElevation = if (isPartner) 2.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectLoginRole(Role.PARTNER) }
                            .minimumInteractiveComponentSize()
                            .testTag("role_select_partner"),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                color = if (isPartner) MintContainer else PureWhite,
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Handyman,
                                        contentDescription = null,
                                        tint = if (isPartner) MintPrimary else InkSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.role_partner_label),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                            )
                            Text(
                                text = stringResource(R.string.role_partner_desc),
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary,
                            )
                        }
                    }
                }
            }

            if (!authMessage.isNullOrBlank()) {
                val isPositiveStatus = authMessage.startsWith("OTP sent", ignoreCase = true)
                Surface(
                    color = if (isPositiveStatus) StatusSuccessBg else StatusDangerBg,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = authMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkPrimary,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            // Card 1: Prominent Continue with Google + Mobile OTP
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderHairline),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    ContinueWithGoogleButton(
                        enabled = !authBusy,
                        loading = authBusy,
                        onClick = onContinueWithGoogle,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (selectedLoginRole == Role.PARTNER) {
                            "Sign in with Google to activate your Service Partner account"
                        } else {
                            stringResource(R.string.google_sign_in_hint)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = InkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (requireSignIn) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.onboarding_signin_required_note),
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = BorderHairline)
                        Text(
                            text = stringResource(R.string.or_divider),
                            style = MaterialTheme.typography.labelMedium,
                            color = InkMuted,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = BorderHairline)
                    }
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.phone_sign_in_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    if (otpSentToPhone == null) {
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = { phoneInput = it.filter { ch -> ch.isDigit() }.take(10) },
                            label = { Text(stringResource(R.string.phone_label)) },
                            placeholder = { Text(stringResource(R.string.phone_hint)) },
                            leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("phone_input"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { onSendOtp(phoneInput) },
                            enabled = !authBusy && phoneInput.length == 10,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SevaOrange, contentColor = PureWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("send_otp_button"),
                        ) {
                            if (authBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = PureWhite,
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.send_otp_button),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = otpInput,
                            onValueChange = { otpInput = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text(stringResource(R.string.otp_label)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("otp_input"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { onVerifyOtp(otpInput) },
                            enabled = !authBusy && otpInput.length == 6,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SevaOrange, contentColor = PureWhite),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("verify_otp_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.verify_otp_button),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(
                                onClick = onResendOtp,
                                enabled = !authBusy,
                                modifier = Modifier.testTag("resend_otp_button"),
                            ) {
                                Text("Resend OTP")
                            }
                            TextButton(
                                onClick = onResetOtpPhone,
                                enabled = !authBusy,
                            ) {
                                Text(stringResource(R.string.resend_otp))
                            }
                        }
                    }
                }
            }

            // Card 2: Clear Split-Half Email Form (Sign In vs New User Registration)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderHairline),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = stringResource(R.string.other_sign_in_options),
                        style = MaterialTheme.typography.titleMedium,
                        color = InkPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Two equal halves: Sign In | New User? Register
                    Surface(
                        color = SurfaceMuted,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                color = if (!isCreateAccount) PureWhite else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                border = if (!isCreateAccount) BorderStroke(1.dp, BorderHairline) else null,
                                shadowElevation = if (!isCreateAccount) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { isCreateAccount = false }
                                    .testTag("auth_tab_sign_in"),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                    Text(
                                        text = stringResource(R.string.auth_tab_existing_user),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (!isCreateAccount) FontWeight.Bold else FontWeight.Medium,
                                        color = if (!isCreateAccount) MintPrimary else InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Surface(
                                color = if (isCreateAccount) PureWhite else Color.Transparent,
                                shape = RoundedCornerShape(10.dp),
                                border = if (isCreateAccount) BorderStroke(1.dp, BorderHairline) else null,
                                shadowElevation = if (isCreateAccount) 1.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { isCreateAccount = true }
                                    .testTag("auth_tab_register"),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                    Text(
                                        text = stringResource(R.string.auth_tab_new_user),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isCreateAccount) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isCreateAccount) MintPrimary else InkSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (isCreateAccount) stringResource(R.string.auth_new_user_hint)
                        else stringResource(R.string.auth_existing_user_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    if (isCreateAccount) {
                        OutlinedTextField(
                            value = fullNameInput,
                            onValueChange = { fullNameInput = it },
                            label = { Text(stringResource(R.string.full_name_label)) },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("full_name_input"),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text(stringResource(R.string.email_label)) },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("email_input"),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text(stringResource(R.string.password_label)) },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("password_input"),
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (isCreateAccount) {
                                onCustomerEmailSignUp(emailInput, passwordInput, fullNameInput)
                            } else {
                                onEmailSignIn(emailInput, passwordInput)
                            }
                        },
                        enabled = !authBusy && emailInput.isNotBlank() && passwordInput.length >= 6 &&
                            (!isCreateAccount || fullNameInput.isNotBlank()),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary, contentColor = PureWhite),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("email_auth_submit_button"),
                    ) {
                        Text(
                            text = when {
                                isCreateAccount && selectedLoginRole == Role.PARTNER ->
                                    stringResource(R.string.email_partner_sign_up_button)
                                isCreateAccount -> stringResource(R.string.email_sign_up_button)
                                else -> stringResource(R.string.email_sign_in_button)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (!requireSignIn && selectedLoginRole == Role.CUSTOMER) {
                OutlinedButton(
                    onClick = onBrowseGuestClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("browse_guest_button"),
                ) {
                    Text(
                        text = stringResource(R.string.continue_browsing),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }

            LanguageSelectorCard(currentLanguage = language, onSelectLanguage = onSelectLanguage)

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
