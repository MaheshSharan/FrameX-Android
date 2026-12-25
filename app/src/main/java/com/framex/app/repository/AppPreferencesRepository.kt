package com.framex.app.repository

import com.framex.app.metrics.RecordableMetric
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppPreferencesRepository @Inject constructor(
    private val store: FrameXPreferenceStore
) {
    private val _isOnboardingCompleted = MutableStateFlow(
        store.getBoolean("onboarding_completed", false)
    )
    val isOnboardingCompleted: StateFlow<Boolean> = _isOnboardingCompleted.asStateFlow()

    private val _autoUpdateCheckEnabled = MutableStateFlow(
        store.getBoolean("auto_update_check_enabled", true)
    )
    val autoUpdateCheckEnabled: StateFlow<Boolean> = _autoUpdateCheckEnabled.asStateFlow()

    private val _seasonalEffectsEnabled = MutableStateFlow(
        store.getBoolean("seasonal_effects_enabled", true)
    )
    val seasonalEffectsEnabled: StateFlow<Boolean> = _seasonalEffectsEnabled.asStateFlow()

    // Off by default so a reboot starts from a clean slate; people who want the overlay back opt in.
    private val _startOnBootEnabled = MutableStateFlow(
        store.getBoolean("start_on_boot_enabled", false)
    )
    val startOnBootEnabled: StateFlow<Boolean> = _startOnBootEnabled.asStateFlow()

    private val _wallpaperColorsEnabled = MutableStateFlow(store.getBoolean("theme_wallpaper_colors", false))
    val wallpaperColorsEnabled: StateFlow<Boolean> = _wallpaperColorsEnabled.asStateFlow()

    private val _pureBlackEnabled = MutableStateFlow(store.getBoolean("theme_pure_black", false))
    val pureBlackEnabled: StateFlow<Boolean> = _pureBlackEnabled.asStateFlow()

    private val _thermalHistoryInGaming = MutableStateFlow(store.getBoolean("thermal_history_gaming", true))
    val thermalHistoryInGaming: StateFlow<Boolean> = _thermalHistoryInGaming.asStateFlow()

    // Off by default: it makes the metrics engine read FPS, temperature and battery during a
    // Gaming Mode session, which is work the person should opt into.
    private val _recentSessionsEnabled = MutableStateFlow(
        store.getBoolean("recent_sessions_enabled", false)
    )
    val recentSessionsEnabled: StateFlow<Boolean> = _recentSessionsEnabled.asStateFlow()

    private val _recentSessionMetrics = MutableStateFlow(
        store.getStringSet("recent_session_metrics", RecordableMetric.SESSION_DEFAULT_IDS)
    )
    val recentSessionMetrics: StateFlow<Set<String>> = _recentSessionMetrics.asStateFlow()

    init {
        store.observeKey("app_preferences") { prefs ->
            prefs[booleanPreferencesKey("onboarding_completed")]?.let {
                _isOnboardingCompleted.value = it
            }
            prefs[booleanPreferencesKey("auto_update_check_enabled")]?.let {
                _autoUpdateCheckEnabled.value = it
            }
            prefs[booleanPreferencesKey("seasonal_effects_enabled")]?.let {
                _seasonalEffectsEnabled.value = it
            }
            prefs[stringSetPreferencesKey("recent_session_metrics")]?.let {
                _recentSessionMetrics.value = it
            }
            prefs[booleanPreferencesKey("recent_sessions_enabled")]?.let {
                _recentSessionsEnabled.value = it
            }
            prefs[booleanPreferencesKey("thermal_history_gaming")]?.let { _thermalHistoryInGaming.value = it }
            prefs[booleanPreferencesKey("theme_wallpaper_colors")]?.let { _wallpaperColorsEnabled.value = it }
            prefs[booleanPreferencesKey("theme_pure_black")]?.let { _pureBlackEnabled.value = it }
            prefs[booleanPreferencesKey("start_on_boot_enabled")]?.let {
                _startOnBootEnabled.value = it
            }
        }
    }

    fun setOnboardingCompleted(completed: Boolean) {
        _isOnboardingCompleted.value = completed
        store.putBoolean("onboarding_completed", completed)
    }

    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        _autoUpdateCheckEnabled.value = enabled
        store.putBoolean("auto_update_check_enabled", enabled)
    }

    fun setSeasonalEffectsEnabled(enabled: Boolean) {
        _seasonalEffectsEnabled.value = enabled
        store.putBoolean("seasonal_effects_enabled", enabled)
    }

    fun setRecentSessionsEnabled(enabled: Boolean) {
        _recentSessionsEnabled.value = enabled
        store.putBoolean("recent_sessions_enabled", enabled)
    }

    fun setRecentSessionMetric(metricId: String, enabled: Boolean) {
        val updated = if (enabled) _recentSessionMetrics.value + metricId else _recentSessionMetrics.value - metricId
        _recentSessionMetrics.value = updated
        store.putStringSet("recent_session_metrics", updated)
    }

    fun setThermalHistoryInGaming(enabled: Boolean) {
        _thermalHistoryInGaming.value = enabled
        store.putBoolean("thermal_history_gaming", enabled)
    }

    fun setWallpaperColorsEnabled(enabled: Boolean) {
        _wallpaperColorsEnabled.value = enabled
        store.putBoolean("theme_wallpaper_colors", enabled)
    }

    fun setPureBlackEnabled(enabled: Boolean) {
        _pureBlackEnabled.value = enabled
        store.putBoolean("theme_pure_black", enabled)
    }

    fun setStartOnBootEnabled(enabled: Boolean) {
        _startOnBootEnabled.value = enabled
        store.putBoolean("start_on_boot_enabled", enabled)
    }

    fun isFeatureDiscoveryGloballyDismissed(): Boolean {
        return store.getBoolean("globally_dismissed", default = false)
    }

    fun setFeatureDiscoveryGloballyDismissed(dismissed: Boolean) {
        store.putBoolean("globally_dismissed", dismissed)
    }

    fun isFeatureDiscoveryScreenCompleted(screenIdName: String): Boolean {
        return store.getBoolean("completed_${screenIdName.lowercase()}", default = false)
    }

    fun setFeatureDiscoveryScreenCompleted(screenIdName: String, completed: Boolean) {
        store.putBoolean("completed_${screenIdName.lowercase()}", completed)
    }

    fun getPrivilegeMode(): com.framex.app.privilege.PrivilegeMode {
        return com.framex.app.privilege.PrivilegeMode.fromKey(store.getString("privilege_mode", null))
    }

    fun setPrivilegeMode(mode: com.framex.app.privilege.PrivilegeMode) {
        store.putString("privilege_mode", mode.key)
    }

    /** Suspends until the DataStore has been read; cold start paths must call this first. */
    suspend fun awaitLoaded() = store.awaitLoaded()
}
