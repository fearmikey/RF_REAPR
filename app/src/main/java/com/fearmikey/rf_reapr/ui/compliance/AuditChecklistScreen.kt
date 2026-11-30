package com.fearmikey.rf_reapr.ui.compliance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.ComplianceControl
import com.fearmikey.rf_reapr.domain.model.ComplianceStatus
import com.fearmikey.rf_reapr.domain.model.Finding
import com.fearmikey.rf_reapr.ui.theme.RF_REAPRTheme
import com.fearmikey.rf_reapr.util.AuditExporter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuditChecklistScreen(
    frameworkId: String,
    viewModel: ComplianceViewModel,
    onBack: () -> Unit
) {
    val controls by viewModel.controls.collectAsStateWithLifecycle()
    val findingsByControl by viewModel.findingsByControl.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showExportDialog by remember { mutableStateOf(false) }

    val textExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.use { stream ->
                val report = AuditExporter.generateTextReport(frameworkId, controls)
                stream.write(report.toByteArray())
            }
        }
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.use { stream ->
                AuditExporter.generatePdfReport(stream, frameworkId, controls)
            }
        }
    }

    LaunchedEffect(frameworkId) {
        viewModel.loadControls(frameworkId)
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text(stringResource(R.string.audit_checklist_export_title)) },
            text = { Text(stringResource(R.string.audit_checklist_export_body, frameworkId)) },
            confirmButton = {
                TextButton(onClick = {
                    showExportDialog = false
                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                    pdfExportLauncher.launch("${frameworkId}_Audit_Report_$timestamp.pdf")
                }) {
                    Text(stringResource(R.string.audit_checklist_pdf_report))
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExportDialog = false
                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                    textExportLauncher.launch("${frameworkId}_Audit_Report_$timestamp.txt")
                }) {
                    Text(stringResource(R.string.audit_checklist_text_file))
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.audit_checklist_title, frameworkId)) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = controls,
                key = { it.id }
            ) { control ->
                ControlItem(
                    control = control,
                    relatedFindings = findingsByControl[control.id].orEmpty(),
                    onApplySuggestion = { notes ->
                        viewModel.updateControlStatus(control.id, frameworkId, ComplianceStatus.NON_COMPLIANT, notes)
                    },
                    onStatusChange = { newStatus ->
                        viewModel.updateControlStatus(control.id, frameworkId, newStatus, control.notes)
                    },
                    onNotesChange = { newNotes ->
                        viewModel.updateControlStatus(control.id, frameworkId, control.status, newNotes)
                    }
                )
            }

            item {
                Button(
                    onClick = { showExportDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.audit_checklist_export_title))
                }
            }
        }
    }
}

@Composable
private fun complianceStatusText(status: ComplianceStatus): String = stringResource(
    when (status) {
        ComplianceStatus.COMPLIANT -> R.string.audit_checklist_status_compliant
        ComplianceStatus.NON_COMPLIANT -> R.string.audit_checklist_status_non_compliant
        ComplianceStatus.NONE -> R.string.audit_checklist_status_not_audited
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ControlItem(
    control: ComplianceControl,
    onStatusChange: (ComplianceStatus) -> Unit,
    onNotesChange: (String) -> Unit,
    /** Findings in the active project that are evidence against this control. */
    relatedFindings: List<Finding> = emptyList(),
    /** Marks the control non-compliant with the given notes (the user's explicit choice). */
    onApplySuggestion: (String) -> Unit = {}
) {
    // Keyed on the stored notes too, so applying a suggestion refreshes the field.
    var notes by remember(control.id, control.notes) { mutableStateOf(control.notes) }
    var expanded by remember { mutableStateOf(false) }
    var showFindings by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 1. Control Header (ID, Name, Description)
            Text(
                text = control.id,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = control.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = control.description,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth()
            )

            if (relatedFindings.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    onClick = { showFindings = !showFindings },
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            pluralStringResource(
                                if (showFindings) R.plurals.audit_checklist_gap else R.plurals.audit_checklist_gap_tap,
                                relatedFindings.size,
                                relatedFindings.size
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        if (showFindings) {
                            relatedFindings.take(8).forEach { f ->
                                Text(
                                    stringResource(R.string.audit_checklist_finding_line, f.severity.name, f.title, f.target),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            if (relatedFindings.size > 8) {
                                Text(
                                    stringResource(R.string.audit_checklist_more_findings, relatedFindings.size - 8),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            if (control.status != ComplianceStatus.NON_COMPLIANT) {
                                TextButton(onClick = {
                                    val summary = "Findings: " + relatedFindings.take(8).joinToString("; ") { "${it.title} (${it.target})" }
                                    onApplySuggestion(listOf(control.notes, summary).filter { it.isNotBlank() }.joinToString("\n"))
                                }) { Text(stringResource(R.string.audit_checklist_mark_non_compliant)) }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. Status Dropdown (Below description, aligned to the end)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                    modifier = Modifier.width(180.dp)
                ) {
                    OutlinedTextField(
                        value = complianceStatusText(control.status),
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text(stringResource(R.string.label_status), style = MaterialTheme.typography.labelSmall) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = when(control.status) {
                                ComplianceStatus.COMPLIANT -> Color(0xFF00E676)
                                ComplianceStatus.NON_COMPLIANT -> Color(0xFFEF5350)
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            unfocusedTextColor = when(control.status) {
                                ComplianceStatus.COMPLIANT -> Color(0xFF00E676)
                                ComplianceStatus.NON_COMPLIANT -> Color(0xFFEF5350)
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                        ),
                        modifier = Modifier.menuAnchor(),
                        textStyle = MaterialTheme.typography.bodySmall
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        ComplianceStatus.entries.forEach { status ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = complianceStatusText(status),
                                        color = when(status) {
                                            ComplianceStatus.COMPLIANT -> Color(0xFF00E676)
                                            ComplianceStatus.NON_COMPLIANT -> Color(0xFFEF5350)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                onClick = {
                                    onStatusChange(status)
                                    expanded = false
                                }
                            )
                        }
                    }
                }
            }

            // 3. Auditor Notes
            if (control.status != ComplianceStatus.NONE) {
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = notes,
                    onValueChange = {
                        notes = it
                        onNotesChange(it)
                    },
                    label = { Text(stringResource(R.string.audit_checklist_notes_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodySmall,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrect = true
                    )
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ControlItemPreview() {
    RF_REAPRTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            ControlItem(
                control = ComplianceControl("NIST-3.1.1", "NIST", "Access Control Policy", "Establish and maintain an access control policy.", status = ComplianceStatus.COMPLIANT, notes = "Policy is documented in Sharepoint."),
                onStatusChange = {},
                onNotesChange = {}
            )
            Spacer(modifier = Modifier.height(16.dp))
            ControlItem(
                control = ComplianceControl("NIST-3.1.2", "NIST", "Account Management", "Manage information system accounts.", status = ComplianceStatus.NONE),
                onStatusChange = {},
                onNotesChange = {}
            )
        }
    }
}
