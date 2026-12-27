package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.auth.SecurityPreferences
import com.example.auth.getAccountSecuritySnapshot
import com.example.auth.sendRealEmailVerificationLink
import com.example.auth.sendRealPasswordResetToGmail
import com.example.auth.updateOrLinkAccountPassword
import com.example.ui.theme.AppPreferences
import com.example.ui.theme.AppThemeMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userId: String,
    securityPreferences: SecurityPreferences,
    onBack: () -> Unit,
    onOpenEditProfile: () -> Unit,
    onSignOut: () -> Unit,
    onToast: (String) -> Unit,
    appPreferences: AppPreferences? = null,
    isGuestMode: Boolean = false,
    guestTrialDaysLeft: Int? = null,
    onOpenLogin: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val scope = rememberCoroutineScope()
    val account = remember(userId, isGuestMode) {
        if (isGuestMode) com.example.auth.AccountSecuritySnapshot(null, null, false, false, false, false)
        else getAccountSecuritySnapshot()
    }

    var twoStepEnabled by remember(userId) {
        mutableStateOf(securityPreferences.isTwoStepEnabled(userId))
    }
    val currentThemeMode by (appPreferences?.themeMode?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(AppThemeMode.SYSTEM) })
    val isPrivateAccount by (appPreferences?.isPrivateAccount?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    val showActivityStatus by (appPreferences?.showActivityStatus?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(true) })

    var showSetupPinDialog by remember { mutableStateOf(false) }
    var showUpdatePinDialog by remember { mutableStateOf(false) }
    var showDisablePinDialog by remember { mutableStateOf(false) }
    var showPasswordDialog by remember { mutableStateOf(false) }
    var isSendingEmail by remember { mutableStateOf(false) }

    if (showSetupPinDialog) {
        PinSetupDialog(
            title = stringResource(R.string.two_step_setup_title),
            requireCurrentPin = false,
            onVerifyCurrent = { true },
            onConfirmNewPin = { newPin ->
                if (securityPreferences.enableTwoStep(userId, newPin)) {
                    twoStepEnabled = true
                    showSetupPinDialog = false
                    onToast("2-Step Verification turned ON.")
                }
            },
            onDismiss = { showSetupPinDialog = false }
        )
    }

    if (showUpdatePinDialog) {
        PinSetupDialog(
            title = stringResource(R.string.two_step_update_title),
            requireCurrentPin = true,
            onVerifyCurrent = { current -> securityPreferences.verifyPin(userId, current) },
            onConfirmNewPin = { newPin ->
                if (securityPreferences.updatePin(userId, newPin)) {
                    showUpdatePinDialog = false
                    onToast("2-Step PIN updated successfully.")
                }
            },
            onDismiss = { showUpdatePinDialog = false }
        )
    }

    if (showDisablePinDialog) {
        DisablePinDialog(
            onVerifyCurrent = { current -> securityPreferences.verifyPin(userId, current) },
            onConfirmDisable = {
                securityPreferences.disableTwoStep(userId)
                twoStepEnabled = false
                showDisablePinDialog = false
                onToast("2-Step Verification turned OFF.")
            },
            onDismiss = { showDisablePinDialog = false }
        )
    }

    if (showPasswordDialog) {
        UpdateAccountPasswordDialog(
            initialEmail = account.email.orEmpty(),
            hasPasswordProvider = account.hasPasswordProvider,
            onSubmit = { emailInput, newPassword, onError, onDone ->
                updateOrLinkAccountPassword(
                    email = emailInput,
                    newPassword = newPassword,
                    hasPasswordProvider = account.hasPasswordProvider,
                    scope = scope,
                    onSuccess = { msg ->
                        onDone()
                        showPasswordDialog = false
                        onToast(msg)
                    },
                    onError = onError
                )
            },
            onDismiss = { showPasswordDialog = false }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. User Privacy Section
                item {
                    SectionHeading("User Privacy")
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Private Account",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Only approved followers can see private posts",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = isPrivateAccount,
                                    onCheckedChange = { enabled ->
                                        appPreferences?.setPrivateAccount(enabled)
                                        onToast(if (enabled) "Private account turned ON." else "Account set to Public.")
                                    },
                                    modifier = Modifier.testTag("settings_private_account_switch")
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Visibility,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Activity Status",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Show when you were recently active",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = showActivityStatus,
                                    onCheckedChange = { enabled ->
                                        appPreferences?.setShowActivityStatus(enabled)
                                    },
                                    modifier = Modifier.testTag("settings_activity_status_switch")
                                )
                            }
                        }
                    }
                }

                // 2. Brightness Settings (System / Light / Dark)
                if (appPreferences != null) {
                    item {
                        SectionHeading("Brightness & Theme")
                    }
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BrightnessMedium,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "App Appearance",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                val modes = listOf(
                                    AppThemeMode.SYSTEM to "System",
                                    AppThemeMode.LIGHT to "Light",
                                    AppThemeMode.DARK to "Dark"
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    modes.forEachIndexed { index, (mode, label) ->
                                        SegmentedButton(
                                            selected = currentThemeMode == mode,
                                            onClick = { appPreferences.setThemeMode(mode) },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = index,
                                                count = modes.size
                                            ),
                                            modifier = Modifier.testTag("settings_theme_${mode.key}")
                                        ) {
                                            Text(label)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Personal Information & Verification Section
                item {
                    SectionHeading("Personal Information")
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (!account.email.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Email,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = account.email,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(
                                                if (account.isEmailVerified) R.string.settings_email_verified
                                                else R.string.settings_email_unverified
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (account.isEmailVerified) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.error
                                            }
                                        )
                                    }
                                    Icon(
                                        imageVector = if (account.isEmailVerified) {
                                            Icons.Outlined.CheckCircle
                                        } else {
                                            Icons.Outlined.WarningAmber
                                        },
                                        contentDescription = null,
                                        tint = if (account.isEmailVerified) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                    )
                                }
                                if (!account.isEmailVerified) {
                                    OutlinedButton(
                                        onClick = {
                                            isSendingEmail = true
                                            sendRealEmailVerificationLink(
                                                scope = scope,
                                                onSuccess = { msg ->
                                                    isSendingEmail = false
                                                    onToast(msg)
                                                },
                                                onError = { err ->
                                                    isSendingEmail = false
                                                    onToast(err)
                                                }
                                            )
                                        },
                                        enabled = !isSendingEmail,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("settings_verify_gmail_button")
                                    ) {
                                        if (isSendingEmail) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Outlined.MailOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(stringResource(R.string.settings_send_gmail_verify))
                                        }
                                    }
                                }
                            }

                            if (!account.phoneNumber.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhoneAndroid,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = account.phoneNumber,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = stringResource(R.string.settings_phone_verified),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            if (isGuestMode) {
                                Text(
                                    text = if (guestTrialDaysLeft != null) {
                                        "Guest Mode active ($guestTrialDaysLeft day(s) remaining). Sign in with Google or Phone SMS OTP to sync your profile and unlock online features permanently."
                                    } else {
                                        "Guest Mode active. Sign in with Google or Phone SMS OTP to sync your profile."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onOpenLogin,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_guest_login_cta")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.Login,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Sign In / Create Account")
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.settings_otp_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 2-Step Verification Section
                item {
                    SectionHeading(stringResource(R.string.settings_privacy_section))
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Security,
                                    contentDescription = null,
                                    tint = if (twoStepEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.settings_2sv_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(
                                            if (twoStepEnabled) R.string.settings_2sv_desc_on
                                            else R.string.settings_2sv_desc_off
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = twoStepEnabled,
                                    onCheckedChange = { shouldEnable ->
                                        if (shouldEnable) showSetupPinDialog = true
                                        else showDisablePinDialog = true
                                    },
                                    modifier = Modifier.testTag("settings_2sv_switch")
                                )
                            }

                            if (twoStepEnabled) {
                                OutlinedButton(
                                    onClick = { showUpdatePinDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_change_pin_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Lock,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.settings_change_pin))
                                }
                            }
                        }
                    }
                }

                // Password & Security Section
                item {
                    SectionHeading(stringResource(R.string.settings_password_section))
                }
                item {
                    SettingsActionCard(
                        icon = Icons.Outlined.Key,
                        title = stringResource(R.string.settings_update_password),
                        subtitle = when {
                            isGuestMode -> "Sign in with Google or Phone first to set an account password"
                            account.hasPasswordProvider -> "Change your Firebase account password anytime"
                            else -> "Set an email password for this account"
                        },
                        onClick = {
                            if (isGuestMode) {
                                onOpenLogin()
                            } else {
                                showPasswordDialog = true
                            }
                        },
                        testTag = "settings_update_password_button"
                    )
                }
                if (!account.email.isNullOrBlank()) {
                    item {
                        SettingsActionCard(
                            icon = Icons.Outlined.MailOutline,
                            title = stringResource(R.string.settings_send_reset_link),
                            subtitle = "Email a secure password reset link to ${account.email}",
                            onClick = {
                                if (!isSendingEmail) {
                                    isSendingEmail = true
                                    sendRealPasswordResetToGmail(
                                        email = account.email,
                                        scope = scope,
                                        onSuccess = { msg ->
                                            isSendingEmail = false
                                            onToast(msg)
                                        },
                                        onError = { err ->
                                            isSendingEmail = false
                                            onToast(err)
                                        }
                                    )
                                }
                            },
                            testTag = "settings_reset_link_button"
                        )
                    }
                }

                // Profile Quick Edit Shortcut
                item {
                    SectionHeading(stringResource(R.string.settings_profile_section))
                }
                item {
                    SettingsActionCard(
                        icon = Icons.Outlined.Edit,
                        title = stringResource(R.string.profile_edit),
                        subtitle = stringResource(R.string.settings_edit_profile_desc),
                        onClick = onOpenEditProfile,
                        testTag = "settings_edit_profile_button"
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = if (isGuestMode) onOpenLogin else onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_sign_out_button")
                    ) {
                        Icon(
                            imageVector = if (isGuestMode) Icons.AutoMirrored.Outlined.Login else Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (isGuestMode) "Sign In / Switch Account"
                            else stringResource(R.string.action_sign_out)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PinSetupDialog(
    title: String,
    requireCurrentPin: Boolean,
    onVerifyCurrent: (String) -> Boolean,
    onConfirmNewPin: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (requireCurrentPin) {
                    OutlinedTextField(
                        value = currentPin,
                        onValueChange = {
                            currentPin = it.filter(Char::isDigit).take(SecurityPreferences.PIN_LENGTH)
                            errorMsg = null
                        },
                        label = { Text("Current 6-digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = it.filter(Char::isDigit).take(SecurityPreferences.PIN_LENGTH)
                        errorMsg = null
                    },
                    label = { Text("New 6-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        confirmPin = it.filter(Char::isDigit).take(SecurityPreferences.PIN_LENGTH)
                        errorMsg = null
                    },
                    label = { Text("Confirm 6-digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        requireCurrentPin && !onVerifyCurrent(currentPin) ->
                            errorMsg = "Current PIN is incorrect."
                        !SecurityPreferences.isValidPin(newPin) ->
                            errorMsg = "Enter a 6-digit numeric PIN."
                        newPin != confirmPin ->
                            errorMsg = "PINs do not match."
                        else -> onConfirmNewPin(newPin)
                    }
                }
            ) {
                Text(stringResource(R.string.action_save_changes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun DisablePinDialog(
    onVerifyCurrent: (String) -> Boolean,
    onConfirmDisable: () -> Unit,
    onDismiss: () -> Unit
) {
    var currentPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.two_step_disable_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Enter your current 6-digit PIN to turn off 2-Step Verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = currentPin,
                    onValueChange = {
                        currentPin = it.filter(Char::isDigit).take(SecurityPreferences.PIN_LENGTH)
                        errorMsg = null
                    },
                    label = { Text(stringResource(R.string.two_step_pin_label)) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (onVerifyCurrent(currentPin)) {
                        onConfirmDisable()
                    } else {
                        errorMsg = "Incorrect PIN."
                    }
                }
            ) {
                Text("Turn Off")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun UpdateAccountPasswordDialog(
    initialEmail: String,
    hasPasswordProvider: Boolean,
    onSubmit: (email: String, newPassword: String, onError: (String) -> Unit, onDone: () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var email by remember { mutableStateOf(initialEmail) }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(
                if (hasPasswordProvider) stringResource(R.string.settings_update_password)
                else "Set Account Password"
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!hasPasswordProvider) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMsg = null
                        },
                        label = { Text("Email Address") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        errorMsg = null
                    },
                    label = { Text("New Password (min 6 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        errorMsg = null
                    },
                    label = { Text("Confirm Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isBusy,
                onClick = {
                    when {
                        newPassword.length < 6 ->
                            errorMsg = "Password must be at least 6 characters."
                        newPassword != confirmPassword ->
                            errorMsg = "Passwords do not match."
                        else -> {
                            isBusy = true
                            onSubmit(
                                email,
                                newPassword,
                                { err ->
                                    isBusy = false
                                    errorMsg = err
                                },
                                { isBusy = false }
                            )
                        }
                    }
                }
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(stringResource(R.string.action_save_changes))
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
