package com.fearmikey.rf_reapr.domain.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Decides when the app is locked (pure; the clock is injected so it can be unit-tested).
 *
 * The app starts locked when the lock is enabled, and locks again when it returns to the
 * foreground after more than [graceMillis] in the background. The grace period keeps short
 * trips to a file picker, the camera or a permission dialog from re-locking the app.
 * Background work (scans, monitors, workers) is never affected by the lock.
 */
class AppLockPolicy(
    private val graceMillis: Long = DEFAULT_GRACE_MILLIS,
    private val now: () -> Long
) {
    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    private var enabled = false
    private var backgroundedAt: Long? = null

    /** Call once at process start with the stored setting. */
    @Synchronized
    fun start(enabled: Boolean) {
        this.enabled = enabled
        _locked.value = enabled
    }

    /** Turning the lock on does not lock the session that just enabled it. */
    @Synchronized
    fun setEnabled(enabled: Boolean) {
        if (this.enabled == enabled) return
        this.enabled = enabled
        if (!enabled) _locked.value = false
    }

    @Synchronized
    fun onBackground() {
        backgroundedAt = now()
    }

    @Synchronized
    fun onForeground() {
        val since = backgroundedAt ?: return
        backgroundedAt = null
        if (enabled && now() - since >= graceMillis) _locked.value = true
    }

    @Synchronized
    fun unlock() {
        _locked.value = false
    }

    companion object {
        const val DEFAULT_GRACE_MILLIS = 60_000L
    }
}
