package com.fearmikey.rf_reapr.ui.mdns

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import com.fearmikey.rf_reapr.domain.repository.UpnpDevice
import com.fearmikey.rf_reapr.domain.service.UpnpFinding
import com.fearmikey.rf_reapr.ui.scanner.SeverityBadge
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpnpAuditorScreen(
    viewModel: UpnpScannerViewModel,
    onBack: () -> Unit
) {
    val result by viewModel.result.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val isPassiveMode by viewModel.isPassiveMode.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val reportCopiedMsg = stringResource(R.string.upnp_report_copied)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.upnp_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (result?.isComplete == true) {
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(viewModel.reportText()))
                            scope.launch { snackbar.showSnackbar(reportCopiedMsg) }
                        }) { Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.upnp_copy_report)) }
                    }
                    IconButton(
                        onClick = { if (isScanning) viewModel.stopScan() else viewModel.startScan() },
                        enabled = !isPassiveMode
                    ) {
                        Icon(
                            if (isScanning) Icons.Default.Stop else Icons.Default.Refresh,
                            contentDescription = if (isScanning) stringResource(R.string.action_stop) else stringResource(R.string.upnp_run_audit)
                        )
                    }
                }
            )
        }
    ) { padding ->
        ScrollbarLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isPassiveMode) {
                item {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                        Text(
                            stringResource(R.string.upnp_passive_mode),
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            val r = result
            if (r == null) {
                item {
                    Card {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.upnp_what_checks), style = MaterialTheme.typography.titleMedium)
                            Text(
                                stringResource(R.string.upnp_what_checks_body),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(onClick = viewModel::startScan, enabled = !isPassiveMode, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.upnp_run_audit))
                            }
                        }
                    }
                }
                return@ScrollbarLazyColumn
            }

            item {
                Card {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (r.isComplete) stringResource(R.string.upnp_audit_complete) else r.phase, style = MaterialTheme.typography.titleMedium)
                        if (!r.isComplete) LinearProgressIndicator(Modifier.fillMaxWidth())
                        r.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SummaryStat(stringResource(R.string.upnp_devices), r.devices.size.toString())
                            SummaryStat(stringResource(R.string.upnp_gateways), r.devices.count { it.isInternetGateway }.toString())
                            SummaryStat(stringResource(R.string.upnp_mappings), r.devices.sumOf { it.portMappings.size }.toString())
                            SummaryStat(
                                "NAT-PMP",
                                when {
                                    !r.isComplete -> "…"
                                    r.natPmp?.resultCode == 0 -> stringResource(R.string.upnp_on)
                                    else -> stringResource(R.string.upnp_off)
                                }
                            )
                        }
                        r.gatewayIp?.let {
                            Text(stringResource(R.string.upnp_default_gateway_ip, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (r.isComplete && r.findings.isNotEmpty()) {
                item { Text(stringResource(R.string.label_findings), style = MaterialTheme.typography.titleMedium) }
                items(r.findings) { FindingCard(it) }
            }

            if (r.devices.isNotEmpty()) {
                item { Text(stringResource(R.string.upnp_devices), style = MaterialTheme.typography.titleMedium) }
                items(r.devices, key = { it.location + it.ipAddress }) { device ->
                    UpnpDeviceItem(device, isGateway = device.ipAddress == r.gatewayIp)
                }
            } else if (r.isComplete && r.error == null) {
                item {
                    Text(
                        stringResource(R.string.upnp_no_devices),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FindingCard(finding: UpnpFinding) {
    val container = when (finding.severity) {
        RiskLevel.CRITICAL, RiskLevel.HIGH -> MaterialTheme.colorScheme.errorContainer
        RiskLevel.MEDIUM -> MaterialTheme.colorScheme.tertiaryContainer
        RiskLevel.LOW -> MaterialTheme.colorScheme.surfaceVariant
    }
    Card(colors = CardDefaults.cardColors(containerColor = container)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(finding.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                SeverityBadge(finding.severity)
            }
            Spacer(Modifier.height(4.dp))
            Text(finding.detail, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun UpnpDeviceItem(device: UpnpDevice, isGateway: Boolean = false) {
    var expanded by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val defaultGatewayLabel = stringResource(R.string.upnp_default_gateway)
    val disabledLabel = stringResource(R.string.upnp_mapping_disabled)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.clickable { expanded = !expanded }) {
            ListItem(
                headlineContent = { Text(device.friendlyName, fontWeight = FontWeight.SemiBold) },
                supportingContent = {
                    Text(
                        buildString {
                            append(device.ipAddress)
                            if (isGateway) append(" · $defaultGatewayLabel")
                            if (device.manufacturer != "Unknown") append(" · ${device.manufacturer}")
                            if (device.modelName != "Unknown") append(" ${device.modelName}")
                            device.deviceClass?.let { append("\n$it") }
                        }
                    )
                },
                leadingContent = {
                    Icon(if (device.isInternetGateway) Icons.Default.Router else Icons.Default.Devices, contentDescription = null)
                },
                trailingContent = {
                    Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = if (expanded) stringResource(R.string.upnp_collapse) else stringResource(R.string.upnp_expand))
                }
            )
            AnimatedVisibility(expanded) {
                SelectionContainer {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        device.descriptionError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        Detail(stringResource(R.string.upnp_server), device.server)
                        Detail(stringResource(R.string.upnp_model_number), device.modelNumber)
                        Detail(stringResource(R.string.upnp_serial), device.serialNumber)
                        Detail(stringResource(R.string.upnp_external_ip), device.externalIp)
                        Detail(stringResource(R.string.upnp_description), device.location)
                        if (device.portMappings.isNotEmpty()) {
                            Text(stringResource(R.string.upnp_port_mappings), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                            device.portMappings.forEach { m ->
                                Text(
                                    "${m.protocol} ${m.externalPort} → ${m.internalClient}:${m.internalPort}" +
                                        (if (m.description.isNotBlank()) "  \"${m.description}\"" else "") +
                                        (if (!m.enabled) "  $disabledLabel" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        } else if (device.mappingsReadable == true) {
                            Text(stringResource(R.string.upnp_no_port_mappings), style = MaterialTheme.typography.bodySmall)
                        }
                        if (device.services.isNotEmpty()) {
                            Text(stringResource(R.string.upnp_services), style = MaterialTheme.typography.labelLarge)
                            Text(device.services.joinToString { it.shortName }, style = MaterialTheme.typography.bodySmall)
                        }
                        device.presentationUrl?.let { url ->
                            TextButton(onClick = { runCatching { uriHandler.openUri(url) } }) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.upnp_open_admin_page))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Detail(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row {
        Text("$label: ", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        Text(value, style = MaterialTheme.typography.bodySmall)
    }
}
