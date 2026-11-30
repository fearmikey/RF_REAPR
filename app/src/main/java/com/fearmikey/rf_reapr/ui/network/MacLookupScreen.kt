package com.fearmikey.rf_reapr.ui.network

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacLookupScreen(
    viewModel: MacLookupViewModel,
    onBack: () -> Unit
) {
    val databaseSize by viewModel.databaseSize.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val single by viewModel.single.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val bulkInput by viewModel.bulkInput.collectAsStateWithLifecycle()
    val bulkResult by viewModel.bulkResult.collectAsStateWithLifecycle()

    var bulkMode by rememberSaveable { mutableStateOf(false) }

    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val resources = LocalResources.current
    val csvLabel = stringResource(R.string.mac_lookup_results_csv)
    val copy: (String, String) -> Unit = { label, value ->
        clipboard.setText(AnnotatedString(value))
        Toast.makeText(context, resources.getString(R.string.mac_lookup_copied, label), Toast.LENGTH_SHORT).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.mac_lookup_title))
                        Text(
                            text = databaseSize?.let { stringResource(R.string.mac_lookup_db_size, it) } ?: stringResource(R.string.mac_lookup_db_loading),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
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
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "mode") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = !bulkMode,
                        onClick = { bulkMode = false },
                        shape = SegmentedButtonDefaults.itemShape(0, 2)
                    ) { Text(stringResource(R.string.mac_lookup_single)) }
                    SegmentedButton(
                        selected = bulkMode,
                        onClick = { bulkMode = true },
                        shape = SegmentedButtonDefaults.itemShape(1, 2)
                    ) { Text(stringResource(R.string.mac_lookup_bulk)) }
                }
            }

            if (!bulkMode) {
                item(key = "single_input") {
                    OutlinedTextField(
                        value = query,
                        onValueChange = viewModel::onQueryChange,
                        label = { Text(stringResource(R.string.mac_lookup_query_label)) },
                        placeholder = { Text("B8:27:EB:12:34:56 or b827.eb12.3456") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                        isError = single is SingleLookupState.Invalid,
                        supportingText = (single as? SingleLookupState.Invalid)?.let { { Text(it.message) } },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onQueryChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear))
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Search
                        ),
                        keyboardActions = KeyboardActions(onSearch = {
                            viewModel.commitQuery()
                            keyboard?.hide()
                        })
                    )
                }

                (single as? SingleLookupState.Result)?.let { result ->
                    item(key = "single_result") {
                        MacResultCard(entry = result.entry, onCopy = copy)
                    }
                }

                if (history.isNotEmpty()) {
                    item(key = "history_header") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.mac_lookup_recent), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            TextButton(onClick = viewModel::clearHistory) { Text(stringResource(R.string.action_clear)) }
                        }
                    }
                    items(history, key = { "h_${it.mac?.normalized ?: it.oui}" }) { entry ->
                        MacEntryRow(entry = entry, onClick = { viewModel.onQueryChange(entry.input) })
                    }
                }
            } else {
                item(key = "bulk_input") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bulkInput,
                            onValueChange = viewModel::onBulkInputChange,
                            label = { Text(stringResource(R.string.mac_lookup_bulk_label)) },
                            placeholder = { Text(stringResource(R.string.mac_lookup_bulk_placeholder)) },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 5,
                            maxLines = 10,
                            textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                clipboard.getText()?.text?.let(viewModel::onBulkInputChange)
                            }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.mac_lookup_paste))
                            }
                            Button(
                                onClick = {
                                    viewModel.runBulkLookup()
                                    keyboard?.hide()
                                },
                                enabled = bulkInput.isNotBlank(),
                                modifier = Modifier.weight(1f)
                            ) { Text(stringResource(R.string.mac_lookup_look_up_all)) }
                            if (bulkInput.isNotEmpty() || bulkResult != null) {
                                TextButton(onClick = viewModel::clearBulk) { Text(stringResource(R.string.action_clear)) }
                            }
                        }
                    }
                }

                bulkResult?.let { result ->
                    item(key = "bulk_summary") {
                        if (result.entries.isEmpty()) {
                            Text(
                                stringResource(R.string.mac_lookup_none_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.mac_lookup_summary, result.entries.size, result.vendorCount, result.randomizedCount, result.unknownCount),
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { copy(csvLabel, MacLookupViewModel.toCsv(result.entries)) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.mac_lookup_copy_csv))
                                }
                            }
                        }
                    }
                    items(result.entries, key = { "b_${it.mac?.normalized ?: it.input}" }) { entry ->
                        MacEntryRow(entry = entry, onClick = { copy("MAC", entry.mac?.colonFormat ?: entry.input) })
                    }
                }
            }

            item(key = "footer") {
                Text(
                    text = stringResource(R.string.mac_lookup_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MacResultCard(entry: MacLookupEntry, onCopy: (String, String) -> Unit) {
    val mac = entry.mac
    val vendorLabel = stringResource(R.string.mac_lookup_vendor)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Memory,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            mac?.isBroadcast == true -> stringResource(R.string.mac_lookup_broadcast)
                            entry.vendor != null -> entry.vendor
                            entry.isRandomized -> stringResource(R.string.mac_lookup_randomized_address)
                            mac?.isMulticast == true -> stringResource(R.string.mac_lookup_multicast_group)
                            else -> stringResource(R.string.mac_lookup_unknown_vendor)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(if (entry.vendor == null) R.string.mac_lookup_oui_not_in_db else R.string.mac_lookup_oui, entry.ouiColon),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                entry.vendor?.let {
                    IconButton(onClick = { onCopy(vendorLabel, it) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.mac_lookup_copy_vendor))
                    }
                }
            }

            if (mac != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MacFlag(stringResource(if (mac.isMulticast) R.string.mac_lookup_multicast else R.string.mac_lookup_unicast))
                    MacFlag(
                        text = stringResource(if (mac.isLocallyAdministered) R.string.mac_lookup_locally_administered else R.string.mac_lookup_vendor_assigned),
                        highlight = mac.isRandomized
                    )
                }
                if (mac.isRandomized) {
                    Text(
                        text = stringResource(R.string.mac_lookup_randomized_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                HorizontalDivider()
                FormatRow(stringResource(R.string.mac_lookup_colon), mac.colonFormat, onCopy)
                FormatRow(stringResource(R.string.mac_lookup_hyphen), mac.dashFormat, onCopy)
                FormatRow("Cisco", mac.ciscoFormat, onCopy)
                FormatRow(stringResource(R.string.mac_lookup_bare), mac.normalized, onCopy)
            } else {
                Text(
                    text = stringResource(R.string.mac_lookup_prefix_lookup),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FormatRow(label: String, value: String, onCopy: (String, String) -> Unit) {
    val copyLabel = stringResource(R.string.mac_lookup_copy_format, label)
    val formatLabel = stringResource(R.string.mac_lookup_format_label, label)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = copyLabel) { onCopy(formatLabel, value) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(64.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.Default.ContentCopy,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun MacFlag(text: String, highlight: Boolean = false) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = if (highlight) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun MacEntryRow(entry: MacLookupEntry, onClick: () -> Unit) {
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.mac?.colonFormat ?: entry.ouiColon,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = entry.vendor ?: stringResource(if (entry.isRandomized) R.string.mac_lookup_randomized_private else R.string.mac_lookup_unknown_vendor),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (entry.vendor != null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (entry.isRandomized) {
                MacFlag(stringResource(R.string.mac_lookup_random), highlight = true)
            } else if (entry.mac?.isMulticast == true) {
                MacFlag(stringResource(R.string.mac_lookup_multicast))
            }
        }
    }
}
