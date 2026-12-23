package com.fearmikey.rf_reapr

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.fearmikey.rf_reapr.data.worker.VulnerabilityUpdateScheduler
import com.fearmikey.rf_reapr.domain.service.ActiveEngagement
import com.fearmikey.rf_reapr.system.AppLock
import com.fearmikey.rf_reapr.domain.service.ActiveTaskMonitor
import com.fearmikey.rf_reapr.system.ScanForegroundService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Application-scoped entry point.
 *
 * Observes [ActiveTaskMonitor] for the entire process lifetime (independent of any single
 * `Activity`/`ViewModel`) so that starting a scan reliably promotes the app into a real
 * foreground service - keeping it alive and visible in the notification shade - even if
 * the user immediately backgrounds the app or the hosting screen is torn down.
 */
class RfReaprApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Process-wide dependency container (see [AppContainer]). */
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()

        // Load the active engagement eagerly so logs/findings written right after launch are
        // tagged and the out-of-scope warnings have the scope available.
        container.activeProjectStore

        startAppLock()

        // Strict scope is enforced by ScopeGate inside the tools' view models; they read the
        // flag from ActiveEngagement so no tool needs the settings repository for it.
        applicationScope.launch {
            container.settingsRepository.isStrictScope.collect { ActiveEngagement.setStrictScope(it) }
        }

        // The NVD download is opt-in. Applying "off" also removes the work older versions scheduled.
        applicationScope.launch {
            container.settingsRepository.isCveAutoUpdateEnabled.distinctUntilChanged().collect {
                VulnerabilityUpdateScheduler.apply(this@RfReaprApplication, it)
            }
        }

        // Evidence captured before hashes were recorded (pre-v18) gets its SHA-256 now, so it
        // can be integrity-checked from here on. A no-op once everything is hashed.
        applicationScope.launch(Dispatchers.IO) {
            runCatching { container.evidenceRepository.backfillHashes() }
        }

        applicationScope.launch {
            ActiveTaskMonitor.activeTasks
                .map { it.isNotEmpty() }
                .distinctUntilChanged()
                .collect { hasActiveTasks ->
                    if (hasActiveTasks) {
                        val intent = Intent(this@RfReaprApplication, ScanForegroundService::class.java)
                        ContextCompat.startForegroundService(this@RfReaprApplication, intent)
                    }
                    // No explicit stop call here: ScanForegroundService stops itself once
                    // ActiveTaskMonitor reports no active tasks.
                }
        }
    }

    /**
     * Optional app lock: locked from process start when enabled, and again when the app
     * comes back after a while in the background (see AppLockPolicy). Only the UI is
     * gated; scans and workers keep running.
     */
    private fun startAppLock() {
        val settings = container.settingsRepository
        AppLock.policy.start(settings.isAppLockEnabledNow())
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = AppLock.policy.onForeground()
            override fun onStop(owner: LifecycleOwner) = AppLock.policy.onBackground()
        })
        applicationScope.launch {
            settings.isAppLockEnabled.collect { AppLock.policy.setEnabled(it) }
        }
    }
}
