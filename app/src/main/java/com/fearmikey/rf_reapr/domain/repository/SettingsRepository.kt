package com.fearmikey.rf_reapr.domain.repository

import com.fearmikey.rf_reapr.domain.model.MenuLayout
import com.fearmikey.rf_reapr.domain.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface SettingsRepository {
    val themePreference: Flow<ThemePreference>
        get() = flowOf(ThemePreference.DARK)
    val vulnerabilityApiKey: Flow<String>
        get() = flowOf("")
    val hibpApiKey: Flow<String>
        get() = flowOf("")
    val isCameraShortcutEnabled: Flow<Boolean>
        get() = flowOf(true)
    val isPassiveMode: Flow<Boolean>
        get() = flowOf(false)
    val shodanApiKey: Flow<String>
        get() = flowOf("")
    val abuseIpDbApiKey: Flow<String>
        get() = flowOf("")
    val sdrIp: Flow<String>
        get() = flowOf("127.0.0.1")
    val sdrPort: Flow<Int>
        get() = flowOf(1234)
    val supportDialogNeverAsk: Flow<Boolean>
        get() = flowOf(false)
    val appLaunchCount: Flow<Int>
        get() = flowOf(1)

    /** Ids (ToolkitTool.id) of the tools pinned to the top of the main menu. */
    val favoriteTools: Flow<Set<String>>
        get() = flowOf(emptySet())

    /** Main menu presentation (expanding list or category grid). */
    val menuLayout: Flow<MenuLayout>
        get() = flowOf(MenuLayout.GRID)

    /** Active tools refuse targets outside the active project's scope instead of only warning. */
    val isStrictScope: Flow<Boolean>
        get() = flowOf(false)

    /** Download recent CVE records from the NVD once a day. Opt-in: nothing is fetched while this is off. */
    val isCveAutoUpdateEnabled: Flow<Boolean>
        get() = flowOf(false)

    /** Require the device credential or biometrics to open the app. */
    val isAppLockEnabled: Flow<Boolean>
        get() = flowOf(false)

    /** Block screenshots and hide the app's content in the recent-apps overview. */
    val isScreenshotProtectionEnabled: Flow<Boolean>
        get() = flowOf(false)

    /** Synchronous read for process start, before any flow can be collected. */
    fun isAppLockEnabledNow(): Boolean = false

    suspend fun setStrictScope(enabled: Boolean) {}
    suspend fun setCveAutoUpdateEnabled(enabled: Boolean) {}
    suspend fun setAppLockEnabled(enabled: Boolean) {}
    suspend fun setScreenshotProtectionEnabled(enabled: Boolean) {}

    suspend fun setThemePreference(preference: ThemePreference) {}
    suspend fun setVulnerabilityApiKey(key: String) {}
    suspend fun setHibpApiKey(key: String) {}
    suspend fun setCameraShortcutEnabled(enabled: Boolean) {}
    suspend fun setPassiveMode(enabled: Boolean) {}
    suspend fun setShodanApiKey(key: String) {}
    suspend fun setAbuseIpDbApiKey(key: String) {}
    suspend fun setSdrIp(ip: String) {}
    suspend fun setSdrPort(port: Int) {}
    suspend fun incrementAppLaunchCount(): Int = 1
    suspend fun setSupportDialogNeverAsk(neverAsk: Boolean) {}
    suspend fun setFavoriteTool(id: String, favorite: Boolean) {}
    suspend fun setMenuLayout(layout: MenuLayout) {}
    suspend fun setSupportDialogLastShownLaunch(launchCount: Int) {}
    fun getSupportDialogLastShownLaunch(): Int = 0
}
