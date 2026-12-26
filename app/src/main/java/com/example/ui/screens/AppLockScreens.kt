package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Pin
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.fragment.app.FragmentActivity
import com.example.security.AppLockManager
import com.example.security.AppLockType
import com.example.ui.components.ClaudeSparkLogo
import com.example.ui.components.FaceScanDialog
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily
import com.example.widget.AlderWidgetContract
import kotlinx.coroutines.delay

/**
 * Full-screen lock gate shown on app open when a 4-digit PIN or password is configured.
 * Supports PIN pad, password input, device fingerprint (BiometricPrompt), and circular face scan.
 */
@Composable
fun AppLockGateScreen(
    lockManager: AppLockManager,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val lockState by lockManager.state.collectAsState()

    var pinEntry by remember { mutableStateOf("") }
    var passwordEntry by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var lockoutSec by remember { mutableIntStateOf(lockManager.remainingLockoutSeconds()) }
    var showFaceUnlock by remember { mutableStateOf(false) }

    LaunchedEffect(lockState.lockoutUntilMs) {
        while (lockManager.remainingLockoutSeconds() > 0) {
            lockoutSec = lockManager.remainingLockoutSeconds()
            delay(500L)
        }
        lockoutSec = 0
    }

    // Automatically launch device fingerprint prompt on arrival if enabled
    LaunchedEffect(lockState.biometricEnabled) {
        if (lockState.biometricEnabled && activity != null && AppLockManager.canUseBiometric(context)) {
            AppLockManager.showBiometricPrompt(
                activity = activity,
                title = "Alder agent qulfini ochish",
                subtitle = "Davom etish uchun barmoq izingizni bosing",
                onSuccess = onUnlocked,
                onError = { msg -> errorMsg = msg }
            )
        }
    }

    fun tryPinSubmit(currentPin: String) {
        if (lockoutSec > 0) return
        if (lockManager.verifySecret(currentPin)) {
            errorMsg = null
            onUnlocked()
        } else {
            pinEntry = ""
            val rem = lockManager.remainingLockoutSeconds()
            errorMsg = if (rem > 0) "Ko'p noto'g'ri urinish. $rem soniya kuting." else "PIN kod noto'g'ri!"
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF061124),
                        Color(0xFF0D2040),
                        Color(0xFF061124)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("app_lock_gate")
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(Color(0xFF2563EB).copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                ClaudeSparkLogo(size = 34.dp, color = Color(0xFF60A5FA))
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Alder agent qulflangan",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = NewsreaderFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = Color.White
            )
            Text(
                text = if (lockState.lockType == AppLockType.PIN) {
                    "4 xonali PIN kodingizni kiriting"
                } else {
                    "Parolingizni kiriting"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF94A3B8)
            )

            Spacer(modifier = Modifier.height(24.dp))

            if (lockState.lockType == AppLockType.PIN) {
                // 4 animated PIN dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) { idx ->
                        val filled = idx < pinEntry.length
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                errorMsg != null && pinEntry.isEmpty() -> Color(0xFFEF4444)
                                filled -> Color(0xFF38BDF8)
                                else -> Color.White.copy(alpha = 0.24f)
                            },
                            animationSpec = tween(160),
                            label = "pin_dot"
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                    }
                }

                if (!errorMsg.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFB923C),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                // Numeric keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("FACE", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(22.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { key ->
                                when (key) {
                                    "FACE" -> {
                                        if (lockState.faceEnabled) {
                                            KeypadIconButton(
                                                icon = Icons.Outlined.Face,
                                                desc = "Yuz orqali ochish",
                                                onClick = { showFaceUnlock = true }
                                            )
                                        } else if (lockState.biometricEnabled && activity != null) {
                                            KeypadIconButton(
                                                icon = Icons.Outlined.Fingerprint,
                                                desc = "Barmoq izi",
                                                onClick = {
                                                    AppLockManager.showBiometricPrompt(
                                                        activity = activity,
                                                        title = "Alder agent qulfini ochish",
                                                        subtitle = "Barmoq izingizni bosing",
                                                        onSuccess = onUnlocked,
                                                        onError = { errorMsg = it }
                                                    )
                                                }
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.size(68.dp))
                                        }
                                    }

                                    "DEL" -> {
                                        KeypadIconButton(
                                            icon = Icons.AutoMirrored.Outlined.Backspace,
                                            desc = "O'chirish",
                                            onClick = {
                                                if (pinEntry.isNotEmpty()) {
                                                    pinEntry = pinEntry.dropLast(1)
                                                    errorMsg = null
                                                }
                                            }
                                        )
                                    }

                                    else -> {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color.White.copy(alpha = 0.08f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                            modifier = Modifier
                                                .size(68.dp)
                                                .clip(CircleShape)
                                                .clickable(enabled = lockoutSec == 0) {
                                                    if (pinEntry.length < 4) {
                                                        errorMsg = null
                                                        val next = pinEntry + key
                                                        pinEntry = next
                                                        if (next.length == 4) {
                                                            tryPinSubmit(next)
                                                        }
                                                    }
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = key,
                                                    style = MaterialTheme.typography.headlineSmall.copy(
                                                        fontWeight = FontWeight.Medium
                                                    ),
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Password input unlock mode
                OutlinedTextField(
                    value = passwordEntry,
                    onValueChange = {
                        passwordEntry = it
                        errorMsg = null
                    },
                    label = { Text("Parol") },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Parolni ko'rsatish",
                                tint = Color(0xFF93C5FD)
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lock_password_input")
                )
                if (!errorMsg.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFB923C)
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (lockoutSec > 0) return@Button
                        if (lockManager.verifySecret(passwordEntry)) {
                            onUnlocked()
                        } else {
                            passwordEntry = ""
                            val rem = lockManager.remainingLockoutSeconds()
                            errorMsg = if (rem > 0) "Ko'p noto'g'ri urinish. $rem soniya kuting." else "Parol noto'g'ri!"
                        }
                    },
                    enabled = passwordEntry.isNotBlank() && lockoutSec == 0,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("lock_password_unlock_button")
                ) {
                    Text("Ochish", fontWeight = FontWeight.SemiBold)
                }
            }

            // Secondary quick unlock buttons (Face + Fingerprint)
            if (lockState.biometricEnabled || lockState.faceEnabled) {
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (lockState.faceEnabled) {
                        OutlinedButton(
                            onClick = { showFaceUnlock = true },
                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.Face, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Yuz bilan", color = Color(0xFFBAE6FD))
                        }
                    }
                    if (lockState.biometricEnabled && activity != null) {
                        OutlinedButton(
                            onClick = {
                                AppLockManager.showBiometricPrompt(
                                    activity = activity,
                                    title = "Alder agent qulfini ochish",
                                    subtitle = "Barmoq izingizni bosing",
                                    onSuccess = onUnlocked,
                                    onError = { errorMsg = it }
                                )
                            },
                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Barmoq izi", color = Color(0xFFBAE6FD))
                        }
                    }
                }
            }
        }
    }

    if (showFaceUnlock) {
        FaceScanDialog(
            isEnrollment = false,
            onSuccess = {
                showFaceUnlock = false
                onUnlocked()
            },
            onDismiss = { showFaceUnlock = false }
        )
    }
}

