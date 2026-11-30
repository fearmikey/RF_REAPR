package com.fearmikey.rf_reapr.ui.audit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.AuditRunFinding
import com.fearmikey.rf_reapr.domain.service.AuditRunDiff
import com.fearmikey.rf_reapr.ui.components.exportFileName
import com.fearmikey.rf_reapr.ui.components.writeTextToUri
import com.fearmikey.rf_reapr.ui.scanner.SeverityBadge
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Past Audit Mode runs of the active project, each compared with the one before it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditHistoryScreen(
    viewModel: AuditHistoryViewModel,
    onOpenLogs: () -> Unit,
    onOpenRecycleBin: () -> Unit = {},
    onBack: () -> Unit
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val projectName by viewModel.projectName.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var expandedId by remember { mutableStateOf<Long?>(null) }
    var pendingExport by remember { mutableStateOf<AuditHistoryEntry?>(null) }
    var confirmDelete by remember { mutableStateOf<AuditHistoryEntry?>(null) }
    val reportExportedText = stringResource(R.string.audit_history_report_exported)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val entry = pendingExport
        pendingExport = null
        if (uri != null && entry != null) {
            scope.launch { snackbar.showSnackbar(writeTextToUri(context, uri, viewModel.reportFor(entry)) ?: reportExportedText) }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.audit_history_title))
                        Text(
                            projectName ?: stringResource(R.string.audit_history_no_active_project),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back)) }
                },
                actions = {
                    IconButton(onClick = onOpenLogs) { Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = stringResource(R.string.audit_history_raw_logs)) }
                    IconButton(onClick = onOpenRecycleBin) { Icon(Icons.Default.DeleteSweep, contentDescription = stringResource(R.string.audit_history_recycle_bin)) }
                }
            )
        }
    ) { padding ->
        ScrollbarLazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (entries.isEmpty()) {
                item(key = "empty") {
                    Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.audit_history_empty_title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.audit_history_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(entries, key = { it.run.id }) { entry ->
                val run = entry.run
                val expanded = expandedId == run.id
                Card(Modifier.fillMaxWidth().animateContentSize().clickable { expandedId = if (expanded) null else run.id }) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SmallGrade(run.grade)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    SimpleDateFormat("EEE d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(run.finishedAt)),
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    listOfNotNull(
                                        stringResource(R.string.audit_history_score, run.score),
                                        pluralStringResource(R.plurals.audit_history_findings_count, run.findings.size, run.findings.size),
                                        pluralStringResource(R.plurals.audit_history_checks_count, run.checks.size, run.checks.size),
                                        pluralStringResource(R.plurals.audit_history_hosts_count, run.hostCount, run.hostCount).takeIf { run.hostCount > 0 },
                                        stringResource(R.string.audit_history_incomplete).takeIf { !run.completed }
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                run.networkLabel?.let {
                                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        Text(
                            entry.diff?.let { stringResource(R.string.audit_history_since_previous_summary, it.summary()) } ?: stringResource(R.string.audit_history_first_audit),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (expanded) {
                            entry.diff?.let { AuditDiffDetails(it) }
                                ?: run.findings.takeIf { it.isNotEmpty() }?.let { DiffSection(stringResource(R.string.label_findings), it, MaterialTheme.colorScheme.onSurface) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = {
                                    pendingExport = entry
                                    exportLauncher.launch(exportFileName(projectName ?: "rf-reapr", "audit", "md"))
                                }) {
                                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.audit_history_export_report))
                                }
                                TextButton(onClick = { confirmDelete = entry }) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDelete?.let { entry ->
        val movedToBinText = stringResource(R.string.audit_history_moved_to_bin)
        val undoText = stringResource(R.string.action_undo)
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.audit_history_delete_title)) },
            text = {
                Text(stringResource(R.string.audit_history_delete_message))
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    viewModel.delete(entry.run)
                    scope.launch {
                        val result = snackbar.showSnackbar(
                            message = movedToBinText,
                            actionLabel = undoText,
                            duration = SnackbarDuration.Short
                        )
                        if (result == SnackbarResult.ActionPerformed) viewModel.restore(entry.run)
                    }
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

/** "Since the previous audit" card shown on the Audit Mode result screen. */
@Composable
fun AuditComparisonCard(diff: AuditRunDiff.Result, modifier: Modifier = Modifier) {
    var expanded by remember(diff.latest.id) { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth().animateContentSize().clickable { expanded = !expanded },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.audit_history_since_previous), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                stringResource(
                    R.string.audit_history_compared_with,
                    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(diff.previous.finishedAt)),
                    diff.summary()
                ),
                style = MaterialTheme.typography.bodySmall
            )
            if (expanded) AuditDiffDetails(diff)
            else if (diff.newFindings.isNotEmpty() || diff.resolved.isNotEmpty() || diff.notRetested.isNotEmpty()) {
                Text(stringResource(R.string.audit_history_tap_for_details), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

@Composable
private fun AuditDiffDetails(diff: AuditRunDiff.Result) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DiffSection(stringResource(R.string.audit_history_resolved), diff.resolved, Color(0xFF2E7D32))
        DiffSection(stringResource(R.string.audit_history_new), diff.newFindings, MaterialTheme.colorScheme.error)
        DiffSection(stringResource(R.string.audit_history_still_present), diff.persisting, MaterialTheme.colorScheme.onSurface)
        DiffSection(stringResource(R.string.audit_history_not_retested), diff.notRetested, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DiffSection(title: String, items: List<AuditRunFinding>, color: Color) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.audit_history_section_title, title, items.size), style = MaterialTheme.typography.labelLarge, color = color)
        items.take(MAX_DIFF_ROWS).forEach { f ->
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SeverityBadge(f.severity)
                Column {
                    Text(f.title, style = MaterialTheme.typography.bodySmall)
                    Text(
                        f.target, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (items.size > MAX_DIFF_ROWS) {
            Text(
                stringResource(R.string.audit_history_and_more, items.size - MAX_DIFF_ROWS),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SmallGrade(grade: String) {
    val color = when (grade) {
        "A" -> Color(0xFF4CAF50)
        "B" -> Color(0xFF8BC34A)
        "C" -> Color(0xFFFFC107)
        "D" -> Color(0xFFFF9800)
        else -> Color(0xFFF44336)
    }
    Surface(color = color.copy(alpha = 0.15f), shape = MaterialTheme.shapes.small, modifier = Modifier.size(44.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(grade, color = color, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
        }
    }
}

private const val MAX_DIFF_ROWS = 15
