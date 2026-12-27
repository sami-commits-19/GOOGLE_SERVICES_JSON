package com.example.ui.theme

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): AppThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(AppThemeMode.fromKey(prefs.getString(KEY_THEME_MODE, null)))
    val themeMode: StateFlow<AppThemeMode> = _themeMode.asStateFlow()

    private val _isPrivateAccount = MutableStateFlow(prefs.getBoolean(KEY_PRIVATE_ACCOUNT, false))
    val isPrivateAccount: StateFlow<Boolean> = _isPrivateAccount.asStateFlow()

    private val _showActivityStatus = MutableStateFlow(prefs.getBoolean(KEY_SHOW_ACTIVITY, true))
    val showActivityStatus: StateFlow<Boolean> = _showActivityStatus.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.key).apply()
        _themeMode.value = mode
    }

    fun setPrivateAccount(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_PRIVATE_ACCOUNT, enabled).apply()
        _isPrivateAccount.value = enabled
    }

    fun setShowActivityStatus(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_ACTIVITY, enabled).apply()
        _showActivityStatus.value = enabled
    }

    companion object {
        private const val PREFS_NAME = "social_world_app_prefs"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_PRIVATE_ACCOUNT = "private_account"
        private const val KEY_SHOW_ACTIVITY = "show_activity_status"
    }
}
