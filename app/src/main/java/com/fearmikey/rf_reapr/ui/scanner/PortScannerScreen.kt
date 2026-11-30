package com.fearmikey.rf_reapr.ui.scanner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.fearmikey.rf_reapr.ui.components.verticalScrollWithScrollbar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.OpenPort
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import com.fearmikey.rf_reapr.domain.service.PortCatalog
import com.fearmikey.rf_reapr.domain.service.UdpService
import com.fearmikey.rf_reapr.ui.theme.WebGold
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PortScannerScreen(
    viewModel: PortScannerViewModel,
    initialIp: String? = null,
    onBack: () -> Unit,
    onNavigateToSettings: () -> Unit,
    /** Opens a follow-up tool for the scanned host (TLS audit, website, SNMP, ...). */
    onNavigate: (String) -> Unit = {},
    onUpdateTopology: (Map<String, List<OpenPort>>, String?) -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val reportCopiedMessage = stringResource(R.string.port_scanner_report_copied)

    val state by viewModel.state.collectAsStateWithLifecycle()
    val foundPorts by viewModel.foundPorts.collectAsStateWithLifecycle()
    val udpServices by viewModel.udpServices.collectAsStateWithLifecycle()
    val isPassiveMode by viewModel.isPassiveMode.collectAsStateWithLifecycle()
    val isApiKeySet by viewModel.isApiKeySet.collectAsStateWithLifecycle()

    var showWarningDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var apiKeyHintDismissed by rememberSaveable { mutableStateOf(false) }
    var selectedPortDetails by remember { mutableStateOf<OpenPort?>(null) }

    LaunchedEffect(initialIp) { viewModel.setInitialTarget(initialIp) }

    LaunchedEffect(state.phase) {
        if (state.phase == ScanPhase.DONE && foundPorts.isNotEmpty()) {
            onUpdateTopology(mapOf(state.scannedTarget to foundPorts), null)
        }
    }

    val validationError = remember(state.target, state.preset, state.customSpec) {
        if (state.target.isBlank()) null else viewModel.validate()
    }
    val canStart = !state.isBusy && !isPassiveMode && state.target.isNotBlank() && validationError == null

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.port_scanner_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (foundPorts.isNotEmpty() && !state.isBusy) {
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(viewModel.reportText()))
                            scope.launch { snackbarHostState.showSnackbar(reportCopiedMessage) }
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.port_scanner_copy_report))
                        }
                    }
                    IconButton(onClick = { showInfoDialog = true }) {
                        Icon(Icons.Default.Info, contentDescription = stringResource(R.string.port_scanner_information))
                    }
                }
            )
        }
    ) { padding ->
        val listState = rememberLazyListState()
        ScrollbarLazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScrollbar(listState),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isPassiveMode) {
                item {
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                        Text(
                            stringResource(R.string.port_scanner_passive_mode),
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            if (!isApiKeySet && !apiKeyHintDismissed) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                stringResource(R.string.port_scanner_api_key_hint),
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { apiKeyHintDismissed = true }) { Text(stringResource(R.string.port_scanner_dismiss)) }
                                TextButton(onClick = onNavigateToSettings) { Text(stringResource(R.string.port_scanner_settings)) }
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.target,
                    onValueChange = viewModel::updateTarget,
                    label = { Text(stringResource(R.string.port_scanner_target)) },
                    placeholder = { Text("192.168.1.1") },
                    singleLine = true,
                    enabled = !state.isBusy,
                    isError = state.target.isNotBlank() && validationError != null,
                    supportingText = {
                        val msg = if (state.target.isNotBlank()) validationError else null
                        Text(msg ?: viewModel.estimateLabel())
                    },
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = {
                        if (canStart) {
                            keyboardController?.hide()
                            showWarningDialog = true
                        }
                    }),
                    trailingIcon = {
                        if (state.target.isNotEmpty() && !state.isBusy) {
                            IconButton(onClick = { viewModel.updateTarget("") }) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.port_scanner_clear_target))
                            }
                        }
                    }
                )
                com.fearmikey.rf_reapr.ui.components.ScopeWarning(state.target, enforced = true)
            }

            item {
                Text(stringResource(R.string.port_scanner_ports), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PortPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = state.preset == preset,
                            onClick = { viewModel.updatePreset(preset) },
                            enabled = !state.isBusy,
                            label = { Text(preset.label) }
                        )
                    }
                }
                if (state.preset == PortPreset.CUSTOM) {
                    OutlinedTextField(
                        value = state.customSpec,
                        onValueChange = viewModel::updateCustomSpec,
                        label = { Text(stringResource(R.string.port_scanner_ports_and_ranges)) },
                        placeholder = { Text("22,80,443,8000-8100") },
                        singleLine = true,
                        enabled = !state.isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.port_scanner_speed), style = MaterialTheme.typography.labelLarge)
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    ScanSpeed.entries.forEachIndexed { index, speed ->
                        SegmentedButton(
                            selected = state.speed == speed,
                            onClick = { viewModel.updateSpeed(speed) },
                            enabled = !state.isBusy,
                            shape = SegmentedButtonDefaults.itemShape(index, ScanSpeed.entries.size)
                        ) { Text(speed.label) }
                    }
                }
                Text(
                    when (state.speed) {
                        ScanSpeed.GENTLE -> stringResource(R.string.port_scanner_speed_gentle)
                        ScanSpeed.NORMAL -> stringResource(R.string.port_scanner_speed_normal)
                        ScanSpeed.FAST -> stringResource(R.string.port_scanner_speed_fast)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                FilterChip(
                    selected = state.includeUdp,
                    onClick = { viewModel.updateIncludeUdp(!state.includeUdp) },
                    enabled = !state.isBusy,
                    label = { Text(stringResource(R.string.port_scanner_udp_probes)) },
                    leadingIcon = if (state.includeUdp) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                    } else null
                )
                Text(
                    stringResource(R.string.port_scanner_udp_probes_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                if (state.isBusy) {
                    OutlinedButton(onClick = viewModel::stopScan, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.port_scanner_stop_scan))
                    }
                } else {
                    Button(
                        onClick = {
                            keyboardController?.hide()
                            showWarningDialog = true
                        },
                        enabled = canStart,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.port_scanner_start_scan))
                    }
                }
            }

            if (state.phase != ScanPhase.IDLE) {
                item { ScanStatusCard(state, foundPorts) }
            }

            val scanFinished = state.phase == ScanPhase.DONE || state.phase == ScanPhase.STOPPED
            if (scanFinished && state.scannedTarget.isNotBlank() && (foundPorts.isNotEmpty() || udpServices.isNotEmpty())) {
                item(key = "next_steps") {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(stringResource(R.string.next_steps_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            com.fearmikey.rf_reapr.ui.components.HostNextSteps(
                                host = state.scannedTarget,
                                openPorts = foundPorts,
                                onNavigate = onNavigate,
                                showPortScan = false,
                                hasSnmp = udpServices.any { it.port == 161 }
                            )
                        }
                    }
                }
            }

            if (foundPorts.isEmpty() && state.phase == ScanPhase.DONE) {
                item {
                    Text(
                        stringResource(R.string.port_scanner_no_open_ports),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }
            }

            items(items = foundPorts, key = { it.port }, contentType = { "port" }) { port ->
                AuditResultCard(
                    ipAddress = state.scannedTarget.ifBlank { state.target },
                    port = port,
                    isPassiveMode = isPassiveMode,
                    onClick = { selectedPortDetails = port }
                )
            }

            if (state.includeUdp && (state.phase == ScanPhase.DONE || udpServices.isNotEmpty())) {
                item(key = "udp_header") {
                    Column(Modifier.padding(top = 8.dp)) {
                        Text(stringResource(R.string.port_scanner_udp_services), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (udpServices.isEmpty()) {
                                stringResource(R.string.port_scanner_udp_none)
                            } else {
                                stringResource(R.string.port_scanner_udp_some)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(items = udpServices, key = { "udp_${it.port}" }, contentType = { "udp" }) { service ->
                    UdpServiceCard(service)
                }
            }
        }
    }

    if (showWarningDialog) {
        AlertDialog(
            onDismissRequest = { showWarningDialog = false },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.port_scanner_warning_title)) },
            text = {
                Text(stringResource(R.string.port_scanner_warning_body, viewModel.estimateLabel()))
            },
            confirmButton = {
                Button(onClick = {
                    showWarningDialog = false
                    viewModel.startScan()
                }) { Text(stringResource(R.string.port_scanner_start_scan), maxLines = 1) }
            },
            dismissButton = {
                TextButton(onClick = { showWarningDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text(stringResource(R.string.port_scanner_about_title)) },
            text = {
                Column(modifier = Modifier.verticalScrollWithScrollbar(rememberScrollState())) {
                    Text(stringResource(R.string.port_scanner_how_it_works), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(R.string.port_scanner_how_it_works_body),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.port_scanner_port_sets), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        stringResource(R.string.port_scanner_port_sets_body),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.port_scanner_risks), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    Text(
                        stringResource(R.string.port_scanner_risks_body),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showInfoDialog = false }) { Text(stringResource(R.string.action_close)) } }
        )
    }

    selectedPortDetails?.let { port ->
        PortDetailsDialog(ipAddress = state.scannedTarget.ifBlank { state.target }, port = port) { selectedPortDetails = null }
    }
}

