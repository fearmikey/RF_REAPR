package com.fearmikey.rf_reapr.ui.report

import android.content.Intent
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.fearmikey.rf_reapr.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportBuilderScreen(
    viewModel: ReportBuilderViewModel,
    autoGenerate: Boolean = false,
    startTime: Long? = null,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    var showProjectMenu by remember { mutableStateOf(false) }

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbar.showSnackbar(resources.getString(R.string.report_generate_failed, it))
            viewModel.clearResult()
        }
    }

    LaunchedEffect(Unit) {
        if (autoGenerate) {
            viewModel.autoSelectAndGenerate(startTime = startTime)
        }
    }

    LaunchedEffect(state.generatedUri) {
        state.generatedUri?.let { uri ->
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, if (uri.toString().endsWith(".pdf")) "application/pdf" else "application/vnd.openxmlformats-officedocument.wordprocessingml.document")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, resources.getString(R.string.report_open_chooser)))
            viewModel.clearResult()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.report_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        ScrollbarLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.report_details),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }

            item {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = { viewModel.updateTitle(it) },
                    label = { Text(stringResource(R.string.report_report_title)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                OutlinedTextField(
                    value = state.auditorName,
                    onValueChange = { viewModel.updateAuditorName(it) },
                    label = { Text(stringResource(R.string.report_auditor_name)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                OutlinedTextField(
                    value = state.executiveSummary,
                    onValueChange = { viewModel.updateSummary(it) },
                    label = { Text(stringResource(R.string.report_executive_summary)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4
                )
            }

            item { SectionHeader(stringResource(R.string.report_section_engagement), Icons.Default.Work) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box {
                        OutlinedButton(onClick = { showProjectMenu = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(state.projectFilterName ?: stringResource(R.string.report_all_data), modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(expanded = showProjectMenu, onDismissRequest = { showProjectMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.report_all_data)) },
                                onClick = { showProjectMenu = false; viewModel.setProjectFilter(null) }
                            )
                            state.availableProjects.forEach { project ->
                                DropdownMenuItem(
                                    text = { Text(project.project.name) },
                                    onClick = { showProjectMenu = false; viewModel.setProjectFilter(project.project.id) }
                                )
                            }
                        }
                    }
                    Text(
                        if (state.projectFilterId != null) stringResource(R.string.report_limited_to_project)
                        else stringResource(R.string.report_all_projects_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item { SectionHeader(stringResource(R.string.label_findings), Icons.Default.BugReport) }
            item {
                val counts = riskLevelSummary(state.reportFindings)
                SelectionItem(
                    title = stringResource(R.string.report_include_findings, state.reportFindings.size),
                    subtitle = if (state.reportFindings.isEmpty()) stringResource(R.string.report_no_findings) else counts,
                    isSelected = state.includeFindings,
                    onToggle = { viewModel.setIncludeFindings(!state.includeFindings) }
                )
            }
            item {
                SelectionItem(
                    title = stringResource(R.string.report_include_resolved),
                    subtitle = stringResource(R.string.report_include_resolved_more, state.availableFindings.size - state.reportFindings.size),
                    isSelected = state.includeResolvedFindings,
                    onToggle = { viewModel.setIncludeResolvedFindings(!state.includeResolvedFindings) }
                )
            }

            // SECTIONS
            item { SectionHeader(stringResource(R.string.report_section_network_scans), Icons.Default.Router) }
            items(state.availableScans) { scan ->
                SelectionItem(
                    title = scan.networkName ?: stringResource(R.string.report_unknown_network),
                    subtitle = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(scan.timestamp)),
                    isSelected = scan.id in state.selectedScanIds,
                    onToggle = { viewModel.toggleScan(scan.id) }
                )
            }

            item { SectionHeader(stringResource(R.string.report_section_wifi), Icons.Default.Wifi) }
            items(state.availableWifiScans) { scan ->
                SelectionItem(
                    title = scan.summary,
                    subtitle = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(scan.timestamp)),
                    isSelected = scan.id in state.selectedWifiScanIds,
                    onToggle = { viewModel.toggleWifiScan(scan.id) }
                )
            }

            item { SectionHeader(stringResource(R.string.report_section_bluetooth), Icons.Default.Bluetooth) }
            items(state.availableBleScans) { scan ->
                SelectionItem(
                    title = scan.summary,
                    subtitle = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(scan.timestamp)),
                    isSelected = scan.id in state.selectedBleScanIds,
                    onToggle = { viewModel.toggleBleScan(scan.id) }
                )
            }

            item { SectionHeader(stringResource(R.string.report_section_iperf), Icons.Default.NetworkPing) }
            items(state.availableIperfTests) { test ->
                SelectionItem(
                    title = test.summary,
                    subtitle = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(test.timestamp)),
                    isSelected = test.id in state.selectedIperfTestIds,
                    onToggle = { viewModel.toggleIperfTest(test.id) }
                )
            }

            item { SectionHeader(stringResource(R.string.report_section_snmp), Icons.Default.Router) }
            items(state.availableSnmpResults) { result ->
                SelectionItem(
                    title = result.summary,
                    subtitle = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(result.timestamp)),
                    isSelected = result.id in state.selectedSnmpLogIds,
                    onToggle = { viewModel.toggleSnmpResult(result.id) }
                )
            }

            item { SectionHeader(stringResource(R.string.report_section_external_recon), Icons.Default.Language) }
            items(state.availableExternalRecon) { result ->
                SelectionItem(
                    title = result.summary,
                    subtitle = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(result.timestamp)),
                    isSelected = result.id in state.selectedExternalReconIds,
                    onToggle = { viewModel.toggleExternalRecon(result.id) }
                )
            }

            item { SectionHeader(stringResource(R.string.report_section_evidence_projects), Icons.Default.PhotoLibrary) }
            items(state.availableProjects) { project ->
                SelectionItem(
                    title = project.project.name,
                    subtitle = project.project.description,
                    isSelected = project.project.id in state.selectedProjectIds,
                    onToggle = { viewModel.toggleProject(project.project.id) }
                )
            }

            item { SectionHeader(stringResource(R.string.report_section_compliance), Icons.AutoMirrored.Filled.Assignment) }
            items(state.availableCompliance) { framework ->
                SelectionItem(
                    title = framework.framework.title,
                    subtitle = stringResource(R.string.report_audit_status_for, framework.framework.name),
                    isSelected = framework.framework.name in state.selectedComplianceIds,
                    onToggle = { viewModel.toggleCompliance(framework.framework.name) }
                )
            }

            item { SectionHeader(stringResource(R.string.report_section_event_logs), Icons.AutoMirrored.Filled.List) }
            items(state.availableLogs) { log ->
                SelectionItem(
                    title = "${log.type}: ${log.summary}",
                    subtitle = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp)),
                    isSelected = log.id in state.selectedLogIds,
                    onToggle = { viewModel.toggleLog(log.id) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Button(
                        onClick = { viewModel.generateReport(ReportFormat.PDF) },
                        modifier = Modifier.weight(1f),
                        enabled = !state.isGenerating
                    ) {
                        if (state.isGenerating) CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        else Text(stringResource(R.string.report_export_pdf))
                    }
                    Button(
                        onClick = { viewModel.generateReport(ReportFormat.DOCX) },
                        modifier = Modifier.weight(1f),
                        enabled = !state.isGenerating,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                    ) {
                        if (state.isGenerating) CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        else Text(stringResource(R.string.report_export_word))
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

/** "2 CRITICAL · 1 HIGH · 4 LOW" (severities with no findings are left out). */
private fun riskLevelSummary(findings: List<com.fearmikey.rf_reapr.domain.model.Finding>): String =
    com.fearmikey.rf_reapr.domain.model.RiskLevel.entries.reversed()
        .map { level -> level to findings.count { it.severity == level } }
        .filter { it.second > 0 }
        .joinToString(" · ") { (level, count) -> "$count ${level.name}" }

@Composable
fun SectionHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SelectionItem(
    title: String,
    subtitle: String,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        onClick = onToggle,
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .padding(12.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = isSelected, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
            }
        }
    }
}
