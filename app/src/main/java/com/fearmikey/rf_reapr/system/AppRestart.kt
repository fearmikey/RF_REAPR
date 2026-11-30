package com.fearmikey.rf_reapr.system

import android.content.Context
import android.content.Intent
import android.os.Process

/**
 * Relaunches the main activity in a fresh process. Needed after the database file was
 * replaced or re-encrypted underneath the running repositories.
 */
fun restartApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    if (intent != null) context.startActivity(intent)
    Process.killProcess(Process.myPid())
}
