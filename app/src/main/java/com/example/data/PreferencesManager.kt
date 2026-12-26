package com.example.data

import android.content.Context
import com.example.ai.AlderModelOption
import com.example.ai.ResponseStyleOption
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val selectedModel: AlderModelOption = AlderModelOption.SPARK,
    val responseStyle: ResponseStyleOption = ResponseStyleOption.NORMAL,
    val extendedThinking: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val customInstructions: String = "",
    val userName: String = ""
)

class PreferencesManager(context: Context) {
    private val prefs = context.getSharedPreferences("alder_prefs", Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(loadPreferences())
    val preferences: StateFlow<AppPreferences> = _preferences.asStateFlow()

    private fun loadPreferences(): AppPreferences {
        val themeName = prefs.getString(KEY_THEME, AppThemeMode.SYSTEM.name)
        val modelId = prefs.getString(KEY_MODEL, AlderModelOption.SPARK.id)
        val styleName = prefs.getString(KEY_STYLE, ResponseStyleOption.NORMAL.name)
        val thinking = prefs.getBoolean(KEY_THINKING, false)
        val notif = prefs.getBoolean(KEY_NOTIF, true)
        val instructions = prefs.getString(KEY_INSTRUCTIONS, "") ?: ""
        val userName = prefs.getString(KEY_USER_NAME, "") ?: ""

        return AppPreferences(
            themeMode = AppThemeMode.entries.find { it.name == themeName } ?: AppThemeMode.SYSTEM,
            selectedModel = AlderModelOption.fromId(modelId),
            responseStyle = ResponseStyleOption.entries.find { it.name == styleName }
                ?: ResponseStyleOption.NORMAL,
            extendedThinking = thinking,
            notificationsEnabled = notif,
            customInstructions = instructions,
            userName = userName
        )
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _preferences.value = _preferences.value.copy(themeMode = mode)
    }

    fun setModel(model: AlderModelOption) {
        prefs.edit().putString(KEY_MODEL, model.id).apply()
        _preferences.value = _preferences.value.copy(selectedModel = model)
    }

    fun setStyle(style: ResponseStyleOption) {
        prefs.edit().putString(KEY_STYLE, style.name).apply()
        _preferences.value = _preferences.value.copy(responseStyle = style)
    }

    fun setExtendedThinking(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_THINKING, enabled).apply()
        _preferences.value = _preferences.value.copy(extendedThinking = enabled)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_NOTIF, enabled).apply()
        _preferences.value = _preferences.value.copy(notificationsEnabled = enabled)
    }

    fun setCustomInstructions(text: String) {
        prefs.edit().putString(KEY_INSTRUCTIONS, text).apply()
        _preferences.value = _preferences.value.copy(customInstructions = text)
    }

    fun setUserName(name: String) {
        prefs.edit().putString(KEY_USER_NAME, name.trim()).apply()
        _preferences.value = _preferences.value.copy(userName = name.trim())
    }

    fun clearAccountCache() {
        prefs.edit()
            .remove(KEY_USER_NAME)
            .remove(KEY_CUSTOM_INSTRUCTIONS_LEGACY)
            .remove(KEY_INSTRUCTIONS)
            .remove(KEY_MODEL)
            .apply()
        _preferences.value = _preferences.value.copy(
            userName = "",
            customInstructions = "",
            selectedModel = AlderModelOption.SPARK
        )
    }

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_MODEL = "selected_model"
        const val KEY_STYLE = "response_style"
        const val KEY_THINKING = "extended_thinking"
        const val KEY_NOTIF = "notifications_enabled"
        const val KEY_INSTRUCTIONS = "custom_instructions"
        const val KEY_CUSTOM_INSTRUCTIONS_LEGACY = "pending_username"
        const val KEY_USER_NAME = "user_name"
    }
}
