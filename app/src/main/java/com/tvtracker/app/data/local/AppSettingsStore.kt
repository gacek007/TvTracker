package com.tvtracker.app.data.local

import android.content.Context
import com.tvtracker.app.domain.ShowCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val showDeleteLastSeasonTestButton: Boolean = true,
    val notificationCategories: Set<ShowCategory> = DEFAULT_NOTIFICATION_CATEGORIES
) {
    companion object {
        val DEFAULT_NOTIFICATION_CATEGORIES: Set<ShowCategory> = setOf(
            ShowCategory.WATCHING,
            ShowCategory.UP_TO_DATE,
            ShowCategory.TO_WATCH,
            ShowCategory.COMPLETED
        )
    }
}

interface AppSettingsStore {
    val settings: Flow<AppSettings>
    fun setShowDeleteLastSeasonTestButton(enabled: Boolean)
    fun setNotificationCategoryEnabled(category: ShowCategory, enabled: Boolean)
    fun restoreSettings(newSettings: AppSettings)
}

class SharedPrefsSettingsStore(context: Context) : AppSettingsStore {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(readSettings())

    override val settings: Flow<AppSettings> = _settings.asStateFlow()

    override fun setShowDeleteLastSeasonTestButton(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_DELETE_LAST_SEASON_TEST, enabled).apply()
        _settings.value = _settings.value.copy(showDeleteLastSeasonTestButton = enabled)
    }

    override fun setNotificationCategoryEnabled(category: ShowCategory, enabled: Boolean) {
        prefs.edit().putBoolean(notificationKey(category), enabled).apply()
        val updated = if (enabled) {
            _settings.value.notificationCategories + category
        } else {
            _settings.value.notificationCategories - category
        }
        _settings.value = _settings.value.copy(notificationCategories = updated)
    }

    override fun restoreSettings(newSettings: AppSettings) {
        val editor = prefs.edit()
            .putBoolean(KEY_SHOW_DELETE_LAST_SEASON_TEST, newSettings.showDeleteLastSeasonTestButton)
        ShowCategory.entries.forEach { category ->
            editor.putBoolean(notificationKey(category), category in newSettings.notificationCategories)
        }
        editor.apply()
        _settings.value = newSettings
    }

    private fun readSettings(): AppSettings {
        val categories = ShowCategory.entries.filter { category ->
            prefs.getBoolean(
                notificationKey(category),
                category in AppSettings.DEFAULT_NOTIFICATION_CATEGORIES
            )
        }.toSet()
        return AppSettings(
            showDeleteLastSeasonTestButton = prefs.getBoolean(
                KEY_SHOW_DELETE_LAST_SEASON_TEST,
                true
            ),
            notificationCategories = categories
        )
    }

    private fun notificationKey(category: ShowCategory): String =
        "$KEY_NOTIFICATION_CATEGORY_PREFIX${category.name}"

    companion object {
        private const val PREFS_NAME = "tv_tracker_settings"
        private const val KEY_SHOW_DELETE_LAST_SEASON_TEST = "show_delete_last_season_test"
        private const val KEY_NOTIFICATION_CATEGORY_PREFIX = "notify_category_"
    }
}

class InMemorySettingsStore(
    initial: AppSettings = AppSettings()
) : AppSettingsStore {
    private val _settings = MutableStateFlow(initial)
    override val settings: Flow<AppSettings> = _settings.asStateFlow()

    override fun setShowDeleteLastSeasonTestButton(enabled: Boolean) {
        _settings.value = _settings.value.copy(showDeleteLastSeasonTestButton = enabled)
    }

    override fun setNotificationCategoryEnabled(category: ShowCategory, enabled: Boolean) {
        val updated = if (enabled) {
            _settings.value.notificationCategories + category
        } else {
            _settings.value.notificationCategories - category
        }
        _settings.value = _settings.value.copy(notificationCategories = updated)
    }

    override fun restoreSettings(newSettings: AppSettings) {
        _settings.value = newSettings
    }
}
