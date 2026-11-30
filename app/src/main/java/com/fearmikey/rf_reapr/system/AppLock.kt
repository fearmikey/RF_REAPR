package com.fearmikey.rf_reapr.system

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.fearmikey.rf_reapr.domain.service.AppLockPolicy

/** Process-wide app lock state (see [AppLockPolicy]); driven by RfReaprApplication. */
object AppLock {
    val policy = AppLockPolicy(now = SystemClock::elapsedRealtime)
}

/**
 * Asks the user for the device credential (PIN, pattern, password) or biometrics using
 * framework APIs only, so no extra dependency is needed:
 * Android 11+ uses [BiometricPrompt] with device-credential fallback; Android 8-10 use the
 * system "confirm your screen lock" screen.
 *
 * Must be created in Activity.onCreate (it registers an activity-result launcher).
 */
class AppLockAuthenticator(private val activity: ComponentActivity) {

    private val keyguard = activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
    private var pending: ((Boolean) -> Unit)? = null
    private var cancellation: CancellationSignal? = null

    private val credentialLauncher =
        activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            deliver(result.resultCode == Activity.RESULT_OK)
        }

    /** False when the device has no PIN, pattern or password: there is nothing to authenticate with. */
    fun isDeviceSecure(): Boolean = keyguard.isDeviceSecure

    /** Shows the system prompt. [onResult] is called once, on the main thread. */
    fun authenticate(title: String, subtitle: String, onResult: (Boolean) -> Unit) {
        if (pending != null) return
        if (!isDeviceSecure()) {
            onResult(false)
            return
        }
        pending = onResult
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val signal = CancellationSignal().also { cancellation = it }
            val prompt = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()
            prompt.authenticate(signal, activity.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = deliver(true)
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = deliver(false)
                // onAuthenticationFailed = one rejected attempt; the prompt stays open.
            })
        } else {
            @Suppress("DEPRECATION")
            val intent = keyguard.createConfirmDeviceCredentialIntent(title, subtitle)
            if (intent == null) deliver(false) else credentialLauncher.launch(intent)
        }
    }

    /** Dismisses a prompt that is still showing (e.g. the Activity is being destroyed). */
    fun cancel() {
        cancellation?.cancel()
        cancellation = null
        pending = null
    }

    private fun deliver(success: Boolean) {
        val callback = pending
        pending = null
        cancellation = null
        callback?.invoke(success)
    }
}
