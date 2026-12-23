package com.fearmikey.rf_reapr.data.local

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.util.Log
import com.fearmikey.rf_reapr.domain.model.MenuLayout
import com.fearmikey.rf_reapr.domain.model.ThemePreference
import com.fearmikey.rf_reapr.domain.repository.SettingsRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.onStart

/**
 * App settings in the private "settings" SharedPreferences file.
 *
 * API keys are stored encrypted with a key from the Android Keystore ([SecretCodec]).
 * Keys saved in plaintext by 1.6.2 and earlier are encrypted in place the first time this
 * class is created.
 */
class SettingsRepositoryImpl(
    private val context: Context,
    private val secrets: SecretCodec = SecretCodec(KeystoreSecretKey.provider)
) : SettingsRepository {
    private companion object {
        const val TAG = "SettingsRepository"

        /** Fully-qualified activity-alias name from AndroidManifest.xml (namespace-based). */
        const val CAMERA_SHORTCUT_ALIAS = "com.fearmikey.rf_reapr.CameraShortcutActivity"

        const val KEY_NVD = "vulnerability_api_key"
        const val KEY_HIBP = "hibp_api_key"
        const val KEY_SHODAN = "shodan_api_key"
        const val KEY_ABUSEIPDB = "abuseipdb_api_key"
        val SECRET_KEYS = listOf(KEY_NVD, KEY_HIBP, KEY_SHODAN, KEY_ABUSEIPDB)

        const val KEY_FAVORITES = "favorite_tools"
        const val KEY_FAVORITES_VERSION = "favorite_tools_version"
    }

    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    init {
        encryptLegacySecrets()
        migrateFavorites()
    }

    /** Emits the current value, then again whenever [key] changes. */
    private fun <T> prefFlow(key: String, read: (SharedPreferences) -> T): Flow<T> = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { p, changed ->
            if (changed == key) trySend(read(p))
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.onStart { emit(read(prefs)) }

    private fun booleanFlow(key: String, default: Boolean) = prefFlow(key) { it.getBoolean(key, default) }

    // ---- Secrets ----------------------------------------------------------------------

    private fun readSecret(p: SharedPreferences, key: String): String {
        val stored = p.getString(key, null).orEmpty()
        if (stored.isEmpty()) return ""
        // A value without the envelope prefix is a legacy plaintext key whose migration
        // failed (keystore unavailable); it keeps working until it can be encrypted.
        if (!SecretCodec.isEncrypted(stored)) return stored
        return secrets.decrypt(key, stored).orEmpty()
    }

    private fun writeSecret(key: String, value: String) {
        if (value.isEmpty()) {
            prefs.edit().remove(key).apply()
            return
        }
        try {
            prefs.edit().putString(key, secrets.encrypt(key, value)).apply()
        } catch (e: Exception) {
            // Never fall back to plaintext: an unsaved key is recoverable, a leaked one isn't.
            Log.w(TAG, "Keystore unavailable; $key was not saved", e)
        }
    }

    private fun encryptLegacySecrets() {
        SECRET_KEYS.forEach { key ->
            val stored = prefs.getString(key, null)
            if (stored.isNullOrEmpty() || SecretCodec.isEncrypted(stored)) return@forEach
            try {
                prefs.edit().putString(key, secrets.encrypt(key, stored)).apply()
            } catch (e: Exception) {
                Log.w(TAG, "Keystore unavailable; $key stays as it was", e)
            }
        }
    }

    private fun secretFlow(key: String) = prefFlow(key) { readSecret(it, key) }

    override val vulnerabilityApiKey: Flow<String> = secretFlow(KEY_NVD)
    override val hibpApiKey: Flow<String> = secretFlow(KEY_HIBP)
    override val shodanApiKey: Flow<String> = secretFlow(KEY_SHODAN)
    override val abuseIpDbApiKey: Flow<String> = secretFlow(KEY_ABUSEIPDB)

    override suspend fun setVulnerabilityApiKey(key: String) = writeSecret(KEY_NVD, key)
    override suspend fun setHibpApiKey(key: String) = writeSecret(KEY_HIBP, key)
    override suspend fun setShodanApiKey(key: String) = writeSecret(KEY_SHODAN, key)
    override suspend fun setAbuseIpDbApiKey(key: String) = writeSecret(KEY_ABUSEIPDB, key)

    // ---- Appearance -------------------------------------------------------------------

    private fun readTheme(p: SharedPreferences): ThemePreference =
        ThemePreference.entries.firstOrNull { it.name == p.getString("theme_preference", null) } ?: ThemePreference.DARK

    override val themePreference: Flow<ThemePreference> = prefFlow("theme_preference", ::readTheme)

    override suspend fun setThemePreference(preference: ThemePreference) {
        prefs.edit().putString("theme_preference", preference.name).apply()
    }

    private fun readMenuLayout(p: SharedPreferences): MenuLayout =
        MenuLayout.entries.firstOrNull { it.name == p.getString("menu_layout", null) } ?: MenuLayout.GRID

    override val menuLayout: Flow<MenuLayout> = prefFlow("menu_layout", ::readMenuLayout)

    override suspend fun setMenuLayout(layout: MenuLayout) {
        prefs.edit().putString("menu_layout", layout.name).apply()
    }

    private fun readFavoriteTools(p: SharedPreferences): Set<String> =
        p.getString(KEY_FAVORITES, null).orEmpty().lineSequence().filter { it.isNotBlank() }.toSet()

    override val favoriteTools: Flow<Set<String>> = prefFlow(KEY_FAVORITES, ::readFavoriteTools)

    override suspend fun setFavoriteTool(id: String, favorite: Boolean) {
        val current = readFavoriteTools(prefs)
        val updated = if (favorite) current + id else current - id
        prefs.edit().putString(KEY_FAVORITES, updated.joinToString("\n")).apply()
    }

    /** Favorites were stored by display name up to 1.6.2; they are stable tool ids now. */
    private fun migrateFavorites() {
        if (prefs.getInt(KEY_FAVORITES_VERSION, 1) >= FavoriteToolsMigration.VERSION) return
        val migrated = FavoriteToolsMigration.namesToIds(readFavoriteTools(prefs))
        prefs.edit()
            .putString(KEY_FAVORITES, migrated.joinToString("\n"))
            .putInt(KEY_FAVORITES_VERSION, FavoriteToolsMigration.VERSION)
            .apply()
    }

    // ---- Behaviour --------------------------------------------------------------------

    // Off by default; must match android:enabled="false" on the CameraShortcutActivity alias in the manifest.
    override val isCameraShortcutEnabled: Flow<Boolean> = booleanFlow("camera_shortcut_enabled", false)

    override suspend fun setCameraShortcutEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("camera_shortcut_enabled", enabled).apply()

        // The alias class name is derived from the manifest namespace, NOT the applicationId.
        // Debug builds use applicationIdSuffix ".debug", so "${context.packageName}.CameraShortcutActivity"
        // would point to a non-existent class and setComponentEnabledSetting would throw.
        val componentName = ComponentName(context.packageName, CAMERA_SHORTCUT_ALIAS)
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }

        try {
            context.packageManager.setComponentEnabledSetting(
                componentName,
                state,
                PackageManager.DONT_KILL_APP
            )
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Unable to toggle camera shortcut alias", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Unable to toggle camera shortcut alias", e)
        }
    }

    override val isPassiveMode: Flow<Boolean> = booleanFlow("passive_mode", false)

    override suspend fun setPassiveMode(enabled: Boolean) {
        prefs.edit().putBoolean("passive_mode", enabled).apply()
    }

    override val isStrictScope: Flow<Boolean> = booleanFlow("strict_scope", false)

    override suspend fun setStrictScope(enabled: Boolean) {
        prefs.edit().putBoolean("strict_scope", enabled).apply()
    }

    override val isCveAutoUpdateEnabled: Flow<Boolean> = booleanFlow("cve_auto_update", false)

    override suspend fun setCveAutoUpdateEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("cve_auto_update", enabled).apply()
    }

    // ---- App protection ---------------------------------------------------------------

    override val isAppLockEnabled: Flow<Boolean> = booleanFlow("app_lock_enabled", false)

    override fun isAppLockEnabledNow(): Boolean = prefs.getBoolean("app_lock_enabled", false)

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("app_lock_enabled", enabled).apply()
    }

    override val isScreenshotProtectionEnabled: Flow<Boolean> = booleanFlow("screenshot_protection", false)

    override suspend fun setScreenshotProtectionEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("screenshot_protection", enabled).apply()
    }

    // ---- SDR --------------------------------------------------------------------------

    override val sdrIp: Flow<String> = prefFlow("sdr_ip") { it.getString("sdr_ip", "127.0.0.1") ?: "127.0.0.1" }
    override val sdrPort: Flow<Int> = prefFlow("sdr_port") { it.getInt("sdr_port", 1234) }

    override suspend fun setSdrIp(ip: String) {
        prefs.edit().putString("sdr_ip", ip).apply()
    }

    override suspend fun setSdrPort(port: Int) {
        prefs.edit().putInt("sdr_port", port).apply()
    }

    // ---- Support dialog ---------------------------------------------------------------

    override val supportDialogNeverAsk: Flow<Boolean> = booleanFlow("support_dialog_never_ask", false)
    override val appLaunchCount: Flow<Int> = prefFlow("app_launch_count") { it.getInt("app_launch_count", 0) }

    override suspend fun incrementAppLaunchCount(): Int {
        val current = prefs.getInt("app_launch_count", 0) + 1
        prefs.edit().putInt("app_launch_count", current).apply()
        return current
    }

    override suspend fun setSupportDialogNeverAsk(neverAsk: Boolean) {
        prefs.edit().putBoolean("support_dialog_never_ask", neverAsk).apply()
    }

    override fun getSupportDialogLastShownLaunch(): Int =
        prefs.getInt("support_dialog_last_shown_launch", 0)

    override suspend fun setSupportDialogLastShownLaunch(launchCount: Int) {
        prefs.edit().putInt("support_dialog_last_shown_launch", launchCount).apply()
    }
}
