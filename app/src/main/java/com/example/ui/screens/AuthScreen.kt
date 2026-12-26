package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.ApkFingerprints
import com.example.auth.onGoogleSignInClicked
import com.example.auth.registerWithEmailPassword
import com.example.auth.sendPasswordReset
import com.example.auth.signInWithEmailPassword
import com.example.ui.components.ClaudeSparkLogo
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val ext = KlaudThemeTokens.colors

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var fingerprintHint by remember { mutableStateOf<ApkFingerprints?>(null) }

    var showEmailForm by remember { mutableStateOf(false) }
    var isRegisterMode by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val previewHero = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_alder_hero_1798219758900)
    } else {
        null
    }

    fun triggerGoogleSignIn() {
        errorMessage = null
        infoMessage = null
        fingerprintHint = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {
                isLoading = false
                fingerprintHint = null
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            onAuthCancelled = { hint ->
                isLoading = false
                errorMessage = hint
            },
            onFingerprintHint = { fp ->
                fingerprintHint = fp
            }
        )
    }

    fun submitEmailAuth() {
        errorMessage = null
        infoMessage = null
        isLoading = true
        if (isRegisterMode) {
            registerWithEmailPassword(
                displayName = displayName,
                username = username,
                email = email,
                password = password,
                confirmPassword = confirmPassword,
                scope = scope,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    errorMessage = msg
                }
            )
        } else {
            signInWithEmailPassword(
                emailOrUsername = email,
                password = password,
                scope = scope,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    errorMessage = msg
                }
            )
        }
    }

    fun triggerPasswordReset() {
        errorMessage = null
        infoMessage = null
        isLoading = true
        sendPasswordReset(
            email = email,
            scope = scope,
            onSuccess = { msg ->
                isLoading = false
                infoMessage = msg
            },
            onError = { msg ->
                isLoading = false
                errorMessage = msg
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Alder agent hero artwork banner with overlaid emblem
            Surface(
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, ext.terracottaBorder),
                shadowElevation = if (ext.isDark) 6.dp else 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = R.drawable.img_alder_hero_1798219758900,
                        contentDescription = "Alder agent tasviri",
                        placeholder = previewHero,
                        error = previewHero,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0x66091326),
                                        Color(0xCC0A162E)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ClaudeSparkLogo(
                            size = 54.dp,
                            color = Color(0xFF38BDF8),
                            accentColor = Color(0xFFFF8747),
                            isAnimating = isLoading,
                            showGlow = true
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Alder agent",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = NewsreaderFontFamily,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = Color.White
                        )
                        Text(
                            text = "Fikrlaringiz uchun ziyrak va ishonchli hamroh",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Feature highlights pill row
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FeatureBadge(Icons.Outlined.AutoAwesome, "6 ta model")
                FeatureBadge(Icons.Outlined.Lock, "Xavfsiz bulut")
                FeatureBadge(Icons.Outlined.NotificationsActive, "Xabarlar")
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ext.composerBackground,
                border = BorderStroke(1.dp, ext.borderSubtle),
                shadowElevation = if (ext.isDark) 4.dp else 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Xush kelibsiz",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = NewsreaderFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Google hisobingiz yoki Email/parol orqali xavfsiz kiring.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    // Primary Google Sign-In button
                    Button(
                        onClick = ::triggerGoogleSignIn,
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading && !showEmailForm) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Hisob ulanmoqda…",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Google orqali kirish",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = ext.borderSubtle)
                        Text(
                            text = "yoki",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkMuted
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = ext.borderSubtle)
                    }

                    OutlinedButton(
                        onClick = {
                            errorMessage = null
                            showEmailForm = !showEmailForm
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, ext.borderStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("toggle_email_auth_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Email,
                            contentDescription = null,
                            tint = ext.blue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (showEmailForm) "Email oynasini yopish" else "Email va parol bilan kirish",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    AnimatedVisibility(
                        visible = showEmailForm,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Sign In / Register mode toggle
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(3.dp)) {
                                    Surface(
                                        onClick = {
                                            isRegisterMode = false
                                            errorMessage = null
                                        },
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (!isRegisterMode) ext.composerBackground else Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Kirish",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (!isRegisterMode) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = if (!isRegisterMode) ext.blue else ext.inkMuted
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = {
                                            isRegisterMode = true
                                            errorMessage = null
                                        },
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (isRegisterMode) ext.composerBackground else Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Ro'yxatdan o'tish",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    fontWeight = if (isRegisterMode) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = if (isRegisterMode) ext.blue else ext.inkMuted
                                            )
                                        }
                                    }
                                }
                            }

                            if (isRegisterMode) {
                                OutlinedTextField(
                                    value = displayName,
                                    onValueChange = { displayName = it },
                                    label = { Text("Ismingiz") },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(19.dp))
                                    },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("email_auth_name_input")
                                )
                                OutlinedTextField(
                                    value = username,
                                    onValueChange = { username = it.trim().removePrefix("@") },
                                    label = { Text("Username (ixtiyoriy)") },
                                    prefix = { Text("@") },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("email_auth_username_input")
                                )
                            }

                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email manzil") },
                                placeholder = { Text("ism@gmail.com") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(19.dp))
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("email_auth_email_input")
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Parol") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(19.dp))
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                            contentDescription = "Parolni ko'rsatish"
                                        )
                                    }
                                },
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = if (isRegisterMode) ImeAction.Next else ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { if (!isRegisterMode && !isLoading) submitEmailAuth() }
                                ),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("email_auth_password_input")
                            )

                            if (isRegisterMode) {
                                OutlinedTextField(
                                    value = confirmPassword,
                                    onValueChange = { confirmPassword = it },
                                    label = { Text("Parolni tasdiqlang") },
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(19.dp))
                                    },
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = { if (!isLoading) submitEmailAuth() }
                                    ),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("email_auth_confirm_input")
                                )
                            } else {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                    TextButton(
                                        onClick = ::triggerPasswordReset,
                                        enabled = !isLoading,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("forgot_password_button")
                                    ) {
                                        Text(
                                            text = "Parolni unutdingizmi?",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.blue
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = ::submitEmailAuth,
                                enabled = !isLoading,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onBackground,
                                    contentColor = MaterialTheme.colorScheme.background
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("email_auth_submit_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.background,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = if (isRegisterMode) "Hisob yaratish" else "Kirish",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = ext.success,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Keyingi safar hisobingiz avtomatik eslab qolinadi",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkMuted
                        )
                    }

                    AnimatedVisibility(
                        visible = infoMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        infoMessage?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ext.success.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = null,
                                        tint = ext.success,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = errorMessage != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        errorMessage?.let { err ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                    fingerprintHint?.let { fp ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = "Ushbu APK imzo kalitlari:",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onBackground
                                                )
                                                Text(
                                                    text = "SHA-1: ${fp.sha1}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "SHA-256: ${fp.sha256}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.padding(top = 4.dp)
                                                ) {
                                                    TextButton(
                                                        onClick = {
                                                            clipboard.setText(AnnotatedString(fp.sha1))
                                                            infoMessage = "SHA-1 nusxalandi"
                                                        },
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("copy_sha1_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.ContentCopy,
                                                            contentDescription = "SHA-1 nusxalash",
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("SHA-1 nusxalash", style = MaterialTheme.typography.labelSmall)
                                                    }
                                                    TextButton(
                                                        onClick = {
                                                            clipboard.setText(AnnotatedString(fp.sha256))
                                                            infoMessage = "SHA-256 nusxalandi"
                                                        },
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("copy_sha256_button")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.ContentCopy,
                                                            contentDescription = "SHA-256 nusxalash",
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text("SHA-256", style = MaterialTheme.typography.labelSmall)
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

            Text(
                text = "Barcha suhbatlar, loyihalar va modellar hisobingiz bilan bulutda xavfsiz sinxronlanadi.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun FeatureBadge(
    icon: ImageVector,
    label: String
) {
    val ext = KlaudThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ext.composerBackground,
        border = BorderStroke(1.dp, ext.borderSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
