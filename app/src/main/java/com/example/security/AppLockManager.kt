package com.example.security

import android.content.Context
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

enum class AppLockType(val labelUz: String) {
    NONE("O'chirilgan"),
    PIN("4 xonali PIN kod"),
    PASSWORD("Parol")
}

data class AppLockState(
    val lockType: AppLockType = AppLockType.NONE,
    val faceEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val failedAttempts: Int = 0,
    val lockoutUntilMs: Long = 0L
) {
    val isLockEnabled: Boolean get() = lockType != AppLockType.NONE
}

/**
 * Local app-lock manager using salted PBKDF2-HMAC-SHA256 hashing and constant-time verification.
 * Plaintext PINs or passwords are never written to disk.
 */
class AppLockManager(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(loadState())
    val state: StateFlow<AppLockState> = _state.asStateFlow()

    private fun loadState(): AppLockState {
        val typeName = prefs.getString(KEY_TYPE, AppLockType.NONE.name)
        val hasHash = !prefs.getString(KEY_HASH, null).isNullOrBlank() &&
            !prefs.getString(KEY_SALT, null).isNullOrBlank()
        val parsedType = AppLockType.entries.find { it.name == typeName } ?: AppLockType.NONE
        val effectiveType = if (hasHash) parsedType else AppLockType.NONE
        return AppLockState(
            lockType = effectiveType,
            faceEnabled = effectiveType != AppLockType.NONE && prefs.getBoolean(KEY_FACE_ENABLED, false),
            biometricEnabled = effectiveType != AppLockType.NONE && prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false),
            failedAttempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0),
            lockoutUntilMs = prefs.getLong(KEY_LOCKOUT_UNTIL, 0L)
        )
    }

    fun setPin(pin: String): Boolean {
        val clean = pin.trim()
        if (clean.length != 4 || !clean.all { it.isDigit() }) return false
        saveSecret(AppLockType.PIN, clean)
        return true
    }

    fun setPassword(password: String): Boolean {
        val clean = password.trim()
        if (clean.length < 4 || clean.length > 64) return false
        saveSecret(AppLockType.PASSWORD, clean)
        return true
    }

    private fun saveSecret(type: AppLockType, secret: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashPbkdf2(secret, salt)
        prefs.edit()
            .putString(KEY_TYPE, type.name)
            .putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
        _state.value = loadState()
    }

    fun verifySecret(candidate: String): Boolean {
        val now = System.currentTimeMillis()
        if (now < _state.value.lockoutUntilMs) return false

        val saltB64 = prefs.getString(KEY_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_HASH, null) ?: return false
        val salt = try {
            Base64.decode(saltB64, Base64.NO_WRAP)
        } catch (_: Exception) {
            return false
        }
        val expected = try {
            Base64.decode(hashB64, Base64.NO_WRAP)
        } catch (_: Exception) {
            return false
        }
        val actual = hashPbkdf2(candidate.trim(), salt)
        val matched = MessageDigest.isEqual(expected, actual)

        if (matched) {
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, 0)
                .putLong(KEY_LOCKOUT_UNTIL, 0L)
                .apply()
        } else {
            val fails = _state.value.failedAttempts + 1
            val lockout = if (fails >= MAX_FAILED_BEFORE_LOCKOUT) now + LOCKOUT_DURATION_MS else 0L
            prefs.edit()
                .putInt(KEY_FAILED_ATTEMPTS, if (fails >= MAX_FAILED_BEFORE_LOCKOUT) 0 else fails)
                .putLong(KEY_LOCKOUT_UNTIL, lockout)
                .apply()
        }
        _state.value = loadState()
        return matched
    }

    fun setFaceEnabled(enabled: Boolean): Boolean {
        if (enabled && !_state.value.isLockEnabled) return false
        prefs.edit().putBoolean(KEY_FACE_ENABLED, enabled).apply()
        _state.value = loadState()
        return true
    }

    fun setBiometricEnabled(enabled: Boolean): Boolean {
        if (enabled && !_state.value.isLockEnabled) return false
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
        _state.value = loadState()
        return true
    }

    fun disableLock() {
        prefs.edit()
            .putString(KEY_TYPE, AppLockType.NONE.name)
            .remove(KEY_SALT)
            .remove(KEY_HASH)
            .putBoolean(KEY_FACE_ENABLED, false)
            .putBoolean(KEY_BIOMETRIC_ENABLED, false)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0L)
            .apply()
        _state.value = loadState()
    }

    fun remainingLockoutSeconds(): Int {
        val diff = _state.value.lockoutUntilMs - System.currentTimeMillis()
        return if (diff > 0L) ((diff + 999L) / 1000L).toInt() else 0
    }

    private fun hashPbkdf2(secret: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, HASH_KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    companion object {
        private const val PREFS_NAME = "alder_app_lock_secure"
        private const val KEY_TYPE = "lock_type"
        private const val KEY_SALT = "secret_salt"
        private const val KEY_HASH = "secret_hash"
        private const val KEY_FACE_ENABLED = "face_enabled"
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until_ms"

        private const val PBKDF2_ITERATIONS = 100_000
        private const val HASH_KEY_BITS = 256
        private const val MAX_FAILED_BEFORE_LOCKOUT = 5
        private const val LOCKOUT_DURATION_MS = 30_000L

        fun canUseBiometric(context: Context): Boolean {
            val manager = BiometricManager.from(context)
            val result = manager.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            return result == BiometricManager.BIOMETRIC_SUCCESS
        }

        fun showBiometricPrompt(
            activity: FragmentActivity,
            title: String,
            subtitle: String,
            negativeButtonText: String = "PIN / Parol ishlatish",
            onSuccess: () -> Unit,
            onError: (String) -> Unit
        ) {
            val executor = ContextCompat.getMainExecutor(activity)
            val callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onError("Barmoq izi tanilmadi. Qayta urinib ko'ring.")
                }
            }
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(negativeButtonText)
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK
                )
                .build()
            BiometricPrompt(activity, executor, callback).authenticate(promptInfo)
        }
    }
}