@Composable
private fun KeypadIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color(0xFF2563EB).copy(alpha = 0.16f),
        modifier = Modifier
            .size(68.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = desc,
                tint = Color(0xFF60A5FA),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Settings dialog for configuring 4-digit PIN, custom password, Face Unlock (circular CameraX scan),
 * and device Fingerprint (BiometricPrompt). Face & Fingerprint strictly require a PIN or Password first.
 */
@Composable
fun AppLockSettingsDialog(
    lockManager: AppLockManager,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val lockState by lockManager.state.collectAsState()
    val ext = KlaudThemeTokens.colors

    var setupMode by remember { mutableStateOf<AppLockType?>(null) }
    var secretInput by remember { mutableStateOf("") }
    var secretConfirm by remember { mutableStateOf("") }
    var setupError by remember { mutableStateOf<String?>(null) }

    var showFaceInfoDialog by remember { mutableStateOf(false) }
    var showFaceEnrollScanner by remember { mutableStateOf(false) }
    var showDisableConfirm by remember { mutableStateOf(false) }
    var disableVerifyInput by remember { mutableStateOf("") }
    var disableError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.borderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .testTag("app_lock_settings_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = ext.blue,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Ilova qulfi va xavfsizlik",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = NewsreaderFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Yopish")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (lockState.isLockEnabled) {
                        ext.success.copy(alpha = if (ext.isDark) 0.16f else 0.10f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (lockState.isLockEnabled) {
                            "Holat: Yoqilgan (${lockState.lockType.labelUz})"
                        } else {
                            "Holat: O'chirilgan — avval PIN kod yoki parol o'rnating."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = if (lockState.isLockEnabled) ext.success else ext.inkMuted,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                // 1. 4-digit PIN setup button
                Surface(
                    onClick = {
                        setupMode = AppLockType.PIN
                        secretInput = ""
                        secretConfirm = ""
                        setupError = null
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = ext.composerBackground,
                    border = BorderStroke(1.dp, if (lockState.lockType == AppLockType.PIN) ext.blue else ext.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lock_set_pin_button")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.Pin, contentDescription = null, tint = ext.blue)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("4 xonali PIN kod", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Faqat 4 ta raqamdan iborat tezkor qulf", style = MaterialTheme.typography.bodySmall, color = ext.inkMuted)
                        }
                    }
                }

                // 2. Custom text + number Password setup button
                Surface(
                    onClick = {
                        setupMode = AppLockType.PASSWORD
                        secretInput = ""
                        secretConfirm = ""
                        setupError = null
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = ext.composerBackground,
                    border = BorderStroke(1.dp, if (lockState.lockType == AppLockType.PASSWORD) ext.blue else ext.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lock_set_password_button")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.Password, contentDescription = null, tint = ext.blue)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Parol qo'yish", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text("Istalgan matn va raqamlardan iborat kuchli parol", style = MaterialTheme.typography.bodySmall, color = ext.inkMuted)
                        }
                    }
                }

                HorizontalDivider(color = ext.borderSubtle)

                // 3. Face Unlock toggle (requires PIN/Password first!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (!lockState.isLockEnabled) {
                                Toast.makeText(context, "Avval 4 xonali PIN kod yoki parol o'rnating!", Toast.LENGTH_SHORT).show()
                            } else if (lockState.faceEnabled) {
                                lockManager.setFaceEnabled(false)
                            } else {
                                showFaceInfoDialog = true
                            }
                        }
                        .padding(vertical = 6.dp)
                        .testTag("lock_face_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Face, contentDescription = null, tint = if (lockState.isLockEnabled) ext.blue else ext.inkMuted)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Yuz orqali ochish", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (lockState.isLockEnabled) "Old kamera dumaloq skaneri orqali" else "Avval PIN kod yoki parol o'rnating",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted
                        )
                    }
                    Switch(
                        checked = lockState.faceEnabled,
                        onCheckedChange = { checked ->
                            if (!lockState.isLockEnabled) {
                                Toast.makeText(context, "Avval 4 xonali PIN kod yoki parol o'rnating!", Toast.LENGTH_SHORT).show()
                            } else if (checked) {
                                showFaceInfoDialog = true
                            } else {
                                lockManager.setFaceEnabled(false)
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = ext.blue)
                    )
                }

                // 4. Fingerprint toggle (requires PIN/Password first + real BiometricPrompt!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .testTag("lock_biometric_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Fingerprint, contentDescription = null, tint = if (lockState.isLockEnabled) ext.blue else ext.inkMuted)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Barmoq izi orqali ochish", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (lockState.isLockEnabled) "Telefondagi barmoq izi datchigi bilan" else "Avval PIN kod yoki parol o'rnating",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted
                        )
                    }
                    Switch(
                        checked = lockState.biometricEnabled,
                        onCheckedChange = { checked ->
                            if (!lockState.isLockEnabled) {
                                Toast.makeText(context, "Avval 4 xonali PIN kod yoki parol o'rnating!", Toast.LENGTH_SHORT).show()
                            } else if (!checked) {
                                lockManager.setBiometricEnabled(false)
                            } else if (!AppLockManager.canUseBiometric(context)) {
                                Toast.makeText(context, "Qurilmada barmoq izi sozlanmagan yoki mavjud emas.", Toast.LENGTH_LONG).show()
                            } else if (activity != null) {
                                AppLockManager.showBiometricPrompt(
                                    activity = activity,
                                    title = "Barmoq izini tasdiqlang",
                                    subtitle = "Alder agent qulfi uchun barmoq izingizni qo'ying",
                                    negativeButtonText = "Bekor qilish",
                                    onSuccess = {
                                        lockManager.setBiometricEnabled(true)
                                        Toast.makeText(context, "Barmoq izi qo'shildi!", Toast.LENGTH_SHORT).show()
                                    },
                                    onError = { msg ->
                                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = ext.blue)
                    )
                }

                if (lockState.isLockEnabled) {
                    HorizontalDivider(color = ext.borderSubtle)
                    OutlinedButton(
                        onClick = {
                            disableVerifyInput = ""
                            disableError = null
                            showDisableConfirm = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lock_disable_button")
                    ) {
                        Text("Qulfni o'chirish", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    // PIN / Password setup dialog
    setupMode?.let { mode ->
        val isPin = mode == AppLockType.PIN
        AlertDialog(
            onDismissRequest = { setupMode = null },
            title = {
                Text(
                    text = if (isPin) "4 xonali PIN kod o'rnatish" else "Parol o'rnatish",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = NewsreaderFontFamily)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = secretInput,
                        onValueChange = { raw ->
                            secretInput = if (isPin) raw.filter { it.isDigit() }.take(4) else raw.take(64)
                            setupError = null
                        },
                        label = { Text(if (isPin) "4 xonali raqam" else "Yangi parol") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = secretConfirm,
                        onValueChange = { raw ->
                            secretConfirm = if (isPin) raw.filter { it.isDigit() }.take(4) else raw.take(64)
                            setupError = null
                        },
                        label = { Text("Qayta kiriting") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!setupError.isNullOrBlank()) {
                        Text(setupError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            isPin && secretInput.length != 4 -> setupError = "Aynan 4 ta raqam kiriting."
                            !isPin && secretInput.length < 4 -> setupError = "Parol kamida 4 belgidan iborat bo'lsin."
                            secretInput != secretConfirm -> setupError = "Kiritilgan qiymatlar mos kelmadi."
                            else -> {
                                val ok = if (isPin) lockManager.setPin(secretInput) else lockManager.setPassword(secretInput)
                                if (ok) {
                                    Toast.makeText(
                                        context,
                                        if (isPin) "PIN kod o'rnatildi!" else "Parol o'rnatildi!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    setupMode = null
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.blue)
                ) {
                    Text("Saqlash")
                }
            },
            dismissButton = {
                TextButton(onClick = { setupMode = null }) { Text("Bekor qilish") }
            }
        )
    }

    // Info dialog before launching the circular front-camera Face scanner
    if (showFaceInfoDialog) {
        AlertDialog(
            onDismissRequest = { showFaceInfoDialog = false },
            title = {
                Text(
                    text = "Yuz orqali ochish",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = NewsreaderFontFamily)
                )
            },
            text = {
                Text(
                    text = "«Tasdiqlash» tugmasini bosgach old kamera dumaloq ko'rinishda ochiladi. Yuzingizni dumaloq ichida ushlab sekin aylantiring — ko'k halqa to'lgach yuz orqali ochish qo'shiladi. Zaxira sifatida PIN kod yoki parolingiz doim ishlaydi.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFaceInfoDialog = false
                        showFaceEnrollScanner = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.blue)
                ) {
                    Text("Tasdiqlash")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFaceInfoDialog = false }) {
                    Text("Bekor qilish")
                }
            }
        )
    }

    if (showFaceEnrollScanner) {
        FaceScanDialog(
            isEnrollment = true,
            onSuccess = {
                lockManager.setFaceEnabled(true)
                showFaceEnrollScanner = false
                Toast.makeText(context, "Yuz orqali ochish qo'shildi!", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showFaceEnrollScanner = false }
        )
    }

    // Disable lock verification dialog
    if (showDisableConfirm) {
        AlertDialog(
            onDismissRequest = { showDisableConfirm = false },
            title = { Text("Qulfni o'chirish") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Qulfni o'chirish uchun hozirgi PIN kod yoki parolni kiriting:", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = disableVerifyInput,
                        onValueChange = {
                            disableVerifyInput = it
                            disableError = null
                        },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (lockState.lockType == AppLockType.PIN) KeyboardType.NumberPassword else KeyboardType.Password
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!disableError.isNullOrBlank()) {
                        Text(disableError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (lockManager.verifySecret(disableVerifyInput)) {
                            lockManager.disableLock()
                            showDisableConfirm = false
                            Toast.makeText(context, "Ilova qulfi o'chirildi", Toast.LENGTH_SHORT).show()
                        } else {
                            disableError = "Noto'g'ri qiymat!"
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("O'chirish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDisableConfirm = false }) { Text("Bekor qilish") }
            }
        )
    }
}

/**
 * Settings dialog showing live previews of BOTH home screen widgets
 * and allowing 1-tap pinning of either or both widgets.
 */
@Composable
fun WidgetSettingsDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = KlaudThemeTokens.colors

    fun pinWidget(isChat: Boolean) {
        val ok = if (isChat) {
            AlderWidgetContract.requestPinChatWidget(context)
        } else {
            AlderWidgetContract.requestPinVoiceWidget(context)
        }
        val msg = if (ok) {
            "Tasdiqlang — vidjet bosh ekranga qo'shiladi!"
        } else {
            "Bosh ekranni bosib turing → Vidjetlar → Alder agent bo'limidan qo'shing."
        }
        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, ext.borderSubtle),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .widthIn(max = 520.dp)
                .testTag("widget_settings_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddToHomeScreen,
                        contentDescription = null,
                        tint = ext.blue,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Bosh ekran vidjetlari",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = NewsreaderFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Outlined.Close, contentDescription = "Yopish")
                    }
                }

                Text(
                    text = "Ikkita vidjetdan istalgan birini yoki ikkalasini ham telefon bosh ekraniga qo'shing:",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkMuted
                )

                // Widget 1 Preview: Quick Chat
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0C1B36),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ClaudeSparkLogo(size = 18.dp, color = Color(0xFF38BDF8))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Alder agent",
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.weight(1f)
                            )
                            Text("Vidjet 1", color = Color(0xFF93C5FD), style = MaterialTheme.typography.labelSmall)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Alder'ga xabar yozing…",
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF2563EB).copy(alpha = 0.32f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    "Yangi chat",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 7.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFEA580C).copy(alpha = 0.32f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    "Rasm yasash",
                                    color = Color(0xFFFED7AA),
                                    style = MaterialTheme.typography.labelSmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
                Button(
                    onClick = { pinWidget(isChat = true) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.blue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_chat_widget_button")
                ) {
                    Text("1. Chat vidjetini qo'shish")
                }

                HorizontalDivider(color = ext.borderSubtle)

                // Widget 2 Preview: Live Voice Mic Toggle
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF0C1B36),
                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF38BDF8))),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Mic, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Text("Alder Live", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text("1 bosishda ovozli gaplashish va o'chirish", color = Color(0xFF93C5FD), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Button(
                    onClick = { pinWidget(isChat = false) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.orange),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_voice_widget_button")
                ) {
                    Text("2. Ovozli vidjetni qo'shish")
                }

                OutlinedButton(
                    onClick = {
                        pinWidget(isChat = true)
                        pinWidget(isChat = false)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_both_widgets_button")
                ) {
                    Text("Ikkalasini ham bosh ekranga qo'shish")
                }
            }
        }
    }
}
