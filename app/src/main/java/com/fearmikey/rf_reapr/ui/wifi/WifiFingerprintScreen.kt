package com.fearmikey.rf_reapr.ui.wifi

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.WifiAccessPoint
import com.fearmikey.rf_reapr.domain.service.ChannelAdvice
import com.fearmikey.rf_reapr.domain.service.WifiSecurityAnalyzer
import com.fearmikey.rf_reapr.domain.service.WifiSecurityFamily
import com.fearmikey.rf_reapr.ui.theme.WifiOrange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WifiFingerprintScreen(
    viewModel: WifiFingerprintViewModel,
    onBackClick: () -> Unit,
) {
    val filteredAccessPoints by viewModel.filteredAccessPoints.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val selectedRange by viewModel.selectedRange.collectAsStateWithLifecycle()
    val hiddenBssids by viewModel.hiddenBssids.collectAsStateWithLifecycle()
    val simplifyGraph by viewModel.simplifyGraph.collectAsStateWithLifecycle()
    val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()
    val channelAdvice by viewModel.channelAdvice.collectAsStateWithLifecycle()
    val allAccessPoints by viewModel.accessPoints.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            context.contentResolver.openInputStream(it)?.use { stream ->
                val reader = stream.bufferedReader()
                viewModel.setImportedData(reader.readText())
            }
        }
    }

    // Auto-save scan on exit
    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopScan()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.wifi_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back)
                        )
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                WifiFingerprintViewModel.FrequencyRange.entries.forEach { range ->
                    NavigationBarItem(
                        selected = selectedRange == range,
                        onClick = { viewModel.setSelectedRange(range) },
                        label = {
                            Text(
                                when (range) {
                                    WifiFingerprintViewModel.FrequencyRange.FREQ_2_4GHZ -> "2.4 GHz"
                                    WifiFingerprintViewModel.FrequencyRange.FREQ_5GHZ -> "5 GHz"
                                    WifiFingerprintViewModel.FrequencyRange.FREQ_6GHZ -> "6 GHz"
                                }
                            )
                        },
                        icon = {
                            Icon(Icons.Default.Wifi, contentDescription = null, tint = if (selectedRange == range) WifiOrange else LocalContentColor.current)
                        }
                    )
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = { viewModel.startScan() },
                enabled = !isScanning,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = WifiOrange, contentColor = Color.Black)
            ) {
                Icon(Icons.Default.Wifi, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.wifi_start_scan))
            }
            
            if (isScanning) {
                Button(
                    onClick = { viewModel.stopScan() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Text(stringResource(R.string.wifi_stop_scan))
                }
                Spacer(modifier = Modifier.height(16.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    when {
                        !scanStatus.wifiEnabled -> stringResource(R.string.wifi_status_off)
                        !scanStatus.lastRequestAccepted -> stringResource(R.string.wifi_status_throttled)
                        scanStatus.lastResultsAt > 0 -> pluralStringResource(R.plurals.wifi_status_live, scanStatus.resultCount, scanStatus.resultCount)
                        else -> stringResource(R.string.wifi_status_scanning)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!scanStatus.wifiEnabled) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            ScrollbarLazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // weight(1f): without it the description takes the full width and pushes the switch off-screen.
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = stringResource(R.string.wifi_simplify_view),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.wifi_simplify_view_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = simplifyGraph,
                            onCheckedChange = { viewModel.toggleSimplifyGraph() }
                        )
                    }
                }

                if (allAccessPoints.isNotEmpty()) {
                    item { WifiSecuritySummary(allAccessPoints, channelAdvice) }
                }

                item {
                    WifiChannelGraph(
                        accessPoints = filteredAccessPoints,
                        hiddenBssids = hiddenBssids,
                        range = selectedRange,
                        simplifyGraph = simplifyGraph
                    )
                }
                
                item {
                    Text(
                        text = stringResource(R.string.wifi_access_points_count, filteredAccessPoints.size),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = query,
                        onValueChange = viewModel::setQuery,
                        placeholder = { Text(stringResource(R.string.wifi_filter_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    )
                }

                items(
                    items = filteredAccessPoints.sortedWith(compareByDescending<WifiAccessPoint> { it.isRogueSuspect }.thenByDescending { it.signalLevel }),
                    key = { it.bssid } // Performance: Stable keys for lazy list
                ) { ap ->
                    WifiAccessPointItem(
                        ap = ap,
                        isHidden = hiddenBssids.contains(ap.bssid),
                        onToggleVisibility = { viewModel.toggleBssidVisibility(ap.bssid) }
                    )
                }
                
                // Importing a saved scan is a secondary action: it sits below the results
                // instead of competing with the Start button.
                item {
                    OutlinedButton(
                        onClick = { importLauncher.launch("application/json") },
                        enabled = !isScanning,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.wifi_import_scan_log))
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun WifiSecuritySummary(aps: List<WifiAccessPoint>, advice: ChannelAdvice?) {
    val securities = remember(aps) { aps.map { WifiSecurityAnalyzer.analyze(it.capabilities) } }
    val open = securities.count { it.family == WifiSecurityFamily.OPEN }
    val wep = securities.count { it.family == WifiSecurityFamily.WEP }
    val wpa1 = securities.count { it.family == WifiSecurityFamily.WPA }
    val wps = securities.count { it.wps }
    val wpa3 = securities.count { it.family == WifiSecurityFamily.WPA3 }
    val rogues = aps.count { it.isRogueSuspect }
    val networks = aps.map { it.ssid }.filter { it.isNotBlank() }.distinct().size
    val hidden = aps.count { it.ssid.isBlank() }

    Card(colors = CardDefaults.cardColors(containerColor = if (rogues > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(R.string.wifi_security_overview), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val radiosLabel = pluralStringResource(R.plurals.wifi_radio_count, aps.size, aps.size)
            val networksLabel = pluralStringResource(R.plurals.wifi_network_count, networks, networks)
            Text(if (hidden > 0) stringResource(R.string.wifi_radios_networks_hidden, radiosLabel, networksLabel, hidden) else stringResource(R.string.wifi_radios_networks, radiosLabel, networksLabel), style = MaterialTheme.typography.bodySmall)
            if (rogues > 0) {
                Text(pluralStringResource(R.plurals.wifi_evil_twin_aps, rogues, rogues), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            }
            val weak = listOfNotNull(
                open.takeIf { it > 0 }?.let { stringResource(R.string.wifi_weak_open, it) },
                wep.takeIf { it > 0 }?.let { "$it WEP" },
                wpa1.takeIf { it > 0 }?.let { "$it WPA1" },
                wps.takeIf { it > 0 }?.let { stringResource(R.string.wifi_weak_wps, it) }
            )
            Text(
                if (weak.isEmpty()) stringResource(R.string.wifi_no_weak) else stringResource(R.string.wifi_weak_list, weak.joinToString()),
                style = MaterialTheme.typography.bodySmall,
                color = if (weak.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error
            )
            if (wpa3 > 0) Text(stringResource(R.string.wifi_support_wpa3, wpa3), style = MaterialTheme.typography.bodySmall)
            advice?.let {
                Text(
                    stringResource(R.string.wifi_best_channel, it.band.label, it.bestChannel, it.reason),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun WifiAccessPointItem(
    ap: WifiAccessPoint,
    isHidden: Boolean,
    onToggleVisibility: () -> Unit
) {
    val isRogue = ap.isRogueSuspect
    val apColor = if (isRogue) MaterialTheme.colorScheme.error else getColorForBssid(ap.bssid)
    
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        colors = if (isRogue) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isRogue) Icons.Default.Warning else Icons.Default.Wifi,
                contentDescription = null,
                tint = if (isHidden) apColor.copy(alpha = 0.3f) else apColor
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ap.ssid.ifEmpty { stringResource(R.string.wifi_hidden_ssid) },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isHidden) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.wifi_bssid, ap.bssid),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isHidden) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                )
                val channel = ap.getChannel()
                Text(
                    text = if (channel != -1) stringResource(R.string.wifi_signal_freq_channel, ap.signalLevel, ap.frequency, channel) else stringResource(R.string.wifi_signal_freq, ap.signalLevel, ap.frequency),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isHidden) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface
                )
                val security = remember(ap.capabilities) { WifiSecurityAnalyzer.analyze(ap.capabilities) }
                val extras = listOfNotNull(
                    "${ap.bandwidth} MHz",
                    ap.standard,
                    ap.vendor,
                    if (ap.isConnected) stringResource(R.string.wifi_connected) else null
                )
                Text(
                    text = extras.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isHidden) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Text(
                        text = security.label + if (security.wps) " · WPS" else "",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = when (security.risk) {
                            com.fearmikey.rf_reapr.domain.model.RiskLevel.HIGH, com.fearmikey.rf_reapr.domain.model.RiskLevel.CRITICAL -> MaterialTheme.colorScheme.error
                            com.fearmikey.rf_reapr.domain.model.RiskLevel.MEDIUM -> Color(0xFFFF9800)
                            else -> Color(0xFF4CAF50)
                        }
                    )
                }
                security.issues.forEach { issue ->
                    Text("• $issue", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (isRogue) {
                    Text(
                        text = ap.rogueReason?.let { stringResource(R.string.wifi_possible_evil_twin_reason, it) } ?: stringResource(R.string.wifi_possible_evil_twin),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    imageVector = if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (isHidden) stringResource(R.string.wifi_cd_show_on_graph) else stringResource(R.string.wifi_cd_hide_from_graph),
                    tint = if (isHidden) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
