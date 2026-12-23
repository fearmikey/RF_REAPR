package com.fearmikey.rf_reapr.data.worker

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class NvdSyncWindowTest {
    private val now = 1_800_000_000_000L
    private fun days(n: Long) = TimeUnit.DAYS.toMillis(n)
    private val hour = TimeUnit.HOURS.toMillis(1)

    @Test
    fun `first sync covers the last 30 days`() {
        assertEquals(now - days(30), NvdSyncWindow.startMillis(now, null))
    }

    @Test
    fun `daily sync continues from the previous one with an overlap`() {
        assertEquals(now - days(1) - hour, NvdSyncWindow.startMillis(now, now - days(1)))
    }

    @Test
    fun `a paused sync catches up on the days it missed`() {
        assertEquals(now - days(45) - hour, NvdSyncWindow.startMillis(now, now - days(45)))
    }

    @Test
    fun `the range stays below the NVD limit of 120 days`() {
        assertEquals(now - days(119), NvdSyncWindow.startMillis(now, now - days(400)))
    }

    @Test
    fun `a last sync in the future is ignored`() {
        assertEquals(now - days(30), NvdSyncWindow.startMillis(now, now + days(2)))
    }
}
