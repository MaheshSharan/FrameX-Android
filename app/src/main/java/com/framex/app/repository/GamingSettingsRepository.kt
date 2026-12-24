package com.framex.app.repository

import com.framex.app.utils.FrameXLog
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GamingSettingsRepository @Inject constructor(
    private val store: FrameXPreferenceStore
) {
    private val _gamingModeWhitelist = MutableStateFlow(
        store.getStringSet("gaming_mode_whitelist", emptySet())
    )
    val gamingModeWhitelist: StateFlow<Set<String>> = _gamingModeWhitelist.asStateFlow()

    private val _roleOverrides = MutableStateFlow(
        store.getStringSet("gaming_role_overrides", emptySet())
    )

    /** Default-role apps the user chose to let Gaming Mode suspend despite their role. */
    val roleOverrides: StateFlow<Set<String>> = _roleOverrides.asStateFlow()

    private val _launcherGames = MutableStateFlow(
        store.getStringSet("launcher_games", emptySet())
    )
    val launcherGames: StateFlow<Set<String>> = _launcherGames.asStateFlow()

    private val _deepFreezeEnabled = MutableStateFlow(
        store.getBoolean("deep_freeze_enabled", false)
    )
    val deepFreezeEnabled: StateFlow<Boolean> = _deepFreezeEnabled.asStateFlow()

    private val _rememberLiveAppChoices = MutableStateFlow(
        store.getBoolean("remember_live_app_choices", false)
    )
    val rememberLiveAppChoices: StateFlow<Boolean> = _rememberLiveAppChoices.asStateFlow()

    private val _hasSeenDeepFreezeNotice = MutableStateFlow(
        store.getBoolean("has_seen_deep_freeze_notice", false)
    )
    val hasSeenDeepFreezeNotice: StateFlow<Boolean> = _hasSeenDeepFreezeNotice.asStateFlow()

    private val _isGamingModeActiveFlow = MutableStateFlow(
        store.getBoolean(KEY_ACTIVE, false)
    )
    val isGamingModeActiveFlow: StateFlow<Boolean> = _isGamingModeActiveFlow.asStateFlow()

    private val _autoGameModeEnabled = MutableStateFlow(
        store.getBoolean(KEY_AUTO_GAME_MODE, false)
    )
    val autoGameModeEnabled: StateFlow<Boolean> = _autoGameModeEnabled.asStateFlow()

    init {
        store.observeKey("gaming_settings") { prefs ->
            prefs[stringSetPreferencesKey("gaming_mode_whitelist")]?.let { _gamingModeWhitelist.value = it }
            prefs[stringSetPreferencesKey("gaming_role_overrides")]?.let { _roleOverrides.value = it }
            prefs[stringSetPreferencesKey("launcher_games")]?.let { _launcherGames.value = it }
            prefs[booleanPreferencesKey("deep_freeze_enabled")]?.let { _deepFreezeEnabled.value = it }
            prefs[booleanPreferencesKey("remember_live_app_choices")]?.let { _rememberLiveAppChoices.value = it }
            prefs[booleanPreferencesKey("has_seen_deep_freeze_notice")]?.let { _hasSeenDeepFreezeNotice.value = it }
            prefs[booleanPreferencesKey(KEY_ACTIVE)]?.let { _isGamingModeActiveFlow.value = it }
            prefs[booleanPreferencesKey(KEY_AUTO_GAME_MODE)]?.let { _autoGameModeEnabled.value = it }
        }
    }

    fun setGamingWhitelistApp(packageName: String, whitelisted: Boolean) {
        val current = _gamingModeWhitelist.value.toMutableSet()
        if (whitelisted) current.add(packageName) else current.remove(packageName)
        val copy = current.toSet()
        _gamingModeWhitelist.value = copy
        store.putStringSet("gaming_mode_whitelist", copy)
    }

    /** Apps Android refused to suspend on this device, so later sessions skip them. */
    fun getUnsuspendablePackages(): Set<String> = store.getStringSet(KEY_UNSUSPENDABLE, emptySet())

    fun addUnsuspendablePackages(packages: Set<String>) {
        val merged = getUnsuspendablePackages() + packages
        if (merged.size > MAX_UNSUSPENDABLE) {
            FrameXLog.w("Unsuspendable list full ($MAX_UNSUSPENDABLE); not adding ${packages.size} more", tag = "GamingSettings")
            return
        }
        store.putStringSet(KEY_UNSUSPENDABLE, merged)
    }

    /** Lets "Rescan Device" try every app again, after a system update or a wrong entry. */
    fun clearUnsuspendablePackages() = store.putStringSet(KEY_UNSUSPENDABLE, emptySet())

    fun setRoleOverride(packageName: String, allowSuspend: Boolean) {
        val current = _roleOverrides.value.toMutableSet()
        if (allowSuspend) current.add(packageName) else current.remove(packageName)
        val copy = current.toSet()
        _roleOverrides.value = copy
        store.putStringSet("gaming_role_overrides", copy)
    }

    fun setRememberLiveAppChoices(remember: Boolean) {
        _rememberLiveAppChoices.value = remember
        store.putBoolean("remember_live_app_choices", remember)
    }

    fun setLauncherGames(games: Set<String>) {
        val copy = games.toSet()
        _launcherGames.value = copy
        store.putStringSet("launcher_games", copy)
    }

    fun toggleLauncherGame(packageName: String) {
        val current = _launcherGames.value.toMutableSet()
        if (packageName in current) current.remove(packageName) else current.add(packageName)
        setLauncherGames(current)
    }

    fun setDeepFreezeEnabled(enabled: Boolean) {
        _deepFreezeEnabled.value = enabled
        store.putBoolean("deep_freeze_enabled", enabled)
    }

    fun setHasSeenDeepFreezeNotice(seen: Boolean) {
        _hasSeenDeepFreezeNotice.value = seen
        store.putBoolean("has_seen_deep_freeze_notice", seen)
    }

    /** The package the catalog engine is currently tuning for; null once no game is targeted. */
    fun getGamingActiveGamePackage(): String? = store.getString(KEY_ACTIVE_GAME_PACKAGE, null)

    fun getGamingActiveGameUid(): Int? =
        store.getInt(KEY_ACTIVE_GAME_UID, NO_UID).takeIf { it != NO_UID }

    /** Persists which package/uid the current session's per-game commands were written for. */
    fun setGamingActiveGame(packageName: String?, uid: Int?) {
        if (packageName == null) store.remove(KEY_ACTIVE_GAME_PACKAGE) else store.putString(KEY_ACTIVE_GAME_PACKAGE, packageName)
        if (uid == null) store.remove(KEY_ACTIVE_GAME_UID) else store.putInt(KEY_ACTIVE_GAME_UID, uid)
    }

    /**
     * Suspends until every preference write issued so far is on disk. Call it after writing a
     * recovery record and before the system mutation that the record protects (AGENTS 2.8).
     * Returns false when a recovery key could not be written, in which case nothing may be changed.
     */
    suspend fun flushWrites(): Boolean = store.flush(*RECOVERY_KEYS)

    suspend fun flushEverything(): Boolean = store.flush()

    fun isGamingModeActive(): Boolean = store.getBoolean(KEY_ACTIVE, false)

    fun setGamingModeActive(active: Boolean) {
        _isGamingModeActiveFlow.value = active
        store.putBoolean(KEY_ACTIVE, active)
    }

    /** The interruption filter that was active before the session; null when none is saved. */
    fun getDndBaseline(): Int? = store.getInt(KEY_DND_BASELINE, NO_DND_BASELINE).takeIf { it != NO_DND_BASELINE }

    fun setDndBaseline(filter: Int?) {
        if (filter == null) store.remove(KEY_DND_BASELINE) else store.putInt(KEY_DND_BASELINE, filter)
    }

    /** Backend that applied the current Gaming Mode session; recovery must undo through the same one. */
    fun getAppliedVia(): com.framex.app.privilege.PrivilegeMode? =
        com.framex.app.privilege.PrivilegeMode.entries.firstOrNull { it.key == store.getString(KEY_APPLIED_VIA, null) }

    fun setAppliedVia(mode: com.framex.app.privilege.PrivilegeMode?) {
        if (mode == null) {
            store.remove(KEY_APPLIED_VIA)
        } else {
            store.putString(KEY_APPLIED_VIA, mode.key)
        }
    }

    fun getGamingAffectedPackages(): Set<String> {
        return store.getStringSet(KEY_AFFECTED_PACKAGES, emptySet())
    }

    fun setGamingAffectedPackages(packages: Set<String>) {
        if (packages.isEmpty()) {
            store.remove(KEY_AFFECTED_PACKAGES)
        } else {
            store.putStringSet(KEY_AFFECTED_PACKAGES, packages)
        }
    }

    /** Vendor-command baselines as `id -> value`; see [com.framex.app.gaming.catalog.BaselineStore]. */
    fun getGamingBaselines(): Map<String, String> =
        store.getStringSet(KEY_GAMING_BASELINES, emptySet()).mapNotNull { line ->
            val split = line.indexOf(BASELINE_SEPARATOR)
            if (split <= 0) null else line.substring(0, split) to line.substring(split + 1)
        }.toMap()

    fun setGamingBaselines(baselines: Map<String, String>) {
        if (baselines.isEmpty()) {
            store.remove(KEY_GAMING_BASELINES)
        } else {
            store.putStringSet(
                KEY_GAMING_BASELINES,
                baselines.map { (id, value) -> "$id$BASELINE_SEPARATOR$value" }.toSet()
            )
        }
    }

    fun needsThermalOverrideRecovery(): Boolean {
        return store.getBoolean(KEY_THERMAL_RECOVERY, false)
    }

    fun setNeedsThermalOverrideActive(active: Boolean) {
        store.putBoolean(KEY_THERMAL_RECOVERY, active)
    }

    fun markThermalOverrideRecoveryComplete() {
        store.remove(KEY_THERMAL_RECOVERY)
    }

    fun needsLegacySettingsCleanup(): Boolean {
        return !store.getBoolean("legacy_settings_cleanup_v2_done", false)
    }

    fun markLegacySettingsCleanupComplete() {
        store.putBoolean("legacy_settings_cleanup_v2_done", true)
    }

    fun cleanupLegacyPreferences() {
        val legacyKeys = listOf(
            "vivo_monster_mode_legacy",
            "esports_mode_enabled",
            "legacy_refresh_override",
            "legacy_thermal_override"
        )
        for (key in legacyKeys) {
            if (store.contains(key)) {
                store.remove(key)
            }
        }
    }

    fun setAutoGameModeEnabled(enabled: Boolean) {
        _autoGameModeEnabled.value = enabled
        store.putBoolean(KEY_AUTO_GAME_MODE, enabled)
    }

    fun getGameConfigBoostRam(pkg: String): Boolean =
        store.getBoolean("game_config_${pkg}_boost_ram", true)

    fun setGameConfigBoostRam(pkg: String, enabled: Boolean) {
        store.putBoolean("game_config_${pkg}_boost_ram", enabled)
    }

    companion object {
        private const val KEY_UNSUSPENDABLE = "gaming_unsuspendable"
        private const val MAX_UNSUSPENDABLE = 200
        private const val KEY_ACTIVE = "is_gaming_mode_active"
        private const val KEY_APPLIED_VIA = "gaming_applied_via"
        private const val KEY_AFFECTED_PACKAGES = "gaming_affected_packages"
        private const val KEY_THERMAL_RECOVERY = "needs_thermal_override_recovery"

        private const val KEY_GAMING_BASELINES = "gaming_command_baselines"
        private const val KEY_ACTIVE_GAME_PACKAGE = "gaming_active_game_package"
        private const val KEY_ACTIVE_GAME_UID = "gaming_active_game_uid"
        private const val KEY_AUTO_GAME_MODE = "auto_game_mode_enabled"
        private const val BASELINE_SEPARATOR = '\u0001'
        private const val NO_UID = -1
        private const val KEY_DND_BASELINE = "gaming_dnd_baseline"
        private const val NO_DND_BASELINE = -1

        /** The keys a session needs on disk before it changes anything on the device. */
        private val RECOVERY_KEYS = arrayOf(
            KEY_ACTIVE, KEY_APPLIED_VIA, KEY_AFFECTED_PACKAGES, KEY_THERMAL_RECOVERY,
            KEY_GAMING_BASELINES, KEY_DND_BASELINE, KEY_ACTIVE_GAME_PACKAGE, KEY_ACTIVE_GAME_UID
        )
    }
}
