package com.fearmikey.rf_reapr.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fearmikey.rf_reapr.domain.model.MenuLayout
import com.fearmikey.rf_reapr.domain.model.ThemePreference
import com.fearmikey.rf_reapr.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class SettingsViewModel(
    private val repository: SettingsRepository
) : ViewModel() {

    private val _exportStatus = MutableSharedFlow<String>()
    val exportStatus: SharedFlow<String> = _exportStatus

    val themePreference: StateFlow<ThemePreference> = repository.themePreference
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ThemePreference.DARK
        )

    val vulnerabilityApiKey: StateFlow<String> = repository.vulnerabilityApiKey
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    val hibpApiKey: StateFlow<String> = repository.hibpApiKey
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    val shodanApiKey: StateFlow<String> = repository.shodanApiKey
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    val abuseIpDbApiKey: StateFlow<String> = repository.abuseIpDbApiKey
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ""
        )

    val isCameraShortcutEnabled: StateFlow<Boolean> = repository.isCameraShortcutEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val isPassiveMode: StateFlow<Boolean> = repository.isPassiveMode
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val supportDialogNeverAsk: StateFlow<Boolean> = repository.supportDialogNeverAsk
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    val appLaunchCount: StateFlow<Int> = repository.appLaunchCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0
        )

    fun incrementAppLaunchCount() {
        viewModelScope.launch {
            repository.incrementAppLaunchCount()
        }
    }

    /** Ids of the tools pinned to the top of the main menu. */
    val favoriteTools: StateFlow<Set<String>> = repository.favoriteTools
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptySet()
        )

    val menuLayout: StateFlow<MenuLayout> = repository.menuLayout
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MenuLayout.GRID
        )

    fun setMenuLayout(layout: MenuLayout) {
        viewModelScope.launch {
            repository.setMenuLayout(layout)
        }
    }

    fun toggleFavoriteTool(id: String) {
        viewModelScope.launch {
            repository.setFavoriteTool(id, id !in favoriteTools.value)
        }
    }

    val isStrictScope: StateFlow<Boolean> = repository.isStrictScope
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isAppLockEnabled: StateFlow<Boolean> = repository.isAppLockEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isScreenshotProtectionEnabled: StateFlow<Boolean> = repository.isScreenshotProtectionEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val isCveAutoUpdateEnabled: StateFlow<Boolean> = repository.isCveAutoUpdateEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun setCveAutoUpdateEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setCveAutoUpdateEnabled(enabled) }
    }

    fun setStrictScope(enabled: Boolean) {
        viewModelScope.launch { repository.setStrictScope(enabled) }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setAppLockEnabled(enabled) }
    }

    fun setScreenshotProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setScreenshotProtectionEnabled(enabled) }
    }

    fun setSupportDialogNeverAsk(neverAsk: Boolean) {
        viewModelScope.launch {
            repository.setSupportDialogNeverAsk(neverAsk)
        }
    }

    fun setSupportDialogLastShownLaunch(launchCount: Int) {
        viewModelScope.launch {
            repository.setSupportDialogLastShownLaunch(launchCount)
        }
    }

    fun getSupportDialogLastShownLaunch(): Int {
        return repository.getSupportDialogLastShownLaunch()
    }

    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch {
            repository.setThemePreference(preference)
        }
    }

    fun setVulnerabilityApiKey(key: String) {
        viewModelScope.launch {
            repository.setVulnerabilityApiKey(key)
        }
    }

    fun setHibpApiKey(key: String) {
        viewModelScope.launch {
            repository.setHibpApiKey(key)
        }
    }

    fun setCameraShortcutEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setCameraShortcutEnabled(enabled)
        }
    }

    fun setPassiveMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPassiveMode(enabled)
        }
    }

    fun setShodanApiKey(key: String) {
        viewModelScope.launch {
            repository.setShodanApiKey(key)
        }
    }

    fun setAbuseIpDbApiKey(key: String) {
        viewModelScope.launch {
            repository.setAbuseIpDbApiKey(key)
        }
    }
}
