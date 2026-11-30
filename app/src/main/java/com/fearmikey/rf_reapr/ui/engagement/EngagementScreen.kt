package com.fearmikey.rf_reapr.ui.engagement

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.ReportScanSession
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import com.fearmikey.rf_reapr.ui.components.ExportFormat
import com.fearmikey.rf_reapr.ui.components.exportFileName
import com.fearmikey.rf_reapr.ui.components.writeTextToUri
import com.fearmikey.rf_reapr.ui.scanner.SeverityBadge
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun WorkspaceLink(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EngagementScreen(
    viewModel: EngagementViewModel,
    onOpenFindings: () -> Unit,
    onOpenBackup: () -> Unit,
    /** Navigates to another screen by route (timeline, audit history, known devices, report builder). */
    onNavigate: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val nmapLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(viewModel::importNmap)
    }
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val active by viewModel.activeProject.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val comparison by viewModel.comparison.collectAsStateWithLifecycle()
    val scopeDraft by viewModel.scopeDraft.collectAsStateWithLifecycle()
    val scopeInfo by viewModel.scopeInfo.collectAsStateWithLifecycle()
    val message by viewModel.messages.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var showNewProject by remember { mutableStateOf(false) }
    var confirmDeleteProject by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<ExportFormat?>(null) }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val format = pendingExport
        pendingExport = null
        if (uri != null && format != null) {
            scope.launch {
                val error = writeTextToUri(context, uri, viewModel.buildExport(format))
                viewModel.showMessage(error ?: resources.getString(R.string.engagement_exported, format.label))
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.engagement_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back)) }
                },
                actions = {
                    IconButton(onClick = { onNavigate(com.fearmikey.rf_reapr.ui.navigation.Screen.RecycleBin.route) }) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = stringResource(R.string.engagement_recycle_bin))
                    }
                }
            )
        }
    ) { padding ->
        ScrollbarLazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "project") {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.engagement_active_project), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ProjectPicker(
                            selectedName = active?.name ?: stringResource(R.string.engagement_none_unassigned),
                            options = listOf<Pair<String?, String>>(null to stringResource(R.string.engagement_none_unassigned)) + projects.map { it.id to it.name },
                            onSelect = viewModel::setActive
                        )
                        Text(
                            stringResource(R.string.engagement_project_help),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showNewProject = true }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.engagement_new_project))
                            }
                            if (active != null) {
                                OutlinedButton(
                                    onClick = { confirmDeleteProject = true },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.action_delete))
                                }
                            }
                        }
                    }
                }
            }

            active?.let { project ->
                item(key = "scope") {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(stringResource(R.string.engagement_authorized_scope), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            OutlinedTextField(
                                value = scopeDraft ?: project.scope,
                                onValueChange = viewModel::editScope,
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                                maxLines = 10,
                                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                                placeholder = { Text("10.0.0.0/24\nexample.com") },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                                supportingText = {
                                    Text(
                                        when {
                                            scopeInfo.invalidLines.isNotEmpty() -> stringResource(R.string.engagement_scope_cant_parse, scopeInfo.invalidLines.joinToString(" · "))
                                            scopeInfo.ruleCount == 0 -> stringResource(R.string.engagement_scope_none)
                                            else -> androidx.compose.ui.res.pluralStringResource(R.plurals.engagement_scope_entries, scopeInfo.ruleCount, scopeInfo.ruleCount)
                                        }
                                    )
                                },
                                isError = scopeInfo.invalidLines.isNotEmpty()
                            )
                            Text(stringResource(R.string.engagement_scope_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (scopeDraft != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = viewModel::saveScope) { Text(stringResource(R.string.engagement_save_scope)) }
                                    TextButton(onClick = viewModel::discardScopeEdit) { Text(stringResource(R.string.engagement_discard)) }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "summary") {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            stringResource(if (active == null) R.string.engagement_unassigned_work else R.string.engagement_summary),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RiskLevel.entries.reversed().forEach { sev ->
                                val n = stats.openBySeverity[sev] ?: 0
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    SeverityBadge(sev)
                                    Text(" $n", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Text(
                            if (active != null) stringResource(R.string.engagement_stats_with_evidence, stats.totalFindings, stats.scans, stats.logs, stats.evidence)
                            else stringResource(R.string.engagement_stats, stats.totalFindings, stats.scans, stats.logs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (active == null) {
                            Text(
                                stringResource(R.string.engagement_no_active_project),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(onClick = onOpenFindings, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.BugReport, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.engagement_review_findings))
                        }
                    }
                }
            }

            item(key = "workspace") {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.engagement_workspace), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        WorkspaceLink(Icons.Default.Timeline, stringResource(R.string.engagement_link_timeline), stringResource(R.string.engagement_link_timeline_desc)) {
                            onNavigate(com.fearmikey.rf_reapr.ui.navigation.Screen.Timeline.route)
                        }
                        WorkspaceLink(Icons.Default.History, stringResource(R.string.engagement_link_audit_history), stringResource(R.string.engagement_link_audit_history_desc)) {
                            onNavigate(com.fearmikey.rf_reapr.ui.navigation.Screen.AuditHistory.route)
                        }
                        WorkspaceLink(Icons.Default.VerifiedUser, stringResource(R.string.engagement_link_known_devices), stringResource(R.string.engagement_link_known_devices_desc)) {
                            onNavigate(com.fearmikey.rf_reapr.ui.navigation.Screen.KnownDevices.route)
                        }
                        WorkspaceLink(Icons.Default.Description, stringResource(R.string.engagement_link_report), stringResource(R.string.engagement_link_report_desc)) {
                            onNavigate(com.fearmikey.rf_reapr.ui.navigation.Screen.ReportBuilder.createRoute())
                        }
                        WorkspaceLink(
                            Icons.Default.UploadFile,
                            stringResource(if (importing) R.string.engagement_importing_nmap else R.string.engagement_import_nmap),
                            stringResource(R.string.engagement_import_nmap_desc),
                            enabled = !importing
                        ) {
                            // Nmap output has no dedicated MIME type; providers report text/xml, application/xml or octet-stream.
                            nmapLauncher.launch(arrayOf("text/xml", "application/xml", "application/octet-stream", "text/plain"))
                        }
                    }
                }
            }

            item(key = "export") {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.action_export), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(R.string.engagement_export_help),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ExportFormat.entries.forEach { format ->
                            TextButton(onClick = {
                                pendingExport = format
                                exportLauncher.launch(exportFileName(active?.name ?: "rf-reapr", format.fileSuffix, format.extension))
                            }) {
                                Icon(Icons.Default.FileDownload, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(format.label)
                            }
                        }
                    }
                }
            }

            item(key = "diff") {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.engagement_compare_scans), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        val diff = comparison
                        if (diff == null) {
                            Text(
                                stringResource(if (active != null) R.string.engagement_compare_hint_project else R.string.engagement_compare_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            SessionPicker(stringResource(R.string.engagement_baseline), diff.baseline, sessions) { viewModel.selectComparison(it, diff.latest.id) }
                            SessionPicker(stringResource(R.string.engagement_compare_with), diff.latest, sessions) { viewModel.selectComparison(diff.baseline.id, it) }
                            Text(
                                stringResource(R.string.engagement_diff_summary, diff.added.size, diff.removed.size, diff.unchangedCount),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            diff.added.forEach { HostLine("+", it, MaterialTheme.colorScheme.error) }
                            diff.removed.forEach { HostLine("−", it, MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
            }

            item(key = "backup") {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.engagement_protect_data), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            stringResource(R.string.engagement_protect_data_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = onOpenBackup) {
                            Icon(Icons.Default.Backup, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.engagement_backup_restore))
                        }
                    }
                }
            }
        }
    }

    val projectToDelete = active
    if (confirmDeleteProject && projectToDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteProject = false },
            title = { Text(stringResource(R.string.engagement_delete_title)) },
            text = {
                Text(stringResource(R.string.engagement_delete_body, projectToDelete.name))
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteActiveProject(); confirmDeleteProject = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteProject = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    if (showNewProject) {
        NewProjectDialog(
            onDismiss = { showNewProject = false },
            onCreate = { name, description, scopeText ->
                viewModel.createProject(name, description, scopeText)
                showNewProject = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProjectPicker(selectedName: String, options: List<Pair<String?, String>>, onSelect: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.engagement_project)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(id); expanded = false })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SessionPicker(label: String, selected: ReportScanSession, sessions: List<ReportScanSession>, onSelect: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = sessionLabel(selected),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            sessions.forEach { s ->
                DropdownMenuItem(text = { Text(sessionLabel(s)) }, onClick = { onSelect(s.id); expanded = false })
            }
        }
    }
}

