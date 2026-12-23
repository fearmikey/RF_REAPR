package com.fearmikey.rf_reapr.data.worker

import java.util.concurrent.TimeUnit

/** Decides how far back a CVE sync has to look so that late or paused runs leave no gap. */
object NvdSyncWindow {
    private val INITIAL_LOOKBACK = TimeUnit.DAYS.toMillis(30)

    /** The NVD API rejects date ranges longer than 120 days. */
    private val MAX_LOOKBACK = TimeUnit.DAYS.toMillis(119)

    /** Covers records that were published while the previous sync was running. */
    private val OVERLAP = TimeUnit.HOURS.toMillis(1)

    /** Start of the range to request; [lastSyncMillis] is null when there is no earlier successful sync. */
    fun startMillis(nowMillis: Long, lastSyncMillis: Long?): Long {
        // A last sync in the future means the clock was changed: treat it as unknown.
        if (lastSyncMillis == null || lastSyncMillis > nowMillis) return nowMillis - INITIAL_LOOKBACK
        return maxOf(lastSyncMillis - OVERLAP, nowMillis - MAX_LOOKBACK)
    }
}
