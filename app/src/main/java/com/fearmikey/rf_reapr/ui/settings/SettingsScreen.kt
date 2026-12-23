package com.fearmikey.rf_reapr.ui.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.fearmikey.rf_reapr.ui.components.verticalScrollWithScrollbar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import com.fearmikey.rf_reapr.BuildConfig
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.service.ActiveTaskMonitor
import kotlinx.coroutines.launch
import com.fearmikey.rf_reapr.domain.model.MenuLayout
import com.fearmikey.rf_reapr.domain.model.ThemePreference
import com.fearmikey.rf_reapr.ui.theme.WebGold

@Preview(showBackground = true)
@Composable
fun SettingsPreview() {
    MaterialTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Settings Preview", style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = {}) {
                Icon(Icons.Default.BugReport, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export Debug Logs")
            }
        }
    }
}

/** A titled on/off setting with a one-line explanation. */
@Composable
private fun SettingSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** Outcome of asking the Activity to switch the app lock (it owns the system prompt). */
enum class AppLockToggleResult { CHANGED, NO_DEVICE_CREDENTIAL, NOT_CONFIRMED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateToApiKeys: () -> Unit,
    /** Switches the app lock; enabling first asks the user to authenticate. */
    onToggleAppLock: (enable: Boolean, onResult: (AppLockToggleResult) -> Unit) -> Unit = { _, _ -> },
    isDatabaseEncrypted: Boolean = false,
    /** Converts the database and restarts the app; [onFailure] is only called when it could not. */
    onConvertDatabase: (encrypt: Boolean, onFailure: (String) -> Unit) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val currentTheme by viewModel.themePreference.collectAsStateWithLifecycle()
    val cameraShortcutEnabled by viewModel.isCameraShortcutEnabled.collectAsStateWithLifecycle()
    val menuLayout by viewModel.menuLayout.collectAsStateWithLifecycle()
    val appLockEnabled by viewModel.isAppLockEnabled.collectAsStateWithLifecycle()
    val screenshotProtection by viewModel.isScreenshotProtectionEnabled.collectAsStateWithLifecycle()
    val strictScope by viewModel.isStrictScope.collectAsStateWithLifecycle()
    val cveAutoUpdate by viewModel.isCveAutoUpdateEnabled.collectAsStateWithLifecycle()
    
    var expanded by remember { mutableStateOf(false) }
    var showLicenseDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()

    val noCredentialMessage = stringResource(R.string.settings_app_lock_no_credential)
    val lockFailedMessage = stringResource(R.string.settings_app_lock_failed)
    val tasksRunningMessage = stringResource(R.string.settings_database_encryption_busy)
    /** Target state of a pending database conversion (null = no dialog). */
    var confirmDatabaseEncryption by remember { mutableStateOf<Boolean?>(null) }
    var convertingDatabase by remember { mutableStateOf(false) }

