package com.fearmikey.rf_reapr.ui.physical

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.HidPayload
import com.fearmikey.rf_reapr.domain.model.UsbDriveInfo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HidInjectorScreen(
    viewModel: HidInjectorViewModel,
    onBack: () -> Unit,
    onNavigateToAssets: () -> Unit
) {
    val scripts by viewModel.scripts.collectAsStateWithLifecycle()
    val currentScript by viewModel.currentScript.collectAsStateWithLifecycle()
    val scriptName by viewModel.scriptName.collectAsStateWithLifecycle()
    val isPassiveMode by viewModel.isPassiveMode.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val isFlashing by viewModel.isFlashing.collectAsStateWithLifecycle()

    val usbDrives by viewModel.usbDrives.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var showScriptList by remember { mutableStateOf(false) }
    var scriptToFlash by remember { mutableStateOf<HidPayload?>(null) }
    var showUsbDriveDialog by remember { mutableStateOf(false) }
    var showScriptBuilder by remember { mutableStateOf(false) }
    var pendingAccessDrive by remember { mutableStateOf<UsbDriveInfo?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let { viewModel.importScript(it, context) }
        }
    )

    val flashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
        onResult = { uri ->
            uri?.let { viewModel.flashScript(it, context) }
        }
    )

    val flashSavedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
        onResult = { uri ->
            uri?.let { 
                scriptToFlash?.let { payload ->
                    viewModel.flashSavedScript(payload, it, context)
                }
            }
        }
    )

    val requestDriveAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            val treeUri = result.data?.data
            val drive = pendingAccessDrive
            if (result.resultCode == Activity.RESULT_OK && treeUri != null && drive != null) {
                viewModel.onDriveAccessGranted(drive, treeUri)
            }
            pendingAccessDrive = null
        }
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.hid_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = { 
                        importLauncher.launch(arrayOf("text/plain", "application/octet-stream"))
                    }) {
                        Icon(Icons.Default.FileUpload, contentDescription = stringResource(R.string.action_import))
                    }
                    TextButton(onClick = { showScriptList = true }) {
                        Text(stringResource(R.string.hid_scripts), color = MaterialTheme.colorScheme.primary)
                    }
                    TextButton(onClick = onNavigateToAssets) {
                        Text(stringResource(R.string.hid_open_assets), color = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = { showUsbDriveDialog = true },
                        enabled = !isFlashing && currentScript.isNotBlank() && !isPassiveMode
                    ) {
                        Icon(
                            imageVector = Icons.Default.Usb,
                            contentDescription = stringResource(R.string.hid_cd_flash_to_usb),
                            tint = if (isFlashing || isPassiveMode) Color.Gray else MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            if (isPassiveMode) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Text(
                        stringResource(R.string.hid_passive_mode),
                        modifier = Modifier.padding(8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            OutlinedTextField(
                value = scriptName,
                onValueChange = { viewModel.onNameChange(it) },
                label = { Text(stringResource(R.string.hid_script_name)) },
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    IconButton(onClick = { viewModel.saveScript() }) {
                        Icon(Icons.Default.Save, contentDescription = stringResource(R.string.action_save))
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("DuckyScript", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { showScriptBuilder = true }) {
                    Icon(
                        Icons.Default.Build,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.hid_script_builder))
                }
            }

            OutlinedTextField(
                value = currentScript,
                onValueChange = { viewModel.onScriptChange(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                placeholder = { Text("STRING Hello World\nENTER") },
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
            )

            val lint = remember(currentScript) {
                com.fearmikey.rf_reapr.domain.service.DuckyScriptValidator.validate(currentScript)
            }
            if (currentScript.isNotBlank()) {
                val color = when {
                    lint.errors > 0 -> MaterialTheme.colorScheme.error
                    lint.warnings > 0 -> Color(0xFFFF9800)
                    else -> Color(0xFF4CAF50)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    buildString {
                        append(stringResource(R.string.hid_lint_commands, lint.commandCount, lint.estimatedDurationMs / 1000.0))
                        if (lint.errors > 0) append(" · " + pluralStringResource(R.plurals.hid_lint_errors, lint.errors, lint.errors))
                        if (lint.warnings > 0) append(" · " + pluralStringResource(R.plurals.hid_lint_warnings, lint.warnings, lint.warnings))
                        if (lint.errors == 0 && lint.warnings == 0) append(" · " + stringResource(R.string.hid_lint_valid))
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = color
                )
                lint.issues.take(5).forEach { issue ->
                    Text(
                        stringResource(R.string.hid_lint_line, issue.line, issue.message),
                        style = MaterialTheme.typography.bodySmall,
                        color = when (issue.level) {
                            com.fearmikey.rf_reapr.domain.service.LintLevel.ERROR -> MaterialTheme.colorScheme.error
                            com.fearmikey.rf_reapr.domain.service.LintLevel.WARNING -> Color(0xFFFF9800)
                            com.fearmikey.rf_reapr.domain.service.LintLevel.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(stringResource(R.string.hid_operation_logs), style = MaterialTheme.typography.titleMedium)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(8.dp)
            ) {
                ScrollbarLazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(logs) { log ->
                        Text(
                            log,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
                if (logs.isNotEmpty()) {
                    TextButton(
                        onClick = { viewModel.clearLogs() },
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text(stringResource(R.string.action_clear))
                    }
                }
            }
        }

        if (showScriptList) {
            AlertDialog(
                onDismissRequest = { showScriptList = false },
                title = { 
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.hid_saved_scripts))
                        IconButton(onClick = { 
                            importLauncher.launch(arrayOf("text/plain", "application/octet-stream"))
                            showScriptList = false
                        }) {
                            Icon(Icons.Default.FileUpload, contentDescription = stringResource(R.string.action_import))
                        }
                    }
                },
                text = {
                    if (scripts.isEmpty()) {
                        Text(stringResource(R.string.hid_no_scripts))
                    } else {
                        ScrollbarLazyColumn {
                            items(scripts) { script ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.loadScript(script)
                                            showScriptList = false
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(script.name, modifier = Modifier.weight(1f))
                                    Row {
                                        IconButton(onClick = { 
                                            scriptToFlash = script
                                            flashSavedLauncher.launch("${script.name}.txt")
                                        }) {
                                            Icon(Icons.Default.Usb, contentDescription = stringResource(R.string.hid_cd_flash), tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { viewModel.deleteScript(script) }) {
                                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showScriptList = false }) {
                        Text(stringResource(R.string.action_close))
                    }
                }
            )
        }

        if (showUsbDriveDialog) {
            UsbDriveDialog(
                drives = usbDrives,
                isFlashing = isFlashing,
                onRequestAccess = { drive ->
                    val intent = viewModel.getDriveAccessIntent(drive)
                    if (intent != null) {
                        pendingAccessDrive = drive
                        requestDriveAccessLauncher.launch(intent)
                    }
                },
                onFlash = { drive ->
                    viewModel.flashToUsbDrive(drive)
                    showUsbDriveDialog = false
                },
                onForget = { drive -> viewModel.forgetUsbDrive(drive) },
                onUseFilePicker = {
                    showUsbDriveDialog = false
                    flashLauncher.launch("payload.txt")
                },
                onDismiss = { showUsbDriveDialog = false }
            )
        }

        if (showScriptBuilder) {
            DuckyScriptBuilderSheet(
                onDismiss = { showScriptBuilder = false },
                onAddLine = { line -> viewModel.appendScriptLine(line) }
            )
        }
    }
}
