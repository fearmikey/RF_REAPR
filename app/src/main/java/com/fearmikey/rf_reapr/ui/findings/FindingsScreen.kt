package com.fearmikey.rf_reapr.ui.findings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import com.fearmikey.rf_reapr.ui.components.verticalScrollWithScrollbar
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.fearmikey.rf_reapr.domain.service.ComplianceMapper
import com.fearmikey.rf_reapr.domain.service.CvssCalculator
import com.fearmikey.rf_reapr.domain.service.CweCatalog
import com.fearmikey.rf_reapr.ui.compliance.EvidenceIntegrityRow
import java.io.File
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.fearmikey.rf_reapr.R
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.domain.model.Finding
import com.fearmikey.rf_reapr.domain.model.FindingStatus
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import com.fearmikey.rf_reapr.ui.components.ExportFormat
import com.fearmikey.rf_reapr.ui.components.exportFileName
import com.fearmikey.rf_reapr.ui.components.writeTextToUri
import com.fearmikey.rf_reapr.ui.scanner.SeverityBadge
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindingsScreen(
    viewModel: FindingsViewModel,
    /** Opens another screen (re-testing a finding in the tool that produced it). */
    onNavigate: (String) -> Unit = {},
    onBack: () -> Unit
) {
    val findings by viewModel.findings.collectAsStateWithLifecycle()
    val allFindings by viewModel.all.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val total by viewModel.totalCount.collectAsStateWithLifecycle()
    val projectName by viewModel.projectName.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var selectedId by remember { mutableStateOf<Long?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var pendingExport by remember { mutableStateOf<ExportFormat?>(null) }
    var showOverflow by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val openTool: (String) -> Unit = { route ->
        selectedId = null
        onNavigate(route)
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        val format = pendingExport
        pendingExport = null
        if (uri != null && format != null) {
            scope.launch {
                val error = writeTextToUri(context, uri, viewModel.buildExport(format))
                snackbar.showSnackbar(error ?: resources.getString(R.string.findings_exported, format.label))
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.label_findings))
                        Text(
                            projectName ?: stringResource(R.string.findings_no_active_project),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back)) }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showExportMenu = true }) { Icon(Icons.Default.FileDownload, contentDescription = stringResource(R.string.action_export)) }
                        DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                            ExportFormat.entries.forEach { format ->
                                DropdownMenuItem(text = { Text(format.label) }, onClick = {
                                    showExportMenu = false
                                    pendingExport = format
                                    exportLauncher.launch(exportFileName(projectName ?: "rf-reapr", format.fileSuffix, format.extension))
                                })
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { showOverflow = true }) { Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_more_options)) }
                        DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.findings_clear_all)) },
                                leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
                                enabled = total > 0,
                                onClick = { showOverflow = false; confirmClear = true }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.findings_add_finding)) }
            )
        }
    ) { padding ->
      BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
        // Tablets, unfolded foldables and desktop windows get list + detail side by side.
        val twoPane = maxWidth >= 840.dp
        val selected = allFindings.firstOrNull { it.id == selectedId }
        Row(Modifier.fillMaxSize()) {
        ScrollbarLazyColumn(
            modifier = if (twoPane) Modifier.weight(0.42f).fillMaxHeight() else Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedTextField(
                        value = filter.query,
                        onValueChange = viewModel::setQuery,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.findings_search_placeholder)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RiskLevel.entries.reversed().forEach { sev ->
                            FilterChip(selected = sev in filter.severities, onClick = { viewModel.toggleSeverity(sev) }, label = { Text(sev.name) })
                        }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FindingStatus.entries.forEach { st ->
                            FilterChip(selected = st in filter.statuses, onClick = { viewModel.toggleStatus(st) }, label = { Text(st.label) })
                        }
                    }
                    Text(
                        stringResource(R.string.findings_showing, findings.size, total),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (findings.isEmpty()) {
                item(key = "empty") {
                    Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(if (total == 0) R.string.findings_empty_none else R.string.findings_empty_filtered), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(R.string.findings_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            items(findings, key = { it.id }) { f -> FindingRow(f, selected = twoPane && f.id == selectedId) { selectedId = f.id } }
        }
        if (twoPane) {
            VerticalDivider()
            Box(Modifier.weight(0.58f).fillMaxHeight()) {
                if (selected == null) {
                    Text(
                        stringResource(R.string.findings_select_hint),
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    FindingDetail(
                        finding = selected,
                        viewModel = viewModel,
                        onDeleted = { selectedId = null },
                        onOpenTool = openTool,
                        modifier = Modifier.fillMaxSize().verticalScrollWithScrollbar(rememberScrollState()).padding(20.dp)
                    )
                }
            }
        }
        }
        if (!twoPane && selected != null) {
            ModalBottomSheet(onDismissRequest = { selectedId = null }) {
                FindingDetail(
                    finding = selected,
                    viewModel = viewModel,
                    onDeleted = { selectedId = null },
                    onOpenTool = openTool,
                    modifier = Modifier.fillMaxWidth().verticalScrollWithScrollbar(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp)
                )
            }
        }
      }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            icon = { Icon(Icons.Default.DeleteSweep, contentDescription = null) },
            title = { Text(stringResource(R.string.findings_clear_title)) },
            text = {
                Text(
                    if (projectName != null) stringResource(R.string.findings_clear_body_project, total, projectName!!)
                    else stringResource(R.string.findings_clear_body_no_project, total)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        selectedId = null
                        viewModel.clearAll()
                        scope.launch { snackbar.showSnackbar(resources.getString(R.string.findings_cleared)) }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.findings_delete_all)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    if (showAdd) {
        AddFindingDialog(
            onDismiss = { showAdd = false },
            onAdd = { title, target, sev, detail, fix ->
                viewModel.addManual(title, target, sev, detail, fix)
                showAdd = false
            }
        )
    }
}

@Composable
private fun FindingRow(f: Finding, selected: Boolean = false, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = if (selected) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else CardDefaults.cardColors()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SeverityBadge(f.severity)
                Text(f.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
            Text(f.target, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            Text(
                stringResource(R.string.findings_row_meta, f.tool, f.status.label, f.occurrences, formatTime(f.lastSeen)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Detail of one finding: shown in a bottom sheet on phones and in the side pane on wide windows. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FindingDetail(
    finding: Finding,
    viewModel: FindingsViewModel,
    onDeleted: () -> Unit,
    onOpenTool: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val retest = remember(finding.id, finding.tool, finding.target) { FindingRetest.forFinding(finding) }
    val retestRoute = remember(retest) { retest?.let { FindingRetest.route(it) } }
    val onStatus: (FindingStatus) -> Unit = { viewModel.setStatus(finding, it) }
    val onNotes: (String) -> Unit = { viewModel.setNotes(finding, it) }
    val onDelete: () -> Unit = { viewModel.delete(finding); onDeleted() }
    val evidence by remember(finding.id) { viewModel.evidenceFor(finding.id) }.collectAsStateWithLifecycle(emptyList())
    val candidates by viewModel.candidateEvidence.collectAsStateWithLifecycle()
    val controls = remember(finding.tool, finding.title) { ComplianceMapper.controlIds(finding) }
    var showEvidencePicker by remember { mutableStateOf(false) }

    var notes by remember(finding.id) { mutableStateOf(finding.notes.orEmpty()) }
    var confirmDelete by remember { mutableStateOf(false) }
    // Unsaved notes are kept when the sheet is dismissed or another finding is selected.
    val latestNotes by rememberUpdatedState(notes)
    val savedNotes by rememberUpdatedState(finding.notes.orEmpty())
    DisposableEffect(finding.id) {
        onDispose { if (latestNotes != savedNotes) viewModel.setNotes(finding, latestNotes) }
    }
    run {
        Column(
            modifier,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SeverityBadge(finding.severity)
                Text(finding.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(finding.target, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(R.string.findings_detail_meta, finding.tool, formatTime(finding.firstSeen), formatTime(finding.lastSeen), finding.occurrences),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (finding.detail.isNotBlank()) Text(finding.detail, style = MaterialTheme.typography.bodyMedium)
                    finding.remediation?.let {
                        Text(stringResource(R.string.label_remediation), style = MaterialTheme.typography.labelLarge)
                        Text(it, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Text(stringResource(R.string.label_status), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FindingStatus.entries.forEach { st ->
                    FilterChip(selected = finding.status == st, onClick = { onStatus(st) }, label = { Text(st.label) })
                }
            }
            val retestTool = retest?.tool
            if (retest != null && retestRoute != null && retestTool != null) {
                val toolName = stringResource(retestTool.nameRes)
                OutlinedButton(onClick = { onOpenTool(retestRoute) }) {
                    Icon(Icons.Default.Replay, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(if (retest.target != null) R.string.findings_retest_with else R.string.findings_open_tool, toolName))
                }
                Text(
                    stringResource(R.string.findings_retest_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (controls.isNotEmpty()) {
                Text(stringResource(R.string.findings_related_controls), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    controls.forEach { id -> SuggestionChip(onClick = {}, label = { Text(id) }) }
                }
            }
            ClassificationEditor(finding = finding, onSave = { vector, cwe -> viewModel.setClassification(finding, vector, cwe) })
            Text(stringResource(R.string.findings_evidence_count, evidence.size), style = MaterialTheme.typography.labelLarge)
            if (evidence.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(evidence, key = { it.id }) { item ->
                        Column(Modifier.width(132.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box {
                                AsyncImage(
                                    model = File(item.filePath),
                                    contentDescription = item.notes.ifBlank { stringResource(R.string.findings_evidence_photo) },
                                    modifier = Modifier.size(132.dp).clip(MaterialTheme.shapes.small),
                                    contentScale = ContentScale.Crop
                                )
                                FilledTonalIconButton(
                                    onClick = { viewModel.detachEvidence(item) },
                                    modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(28.dp)
                                ) { Icon(Icons.Default.LinkOff, contentDescription = stringResource(R.string.findings_detach_evidence), modifier = Modifier.size(16.dp)) }
                            }
                            EvidenceIntegrityRow(evidence = item, verify = viewModel::verifyIntegrity)
                        }
                    }
                }
            }
            OutlinedButton(onClick = { showEvidencePicker = true }) {
                Icon(Icons.Default.AttachFile, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.findings_attach_evidence))
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.findings_auditor_notes)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onNotes(notes) }, enabled = notes != finding.notes.orEmpty()) { Text(stringResource(R.string.findings_save_notes)) }
                TextButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.action_delete))
                }
            }
        }
    }
    if (showEvidencePicker) {
        val attachedIds = evidence.map { it.id }.toSet()
        val available = candidates.filter { it.id !in attachedIds }
        AlertDialog(
            onDismissRequest = { showEvidencePicker = false },
            title = { Text(stringResource(R.string.findings_attach_evidence)) },
            text = {
                if (available.isEmpty()) {
                    Text(stringResource(R.string.findings_no_other_evidence))
                } else {
                    ScrollbarLazyVerticalGrid(
                        columns = GridCells.Adaptive(96.dp),
                        modifier = Modifier.heightIn(max = 420.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(available, key = { it.id }) { item ->
                            Box(Modifier.clickable { viewModel.attachEvidence(item, finding); showEvidencePicker = false }) {
                                AsyncImage(
                                    model = File(item.filePath),
                                    contentDescription = item.notes.ifBlank { stringResource(R.string.findings_evidence_photo) },
                                    modifier = Modifier.aspectRatio(1f).clip(MaterialTheme.shapes.small),
                                    contentScale = ContentScale.Crop
                                )
                                if (item.findingId != null) {
                                    // Attaching moves the photo: an item documents one finding at a time.
                                    Icon(
                                        Icons.Default.Link,
                                        contentDescription = stringResource(R.string.findings_already_linked),
                                        modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp),
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showEvidencePicker = false }) { Text(stringResource(R.string.action_close)) } }
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.findings_delete_title)) },
            text = { Text(stringResource(R.string.findings_delete_body)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

/**
 * CVSS 3.1 base vector and CWE id of a finding. The score is computed from the vector as
 * the auditor types; it never changes the finding's severity, which stays the tool's (or
 * the auditor's) call.
 */
@Composable
private fun ClassificationEditor(finding: Finding, onSave: (vector: String, cwe: Int?) -> Unit) {
    var vector by remember(finding.id, finding.cvssVector) { mutableStateOf(finding.cvssVector.orEmpty()) }
    var cweText by remember(finding.id, finding.cwe) { mutableStateOf(finding.cwe?.toString().orEmpty()) }
    val parsed = remember(vector) { CvssCalculator.parse(vector) }
    val cwe = remember(cweText) { CweCatalog.parseId(cweText) }
    val vectorInvalid = vector.isNotBlank() && parsed == null
    val cweInvalid = cweText.isNotBlank() && cwe == null
    val changed = (parsed?.vector ?: vector.trim()) != finding.cvssVector.orEmpty() || cwe != finding.cwe

    Text(stringResource(R.string.findings_classification), style = MaterialTheme.typography.labelLarge)
    OutlinedTextField(
        value = vector,
        onValueChange = { vector = it },
        label = { Text(stringResource(R.string.findings_cvss_vector)) },
        placeholder = { Text("AV:N/AC:L/PR:N/UI:N/S:U/C:H/I:H/A:H") },
        singleLine = true,
        isError = vectorInvalid,
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        supportingText = {
            Text(
                when {
                    parsed != null -> stringResource(R.string.findings_cvss_score, "%.1f".format(Locale.US, parsed.score), parsed.rating)
                    vectorInvalid -> stringResource(R.string.findings_cvss_invalid)
                    else -> stringResource(R.string.findings_cvss_optional)
                }
            )
        },
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = cweText,
        onValueChange = { cweText = it },
        label = { Text(stringResource(R.string.findings_cwe)) },
        placeholder = { Text("319") },
        singleLine = true,
        isError = cweInvalid,
        supportingText = {
            Text(
                when {
                    cwe != null -> CweCatalog.name(cwe) ?: "CWE-$cwe"
                    cweInvalid -> stringResource(R.string.findings_cwe_invalid)
                    else -> stringResource(R.string.findings_cwe_optional)
                }
            )
        },
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedButton(
        onClick = { onSave(parsed?.vector.orEmpty(), cwe) },
        enabled = changed && !vectorInvalid && !cweInvalid
    ) { Text(stringResource(R.string.findings_save_classification)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddFindingDialog(onDismiss: () -> Unit, onAdd: (String, String, RiskLevel, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(RiskLevel.MEDIUM) }
    var detail by remember { mutableStateOf("") }
    var fix by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.findings_add_finding)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text(stringResource(R.string.findings_field_title)) }, singleLine = true)
                OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text(stringResource(R.string.findings_field_target)) }, singleLine = true)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RiskLevel.entries.reversed().forEach { sev ->
                        FilterChip(selected = severity == sev, onClick = { severity = sev }, label = { Text(sev.name) })
                    }
                }
                OutlinedTextField(value = detail, onValueChange = { detail = it }, label = { Text(stringResource(R.string.findings_field_details)) }, minLines = 2)
                OutlinedTextField(value = fix, onValueChange = { fix = it }, label = { Text(stringResource(R.string.findings_field_remediation)) })
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(title, target, severity, detail, fix) }, enabled = title.isNotBlank() && target.isNotBlank()) { Text(stringResource(R.string.action_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

private fun formatTime(ms: Long): String = SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(Date(ms))