    confirmDatabaseEncryption?.let { encrypt ->
        AlertDialog(
            onDismissRequest = { confirmDatabaseEncryption = null },
            icon = { Icon(Icons.Default.EnhancedEncryption, contentDescription = null) },
            title = {
                Text(
                    stringResource(
                        if (encrypt) R.string.settings_database_encryption_confirm_on_title
                        else R.string.settings_database_encryption_confirm_off_title
                    )
                )
            },
            text = { Text(stringResource(R.string.settings_database_encryption_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDatabaseEncryption = null
                    convertingDatabase = true
                    onConvertDatabase(encrypt) { error ->
                        convertingDatabase = false
                        scope.launch { snackbarHostState.showSnackbar(error) }
                    }
                }) { Text(stringResource(R.string.action_convert_and_close)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDatabaseEncryption = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }

    if (convertingDatabase) {
        AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(stringResource(R.string.settings_database_encryption_restart))
                }
            }
        )
    }

    LaunchedEffect(Unit) {
        viewModel.exportStatus.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (showLicenseDialog) {
        val licenseText = """
            MIT License

            Copyright (c) 2025 fearmikey

            Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the "Software"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:

            The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

            THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.
        """.trimIndent()

        AlertDialog(
            onDismissRequest = { showLicenseDialog = false },
            title = { Text("MIT License") },
            text = {
                Box(
                    modifier = Modifier
                        .heightIn(max = 300.dp)
                        .verticalScrollWithScrollbar(rememberScrollState())
                ) {
                    Text(
                        text = licenseText,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicenseDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        uriHandler.openUri("https://github.com/fearmikey/RF_REAPR/blob/master/LICENSE")
                    }
                ) {
                    Text(stringResource(R.string.settings_view_on_github))
                }
            }
        )
    }
    
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScrollWithScrollbar(scrollState)
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_section_appearance),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded },
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = when (currentTheme) {
                        ThemePreference.LIGHT -> stringResource(R.string.settings_theme_light)
                        ThemePreference.DARK -> stringResource(R.string.settings_theme_dark)
                        ThemePreference.SYSTEM -> stringResource(R.string.settings_theme_system)
                    },
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(stringResource(R.string.settings_theme)) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.settings_theme_light)) },
                        onClick = {
                            viewModel.setThemePreference(ThemePreference.LIGHT)
                            expanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.settings_theme_dark)) },
                        onClick = {
                            viewModel.setThemePreference(ThemePreference.DARK)
                            expanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.settings_theme_system)) },
                        onClick = {
                            viewModel.setThemePreference(ThemePreference.SYSTEM)
                            expanded = false
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.settings_menu_layout),
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = stringResource(R.string.settings_menu_layout_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            val layoutOptions = listOf(
                Triple(MenuLayout.GRID, stringResource(R.string.settings_layout_grid), Icons.Default.GridView),
                Triple(MenuLayout.LIST, stringResource(R.string.settings_layout_list), Icons.Default.ViewAgenda)
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                layoutOptions.forEachIndexed { index, (layout, label, icon) ->
                    SegmentedButton(
                        selected = menuLayout == layout,
                        onClick = { viewModel.setMenuLayout(layout) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = layoutOptions.size),
                        icon = {
                            SegmentedButtonDefaults.Icon(active = menuLayout == layout) {
                                Icon(icon, contentDescription = null, modifier = Modifier.size(SegmentedButtonDefaults.IconSize))
                            }
                        }
                    ) {
                        Text(label)
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.settings_section_physical),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_camera_shortcut),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = stringResource(R.string.settings_camera_shortcut_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = cameraShortcutEnabled,
                    onCheckedChange = { viewModel.setCameraShortcutEnabled(it) }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.settings_section_protection),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            SettingSwitchRow(
                title = stringResource(R.string.settings_app_lock),
                description = stringResource(R.string.settings_app_lock_desc),
                checked = appLockEnabled,
                onCheckedChange = { enable ->
                    onToggleAppLock(enable) { result ->
                        val message = when (result) {
                            AppLockToggleResult.CHANGED -> null
                            AppLockToggleResult.NO_DEVICE_CREDENTIAL -> noCredentialMessage
                            AppLockToggleResult.NOT_CONFIRMED -> lockFailedMessage
                        }
                        if (message != null) scope.launch { snackbarHostState.showSnackbar(message) }
                    }
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            SettingSwitchRow(
                title = stringResource(R.string.settings_screenshot_protection),
                description = stringResource(R.string.settings_screenshot_protection_desc),
                checked = screenshotProtection,
                onCheckedChange = { viewModel.setScreenshotProtectionEnabled(it) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            SettingSwitchRow(
                title = stringResource(R.string.settings_database_encryption),
                description = stringResource(R.string.settings_database_encryption_desc),
                checked = isDatabaseEncrypted,
                onCheckedChange = { encrypt ->
                    if (ActiveTaskMonitor.hasActiveTasks()) {
                        scope.launch { snackbarHostState.showSnackbar(tasksRunningMessage) }
                    } else {
                        confirmDatabaseEncryption = encrypt
                    }
                }
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.settings_section_engagement),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            SettingSwitchRow(
                title = stringResource(R.string.settings_strict_scope),
                description = stringResource(R.string.settings_strict_scope_desc),
                checked = strictScope,
                onCheckedChange = { viewModel.setStrictScope(it) }
            )

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.settings_section_vuln_auditing),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            SettingSwitchRow(
                title = stringResource(R.string.settings_cve_auto_update),
                description = stringResource(R.string.settings_cve_auto_update_desc),
                checked = cveAutoUpdate,
                onCheckedChange = { viewModel.setCveAutoUpdateEnabled(it) }
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = { onNavigateToApiKeys() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Security, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.settings_manage_api_keys))
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.settings_section_support),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = { uriHandler.openUri("https://buymeacoffee.com/ximw7nxi1j") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Favorite, contentDescription = null, tint = WebGold)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.settings_buy_coffee))
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { uriHandler.openUri("https://github.com/fearmikey/RF_REAPR/issues") },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.BugReport, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.settings_report_issues))
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { showLicenseDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Description, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.settings_open_license))
            }

            val darkTheme = when (currentTheme) {
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }

            Spacer(modifier = Modifier.weight(1f))

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            Text(
                text = "RF_REAPR",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            
            Text(
                text = stringResource(R.string.settings_app_tagline),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(vertical = 4.dp),
                maxLines = 1
            )

            Text(
                text = stringResource(R.string.settings_version_number, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary
            )

            TextButton(
                onClick = { uriHandler.openUri("https://github.com/fearmikey/RF_REAPR") },
                modifier = Modifier.padding(top = 8.dp),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (darkTheme) WebGold else Color(0xFF8B6B00)
                ),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_view_on_github),
                    textDecoration = TextDecoration.Underline,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
