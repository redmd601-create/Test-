package com.example.ui.screens

import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.config.AppConfig
import com.example.i18n.AppStrings
import com.example.ui.components.AppLogoView
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.NeonLogoGlowAura
import com.example.ui.components.SakuraPetalOverlay
import com.example.ui.theme.BrandGradientBrush
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GalaxyBorder
import com.example.ui.theme.GalaxySurface
import com.example.ui.theme.GalaxySurfaceVariant
import com.example.ui.theme.LavenderMuted
import com.example.ui.theme.MidnightBackdropBrush
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.SakuraPink
import com.example.ui.theme.StarlightWhite

@Composable
fun AuthScreen(
    initialTab: Int = 0, // 0 = Login, 1 = Sign Up
    isLoading: Boolean,
    strings: AppStrings,
    petalCount: Int = 18,
    onBack: () -> Unit,
    onSignIn: (email: String, password: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onSignUp: (name: String, email: String, password: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onSendReset: (email: String, onDone: (Boolean, String) -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab) }
    var isAnyFieldFocused by remember { mutableStateOf(false) }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    val isTypingActive = imeBottom > 0 || isAnyFieldFocused

    var showForgotDialog by remember { mutableStateOf(false) }
    var prefillResetEmail by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBackdropBrush)
    ) {
        // Restore falling sakura petals + neon aura, paused automatically while typing/IME open
        SakuraPetalOverlay(
            petalCount = petalCount,
            paused = isTypingActive
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("auth_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = StarlightWhite)
                }
            }

            Box(contentAlignment = Alignment.Center) {
                NeonLogoGlowAura(size = 136.dp, pulse = !isTypingActive)
                AppLogoView(size = 86.dp, cornerRadius = 22.dp)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = AppConfig.APP_NAME,
                style = MaterialTheme.typography.headlineMedium,
                color = StarlightWhite,
                textAlign = TextAlign.Center
            )
            Text(
                text = strings.authSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = LavenderMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 18.dp)
            )

            AuthSegmentedTabs(
                loginLabel = strings.login,
                signUpLabel = strings.signUp,
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it }
            )

            Spacer(Modifier.height(16.dp))

            // Isolated form state so typing never recomposes the header, aura, or backdrop
            AuthFormCard(
                selectedTab = selectedTab,
                isLoading = isLoading,
                strings = strings,
                onFocusChange = { focused -> isAnyFieldFocused = focused },
                onForgotPassword = { currentEmail ->
                    prefillResetEmail = currentEmail
                    showForgotDialog = true
                },
                onBack = onBack,
                onSignIn = onSignIn,
                onSignUp = onSignUp
            )
        }
    }

    if (showForgotDialog) {
        ForgotPasswordDialog(
            initialEmail = prefillResetEmail,
            strings = strings,
            onSendReset = onSendReset,
            onDismiss = { showForgotDialog = false }
        )
    }
}

