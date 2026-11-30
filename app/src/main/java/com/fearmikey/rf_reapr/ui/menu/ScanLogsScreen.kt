package com.fearmikey.rf_reapr.ui.menu

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.fearmikey.rf_reapr.ui.components.verticalScrollWithScrollbar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.ui.settings.SettingsViewModel

/** Hub for the per-tool log lists ([ToolCatalog.logs]), so they don't crowd the main menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanLogsScreen(
    settingsViewModel: SettingsViewModel?,
    onNavigate: (String) -> Unit,
    onBack: () -> Unit
) {
    val favorites by settingsViewModel?.favoriteTools?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(emptySet<String>()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scan_logs_title)) },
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
                .verticalScrollWithScrollbar(rememberScrollState())
                .padding(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    // Log lists are never aggressive and need no API key, so the gating callbacks are no-ops.
                    ToolList(
                        tools = ToolCatalog.logs,
                        isPassiveMode = false,
                        settingsViewModel = settingsViewModel,
                        favorites = favorites,
                        onToggleFavorite = { tool -> settingsViewModel?.toggleFavoriteTool(tool.id) },
                        onNavigate = onNavigate,
                        onInhibitedClick = {}
                    )
                }
            }
        }
    }
}
