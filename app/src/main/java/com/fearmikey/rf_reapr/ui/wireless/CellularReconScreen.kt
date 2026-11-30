package com.fearmikey.rf_reapr.ui.wireless

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.data.telephony.CellInfoReader
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import com.fearmikey.rf_reapr.domain.service.CellAnalyzer
import com.fearmikey.rf_reapr.domain.service.CellSummary
import com.fearmikey.rf_reapr.domain.service.CellTech
import com.fearmikey.rf_reapr.ui.scanner.SeverityBadge
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CellularReconScreen(
    onFindings: (List<com.fearmikey.rf_reapr.domain.model.FindingDraft>) -> Unit = {},
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var cells by remember { mutableStateOf<List<CellSummary>>(emptyList()) }
    var hasPermission by remember { mutableStateOf(false) }
    var lastUpdate by remember { mutableLongStateOf(0L) }
    val servingHistory = remember { mutableStateListOf<CellSummary>() }
    // The modem access lives in the data layer so Audit Mode can run the same check.
    val cellReader = remember { CellInfoReader(context) }
    val telephonyManager = remember { context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
        hasPermission = permissions.values.all { it }
    }

    LaunchedEffect(Unit) {
        val fineLoc = ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val phoneState = ActivityCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
        hasPermission = fineLoc && phoneState
        if (!hasPermission) {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.READ_PHONE_STATE))
        }
    }

    // Auto-refresh every 5 s while visible.
    LaunchedEffect(hasPermission) {
        if (!hasPermission) return@LaunchedEffect
        while (true) {
            val list = cellReader.read()
            cells = list
            lastUpdate = System.currentTimeMillis()
            list.filter { it.registered }.forEach { s ->
                if (servingHistory.lastOrNull()?.key != s.key) servingHistory += s
            }
            delay(5000)
        }
    }

    val findings = remember(cells) { CellAnalyzer.findings(cells, servingHistory.toList()) }

    // Record only when the set of findings changes (cells refresh every 5 s).
    LaunchedEffect(findings.map { it.title }.toSet()) {
        if (findings.isNotEmpty()) onFindings(com.fearmikey.rf_reapr.domain.service.FindingAdapters.cellular(findings))
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cellular_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back)) }
                }
            )
        }
    ) { padding ->
        ScrollbarLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!hasPermission) {
                item {
                    Text(stringResource(R.string.cellular_permissions_needed), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = {
                        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.READ_PHONE_STATE))
                    }) { Text(stringResource(R.string.action_grant_permissions)) }
                }
                return@ScrollbarLazyColumn
            }

            item {
                Column {
                    Text(
                        stringResource(R.string.cellular_operator, telephonyManager.networkOperatorName.ifBlank { stringResource(R.string.cellular_unknown) }) +
                            (telephonyManager.networkOperator.takeIf { it.length >= 5 }?.let { " (${it.take(3)}-${it.drop(3)})" } ?: ""),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(R.string.cellular_summary, cells.size, servingHistory.map { it.key }.distinct().size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (lastUpdate == 0L) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
                }
            }

            if (findings.isNotEmpty()) {
                items(findings) { f ->
                    Card(colors = CardDefaults.cardColors(containerColor = if (f.severity >= RiskLevel.MEDIUM) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(f.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                SeverityBadge(f.severity)
                            }
                            Text(f.detail, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (cells.isEmpty() && lastUpdate > 0) {
                item {
                    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.CellTower, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.cellular_no_info), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(stringResource(R.string.cellular_no_info_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            items(cells, key = { it.key + it.registered }) { CellInfoCard(it) }
        }
    }
}

@Composable
fun CellInfoCard(cell: CellSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (cell.registered) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.cardColors()
    ) {
        SelectionContainer {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${cell.tech.label}${cell.band?.let { " · $it" } ?: ""}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(if (cell.registered) stringResource(R.string.cellular_serving) else stringResource(R.string.cellular_neighbour), style = MaterialTheme.typography.labelSmall)
                }
                SignalBars(cell.level)
                val ids = listOfNotNull(
                    if (cell.mcc != null) "MCC/MNC ${cell.mcc}/${cell.mnc}" else null,
                    cell.areaCode?.let { if (cell.tech == CellTech.LTE || cell.tech == CellTech.NR) "TAC $it" else "LAC $it" },
                    cell.cellId?.let { "CID $it" },
                    cell.physicalId?.let { if (cell.tech == CellTech.GSM) "BSIC $it" else if (cell.tech == CellTech.WCDMA) "PSC $it" else "PCI $it" }
                )
                if (ids.isNotEmpty()) Text(ids.joinToString(" · "), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                val radio = listOfNotNull(
                    cell.dbm?.let { "$it dBm" },
                    cell.rsrq?.let { "RSRQ $it dB" },
                    cell.sinr?.let { "SINR $it dB" },
                    cell.frequencyMhz?.let { String.format(Locale.US, "%.1f MHz", it) },
                    cell.channel?.let { "ch $it" },
                    cell.bandwidthKhz?.let { stringResource(R.string.cellular_bandwidth_wide, it / 1000) }
                )
                if (radio.isNotEmpty()) Text(radio.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                cell.distanceMeters?.let { Text(stringResource(R.string.cellular_timing_advance, it), style = MaterialTheme.typography.bodySmall) }
                cell.operator?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@Composable
private fun SignalBars(level: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        for (i in 1..4) {
            Surface(
                color = if (i <= level) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.extraSmall,
                modifier = Modifier.size(width = 6.dp, height = (4 + i * 3).dp)
            ) {}
        }
        Spacer(Modifier.width(6.dp))
        Text("$level/4", style = MaterialTheme.typography.labelSmall)
    }
}