@Composable
private fun ScanStatusCard(state: PortScanUiState, ports: List<OpenPort>) {
    val exposed = ports.count { PortCatalog.info(it.port)?.exposureRisk?.let { r -> r >= RiskLevel.HIGH } == true }
    val vulnCount = ports.sumOf { it.vulnerabilities.size }
    Card {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val title = when (state.phase) {
                ScanPhase.SCANNING -> stringResource(R.string.port_scanner_status_scanning, state.scannedTarget)
                ScanPhase.AUDITING -> stringResource(R.string.port_scanner_status_auditing)
                ScanPhase.DONE -> stringResource(R.string.port_scanner_status_done, state.scannedTarget)
                ScanPhase.STOPPED -> stringResource(R.string.port_scanner_status_stopped, state.scannedTarget)
                ScanPhase.ERROR -> stringResource(R.string.port_scanner_status_failed)
                ScanPhase.IDLE -> ""
            }
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            when (state.phase) {
                ScanPhase.SCANNING -> LinearProgressIndicator(progress = { state.progress }, modifier = Modifier.fillMaxWidth())
                ScanPhase.AUDITING -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                else -> Unit
            }
            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Stat(stringResource(R.string.port_scanner_stat_open), ports.size.toString())
                Stat(stringResource(R.string.port_scanner_stat_scanned), "${(state.progress * state.portsTotal).toInt()}/${state.portsTotal}")
                Stat(stringResource(R.string.port_scanner_stat_elapsed), formatDuration(state.elapsedMs))
                Stat(stringResource(R.string.port_scanner_stat_eta), state.eta ?: "–")
            }
            if (exposed > 0 || vulnCount > 0) {
                val exposedText = pluralStringResource(R.plurals.port_scanner_exposed_services, exposed, exposed)
                val cveText = pluralStringResource(R.plurals.port_scanner_cve_matches, vulnCount, vulnCount)
                Text(
                    buildString {
                        if (exposed > 0) append(exposedText)
                        if (exposed > 0 && vulnCount > 0) append(" · ")
                        if (vulnCount > 0) append(cveText)
                    },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun Modifier.verticalScrollbar(
    state: androidx.compose.foundation.lazy.LazyListState,
    width: androidx.compose.ui.unit.Dp = 4.dp
): Modifier = this.then(
    Modifier.drawWithContent {
        drawContent()

        val layoutInfo = state.layoutInfo
        val visibleItemsInfo = layoutInfo.visibleItemsInfo
        if (visibleItemsInfo.isEmpty()) return@drawWithContent

        val totalItemsCount = layoutInfo.totalItemsCount
        val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
        if (viewportHeight <= 0 || visibleItemsInfo.size >= totalItemsCount) return@drawWithContent

        val firstVisibleItem = visibleItemsInfo.first()
        val totalHeight = (viewportHeight.toFloat() / visibleItemsInfo.size) * totalItemsCount
        val scrollbarHeight = (viewportHeight.toFloat() / totalHeight) * viewportHeight
        val scrollOffset = (firstVisibleItem.index.toFloat() / totalItemsCount) * viewportHeight

        drawRect(
            color = Color.Gray.copy(alpha = 0.5f),
            topLeft = Offset(size.width - width.toPx(), scrollOffset),
            size = Size(width.toPx(), scrollbarHeight),
        )
    }
)

@Composable
fun AuditResultCard(
    ipAddress: String,
    port: OpenPort,
    @Suppress("UNUSED_PARAMETER") isPassiveMode: Boolean = false,
    onClick: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val url = PortCatalog.webUrl(ipAddress, port.port, port.serviceName, port.banner)
    val info = PortCatalog.info(port.port)
    val vulns = port.vulnerabilities
    val hasVulns = vulns.isNotEmpty()
    val allUnconfirmed = hasVulns && vulns.all { !it.isConfirmed }
    val worstVuln = vulns.maxByOrNull { it.severity.ordinal }?.severity
    val exposure = info?.exposureRisk

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = when {
            hasVulns && !allUnconfirmed -> MaterialTheme.colorScheme.errorContainer
            hasVulns -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        tonalElevation = if (hasVulns) 0.dp else 1.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${port.port}/tcp",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(port.serviceName, style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (worstVuln != null) SeverityBadge(worstVuln)
                        else if (exposure != null && exposure >= RiskLevel.MEDIUM) SeverityBadge(exposure)
                    }
                }
                if (url != null) {
                    IconButton(onClick = { uriHandler.openUri(url) }) {
                        Icon(Icons.Default.Language, contentDescription = stringResource(R.string.port_scanner_open_in_browser), tint = WebGold)
                    }
                }
            }

            port.banner?.let { banner ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = banner,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f), MaterialTheme.shapes.extraSmall)
                        .padding(8.dp)
                )
            }

            info?.exposureNote?.let { note ->
                Spacer(Modifier.height(4.dp))
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            if (hasVulns) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (allUnconfirmed) {
                        pluralStringResource(R.plurals.port_scanner_cve_potential_tap, vulns.size, vulns.size)
                    } else {
                        pluralStringResource(R.plurals.port_scanner_cve_tap, vulns.size, vulns.size)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/** A UDP service that answered its probe, with what the reply revealed. */
@Composable
fun UdpServiceCard(service: UdpService) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${service.port}/udp",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(Modifier.width(8.dp))
                Text(service.service, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                service.risk?.takeIf { it >= RiskLevel.MEDIUM }?.let { SeverityBadge(it) }
            }
            service.detail?.let { detail ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f), MaterialTheme.shapes.extraSmall)
                        .padding(8.dp)
                )
            }
            service.exposureNote?.let { note ->
                Spacer(Modifier.height(4.dp))
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun PortDetailsDialog(
    ipAddress: String,
    port: OpenPort,
    onDismiss: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboardManager.current
    val url = PortCatalog.webUrl(ipAddress, port.port, port.serviceName, port.banner)
    val info = PortCatalog.info(port.port)
    val description = info?.description ?: getServiceDescription(port.port, port.serviceName)
    val potentialSuffix = stringResource(R.string.port_scanner_potential)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.port_scanner_port_title, port.port, port.serviceName)) },
        text = {
            Column(modifier = Modifier.verticalScrollWithScrollbar(rememberScrollState())) {
                Text(stringResource(R.string.port_scanner_description), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text(text = description, style = MaterialTheme.typography.bodyMedium)

                info?.exposureNote?.let { note ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(stringResource(R.string.port_scanner_why_it_matters), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                    Text(note, style = MaterialTheme.typography.bodyMedium)
                    info.exposureRisk?.let { SeverityBadge(it) }
                }

                port.banner?.let { banner ->
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.port_scanner_banner),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { clipboard.setText(AnnotatedString(banner)) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.port_scanner_copy_banner), modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(text = banner, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }

                if (port.vulnerabilities.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(stringResource(R.string.port_scanner_vulnerabilities), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                    port.vulnerabilities.sortedByDescending { it.severity.ordinal }.forEach { vuln ->
                        val annotatedLink = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = MaterialTheme.colorScheme.primary,
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.Bold
                                )
                            ) { append(vuln.cveId) }
                            if (!vuln.isConfirmed) append(" $potentialSuffix")
                            append(": ${vuln.description}")
                        }
                        Spacer(Modifier.height(6.dp))
                        SeverityBadge(vuln.severity)
                        Text(
                            text = annotatedLink,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                uriHandler.openUri("https://nvd.nist.gov/vuln/detail/${vuln.cveId}")
                            }
                        )
                    }

                    if (port.vulnerabilities.any { !it.isConfirmed }) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.port_scanner_potential_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (url != null) {
                Button(onClick = { uriHandler.openUri(url) }) { Text(stringResource(R.string.port_scanner_open_in_browser)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

@Composable
private fun getServiceDescription(port: Int, serviceName: String): String = when {
    serviceName.contains("http", ignoreCase = true) -> stringResource(R.string.port_scanner_desc_web)
    else -> stringResource(R.string.port_scanner_desc_generic, port)
}

@Composable
fun SeverityBadge(severity: RiskLevel) {
    val color = when (severity) {
        RiskLevel.LOW -> Color(0xFF4CAF50)
        RiskLevel.MEDIUM -> Color(0xFFFFC107)
        RiskLevel.HIGH -> Color(0xFFFF9800)
        RiskLevel.CRITICAL -> Color(0xFFF44336)
    }
    Box(
        modifier = Modifier
            .padding(top = 4.dp)
            .background(color = color.copy(alpha = 0.2f), shape = MaterialTheme.shapes.small)
    ) {
        Text(
            text = when (severity) {
                RiskLevel.LOW -> stringResource(R.string.severity_low)
                RiskLevel.MEDIUM -> stringResource(R.string.severity_medium)
                RiskLevel.HIGH -> stringResource(R.string.severity_high)
                RiskLevel.CRITICAL -> stringResource(R.string.severity_critical)
            },
            color = color,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            fontWeight = FontWeight.Bold
        )
    }
}
