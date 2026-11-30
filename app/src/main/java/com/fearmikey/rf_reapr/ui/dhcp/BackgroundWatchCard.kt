package com.fearmikey.rf_reapr.ui.dhcp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.data.local.NetworkWatchStore
import com.fearmikey.rf_reapr.data.worker.NetworkWatchWorker
import kotlinx.coroutines.delay

/**
 * Opt-in toggle for [NetworkWatchWorker]: a sweep every ~15 minutes on unmetered networks
 * that notifies about devices never seen before on that network.
 */
@Composable
fun BackgroundWatchCard(isPassiveMode: Boolean) {
    val context = LocalContext.current
    val store = remember { NetworkWatchStore(context) }
    var enabled by remember { mutableStateOf(store.enabled) }
    var lastRun by remember { mutableStateOf(store.lastRunSummary) }
    val baselinesClearedMsg = stringResource(R.string.network_watch_baselines_cleared)

    // Refresh the "last run" line while the screen is visible.
    LaunchedEffect(enabled) {
        while (enabled) {
            lastRun = store.lastRunSummary
            delay(10_000)
        }
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.network_watch_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(R.string.network_watch_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = { on ->
                        enabled = on
                        store.enabled = on
                        if (on) NetworkWatchWorker.schedule(context) else NetworkWatchWorker.cancel(context)
                    }
                )
            }
            if (enabled) {
                if (isPassiveMode) {
                    Text(stringResource(R.string.network_watch_passive_mode), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Text(
                    lastRun?.let { stringResource(R.string.network_watch_last_run, it) } ?: stringResource(R.string.network_watch_waiting),
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = { store.clearBaselines(); lastRun = baselinesClearedMsg }) {
                    Text(stringResource(R.string.network_watch_reset_baselines))
                }
            }
        }
    }
}