@Composable
private fun sessionLabel(s: ReportScanSession): String =
    stringResource(
        R.string.engagement_session_label,
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(s.timestamp)),
        s.networkName ?: stringResource(R.string.engagement_session_network_fallback),
        s.nodes.size
    )

@Composable
private fun HostLine(prefix: String, host: DiffHost, color: androidx.compose.ui.graphics.Color) {
    Text(
        "$prefix ${host.ip}" + listOfNotNull(host.hostname, host.mac).joinToString(" · ", prefix = "  ").takeIf { it.isNotBlank() }.orEmpty(),
        style = MaterialTheme.typography.bodySmall,
        fontFamily = FontFamily.Monospace,
        color = color
    )
}

@Composable
private fun NewProjectDialog(onDismiss: () -> Unit, onCreate: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var scopeText by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.engagement_new_project)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                // Hardware Tab moves to the next field instead of typing a tab character
                // into the multi-line fields.
                modifier = Modifier.onPreviewKeyEvent { event ->
                    if (event.key != Key.Tab) return@onPreviewKeyEvent false
                    if (event.type == KeyEventType.KeyDown) focusManager.moveFocus(FocusDirection.Next)
                    true
                }
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.engagement_name)) }, singleLine = true)
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text(stringResource(R.string.engagement_client_description)) })
                OutlinedTextField(
                    value = scopeText,
                    onValueChange = { scopeText = it },
                    label = { Text(stringResource(R.string.engagement_scope_optional)) },
                    minLines = 2,
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    keyboard?.hide()
                    onCreate(name, description, scopeText)
                },
                enabled = name.isNotBlank()
            ) { Text(stringResource(R.string.engagement_create)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}