@Composable
private fun AuthSegmentedTabs(
    loginLabel: String,
    signUpLabel: String,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            val tabShape = remember { RoundedCornerShape(12.dp) }
            listOf(loginLabel, signUpLabel).forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(tabShape)
                        .then(
                            if (active) Modifier.background(BrandGradientBrush)
                            else Modifier.background(Color.Transparent)
                        )
                        .clickable { onSelectTab(idx) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) StarlightWhite else LavenderMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthFormCard(
    selectedTab: Int,
    isLoading: Boolean,
    strings: AppStrings,
    onFocusChange: (Boolean) -> Unit,
    onForgotPassword: (String) -> Unit,
    onBack: () -> Unit,
    onSignIn: (email: String, password: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onSignUp: (name: String, email: String, password: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirmPassword by rememberSaveable { mutableStateOf("") }
    var errorMsg by remember(selectedTab) { mutableStateOf<String?>(null) }

    val fieldColors = rememberAuthFieldColors()

    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 20.dp) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (selectedTab == 0) strings.welcomeBack else strings.createAccount,
                style = MaterialTheme.typography.titleLarge,
                color = StarlightWhite
            )

            if (selectedTab == 1) {
                AuthTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = strings.fullName,
                    icon = Icons.Filled.Person,
                    keyboardType = KeyboardType.Text,
                    colors = fieldColors,
                    onFocusChange = onFocusChange,
                    testTag = "auth_name_input"
                )
            }

            AuthTextField(
                value = email,
                onValueChange = { email = it },
                label = strings.email,
                icon = Icons.Filled.Email,
                keyboardType = KeyboardType.Email,
                colors = fieldColors,
                onFocusChange = onFocusChange,
                testTag = "auth_email_input"
            )

            AuthPasswordField(
                value = password,
                onValueChange = { password = it },
                label = strings.password,
                colors = fieldColors,
                onFocusChange = onFocusChange,
                testTag = "auth_password_input"
            )

            if (selectedTab == 1) {
                AuthPasswordField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = strings.confirmPassword,
                    colors = fieldColors,
                    onFocusChange = onFocusChange,
                    testTag = "auth_confirm_password_input"
                )
            }

            if (selectedTab == 0) {
                TextButton(
                    onClick = { onForgotPassword(email) },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(strings.forgotPassword, color = SakuraPink)
                }
            }

            errorMsg?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CrimsonError.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrimsonError,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            GradientButton(
                text = if (isLoading) strings.loading else if (selectedTab == 0) strings.login else strings.signUp,
                enabled = !isLoading,
                onClick = {
                    errorMsg = null
                    val cleanEmail = email.trim()
                    if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
                        errorMsg = "Please enter a valid email address."
                        return@GradientButton
                    }
                    if (password.length < 6) {
                        errorMsg = "Password must be at least 6 characters."
                        return@GradientButton
                    }
                    if (selectedTab == 0) {
                        onSignIn(cleanEmail, password, onBack) { err -> errorMsg = err }
                    } else {
                        if (name.trim().length < 2) {
                            errorMsg = "Please enter your name."
                            return@GradientButton
                        }
                        if (password != confirmPassword) {
                            errorMsg = "Passwords do not match."
                            return@GradientButton
                        }
                        onSignUp(name.trim(), cleanEmail, password, onBack) { err -> errorMsg = err }
                    }
                },
                leadingIcon = if (isLoading) {
                    { CircularProgressIndicator(color = StarlightWhite, modifier = Modifier.size(18.dp), strokeWidth = 2.dp) }
                } else null,
                testTag = "auth_submit_button",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private val AuthFieldShape = RoundedCornerShape(14.dp)

@Composable
private fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    keyboardType: KeyboardType,
    colors: TextFieldColors,
    onFocusChange: (Boolean) -> Unit,
    testTag: String
) {
    val keyboardOpts = remember(keyboardType) { KeyboardOptions(keyboardType = keyboardType) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = SakuraPink) },
        keyboardOptions = keyboardOpts,
        singleLine = true,
        colors = colors,
        shape = AuthFieldShape,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { onFocusChange(it.isFocused) }
            .testTag(testTag)
    )
}

@Composable
private fun AuthPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    colors: TextFieldColors,
    onFocusChange: (Boolean) -> Unit,
    testTag: String
) {
    var visible by remember { mutableStateOf(false) }
    val keyboardOpts = remember { KeyboardOptions(keyboardType = KeyboardType.Password) }
    val passwordTransform = remember { PasswordVisualTransformation() }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = SakuraPink) },
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = "Toggle password",
                    tint = LavenderMuted
                )
            }
        },
        visualTransformation = if (visible) VisualTransformation.None else passwordTransform,
        keyboardOptions = keyboardOpts,
        singleLine = true,
        colors = colors,
        shape = AuthFieldShape,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { onFocusChange(it.isFocused) }
            .testTag(testTag)
    )
}

@Composable
private fun ForgotPasswordDialog(
    initialEmail: String,
    strings: AppStrings,
    onSendReset: (email: String, onDone: (Boolean, String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var resetEmail by remember(initialEmail) { mutableStateOf(initialEmail) }
    var resetStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val fieldColors = rememberAuthFieldColors()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GalaxySurface,
        title = { Text(strings.forgotPassword, color = StarlightWhite) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = resetEmail,
                    onValueChange = { resetEmail = it },
                    label = { Text(strings.email) },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                resetStatus?.let { (ok, msg) ->
                    Text(
                        text = msg,
                        color = if (ok) EmeraldSuccess else CrimsonError,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSendReset(resetEmail) { ok, msg ->
                        resetStatus = ok to msg
                    }
                }
            ) {
                Text(strings.ok, color = NeonMagenta)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = LavenderMuted)
            }
        }
    )
}

@Composable
private fun rememberAuthFieldColors(): TextFieldColors {
    val focusedBg = remember { GalaxySurfaceVariant.copy(alpha = 0.45f) }
    val unfocusedBg = remember { GalaxySurfaceVariant.copy(alpha = 0.25f) }
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = focusedBg,
        unfocusedContainerColor = unfocusedBg,
        focusedBorderColor = NeonMagenta,
        unfocusedBorderColor = GalaxyBorder,
        focusedTextColor = StarlightWhite,
        unfocusedTextColor = StarlightWhite,
        focusedLabelColor = SakuraPink,
        unfocusedLabelColor = LavenderMuted,
        cursorColor = NeonMagenta
    )
}
