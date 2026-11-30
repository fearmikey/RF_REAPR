package com.fearmikey.rf_reapr.ui.web

import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.fearmikey.rf_reapr.ui.components.verticalScrollWithScrollbar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.Breach
import com.fearmikey.rf_reapr.domain.model.Paste
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import com.fearmikey.rf_reapr.domain.service.BreachAnalyzer
import com.fearmikey.rf_reapr.domain.service.PwnedPasswords
import com.fearmikey.rf_reapr.ui.scanner.SeverityBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HibpScreen(
    viewModel: HibpViewModel,
    onBack: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.hibp_title)) },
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
        ) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0, onClick = { tab = 0 },
                    text = { Text(stringResource(R.string.hibp_tab_account)) }, icon = { Icon(Icons.Default.Person, contentDescription = null) }
                )
                Tab(
                    selected = tab == 1, onClick = { tab = 1 },
                    text = { Text(stringResource(R.string.hibp_tab_password)) }, icon = { Icon(Icons.Default.Password, contentDescription = null) }
                )
            }
            if (tab == 0) AccountTab(viewModel) else PasswordTab(viewModel)
        }
    }
}

@Composable
private fun AccountTab(viewModel: HibpViewModel) {
    var account by rememberSaveable { mutableStateOf("") }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isApiKeyMissing by viewModel.isApiKeyMissing.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current
    val canSearch = account.isNotBlank() && !isApiKeyMissing && uiState !is HibpUiState.Loading
    val submit = {
        if (canSearch) {
            keyboardController?.hide()
            viewModel.checkAccount(account)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = account,
            onValueChange = { account = it },
            label = { Text(stringResource(R.string.hibp_label_email)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("name@example.com") },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email, imeAction = ImeAction.Search, autoCorrectEnabled = false
            ),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
            trailingIcon = {
                IconButton(onClick = submit, enabled = canSearch) {
                    Icon(Icons.Default.Search, contentDescription = stringResource(R.string.action_search))
                }
            },
            supportingText = {
                if (isApiKeyMissing) {
                    Text(
                        stringResource(R.string.hibp_api_key_missing),
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text(stringResource(R.string.hibp_sends_address))
                }
            },
            isError = isApiKeyMissing && account.isNotBlank()
        )

        Spacer(modifier = Modifier.height(16.dp))

        when (val state = uiState) {
            is HibpUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is HibpUiState.Success -> ResultsContent(state)
            is HibpUiState.NoResults -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(64.dp))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(stringResource(R.string.hibp_no_breaches, state.account), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.hibp_no_breaches_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    state.pasteNote?.let { OsintNotice(it, Modifier.padding(top = 12.dp)) }
                }
            }
            is HibpUiState.Error -> OsintNotice(state.message, kind = NoticeKind.ERROR)
            is HibpUiState.Idle -> {
                Text(
                    stringResource(R.string.hibp_idle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ResultsContent(state: HibpUiState.Success) {
    val copy = rememberCopyAction()
    val summary = state.summary
    ScrollbarLazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            pluralStringResource(R.plurals.hibp_breach_count, summary.total, summary.total) +
                                (if (state.pastes.isNotEmpty()) ", " + pluralStringResource(R.plurals.hibp_paste_count, state.pastes.size, state.pastes.size) else ""),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        SeverityBadge(summary.severity)
                    }
                    if (summary.passwordExposures > 0) {
                        Text(
                            stringResource(R.string.hibp_exposed_credentials, summary.passwordExposures),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    if (summary.mostRecent != null) {
                        Text(
                            if (summary.earliest == summary.mostRecent) stringResource(R.string.hibp_breach_date, summary.mostRecent)
                            else stringResource(R.string.hibp_between, summary.earliest.toString(), summary.mostRecent),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (summary.exposedClasses.isNotEmpty()) {
                        Text(
                            stringResource(R.string.hibp_exposed, summary.exposedClasses.take(8).joinToString(", ") { (name, count) ->
                                if (count > 1) "$name ($count)" else name
                            }),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    summary.advice.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                    TextButton(
                        onClick = {
                            copy(
                                "Breach list",
                                "${state.account}: ${summary.total} breaches\n" + state.breaches.joinToString("\n") { b ->
                                    "${b.title} (${b.breachDate.ifBlank { "undated" }}): ${b.dataClasses.joinToString(", ")}"
                                }
                            )
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text(stringResource(R.string.hibp_copy_breach_list)) }
                }
            }
        }
        if (state.recordedFindings > 0) item { FindingsRecordedNotice(state.recordedFindings) }
        state.pasteNote?.let { note -> item { OsintNotice(note) } }

        items(state.breaches, key = { it.name }) { breach -> BreachItem(breach) }

        if (state.pastes.isNotEmpty()) {
            item {
                Text(stringResource(R.string.hibp_pastes_title, state.pastes.size), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(state.pastes) { paste -> PasteItem(paste) }
        }
    }
}

@Composable
private fun BreachItem(breach: Breach) {
    var expanded by rememberSaveable(breach.name) { mutableStateOf(false) }
    val description = remember(breach.description) { BreachAnalyzer.cleanDescription(breach.description) }
    Card(modifier = Modifier.fillMaxWidth(), onClick = { expanded = !expanded }) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(breach.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                SeverityBadge(BreachAnalyzer.severity(breach))
            }
            Text(
                listOfNotNull(
                    breach.breachDate.ifBlank { null },
                    breach.domain.ifBlank { null },
                    if (breach.pwnCount > 0) stringResource(R.string.hibp_accounts, BreachAnalyzer.formatCount(breach.pwnCount)) else null
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val flags = listOfNotNull(
                stringResource(R.string.hibp_flag_stealer_log).takeIf { breach.isStealerLog },
                stringResource(R.string.hibp_flag_malware).takeIf { breach.isMalware },
                stringResource(R.string.hibp_flag_unverified).takeIf { !breach.isVerified },
                stringResource(R.string.hibp_flag_fabricated).takeIf { breach.isFabricated },
                stringResource(R.string.hibp_flag_spam_list).takeIf { breach.isSpamList },
                stringResource(R.string.hibp_flag_sensitive).takeIf { breach.isSensitive }
            )
            if (flags.isNotEmpty()) {
                Text(flags.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
            }
            Text(
                stringResource(R.string.hibp_compromised_data, breach.dataClasses.joinToString(", ")),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
            if (description.isNotEmpty()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PasteItem(paste: Paste) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        ListItem(
            headlineContent = { Text(paste.title ?: stringResource(R.string.hibp_untitled_paste)) },
            supportingContent = {
                Text(
                    listOfNotNull(paste.source, paste.date?.take(10), stringResource(R.string.hibp_paste_addresses, paste.emailCount)).joinToString(" · ")
                )
            },
            leadingContent = { Icon(Icons.Default.Info, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }
}

@Composable
private fun PasswordTab(viewModel: HibpViewModel) {
    // Deliberately `remember`, not `rememberSaveable`: a password must not be written into saved instance state.
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val state by viewModel.passwordState.collectAsStateWithLifecycle()
    val keyboardController = LocalSoftwareKeyboardController.current
    val submit = {
        if (password.isNotEmpty() && state !is PasswordCheckState.Loading) {
            keyboardController?.hide()
            viewModel.checkPassword(password)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScrollWithScrollbar(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OsintNotice(
            stringResource(R.string.hibp_password_notice)
        )
        OutlinedTextField(
            value = password,
            onValueChange = {
                password = it
                viewModel.clearPasswordResult()
            },
            label = { Text(stringResource(R.string.hibp_label_password)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password, imeAction = ImeAction.Search, autoCorrectEnabled = false
            ),
            keyboardActions = KeyboardActions(onSearch = { submit() }),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(
                        if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = if (visible) stringResource(R.string.hibp_hide_password) else stringResource(R.string.hibp_show_password)
                    )
                }
            }
        )
        Button(onClick = submit, enabled = password.isNotEmpty() && state !is PasswordCheckState.Loading, modifier = Modifier.fillMaxWidth()) {
            if (state is PasswordCheckState.Loading) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(R.string.hibp_check_password))
        }

        when (val current = state) {
            is PasswordCheckState.Result -> {
                val pwned = current.count > 0
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (pwned) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (pwned) stringResource(R.string.hibp_pwned) else stringResource(R.string.hibp_not_pwned),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            if (pwned) SeverityBadge(if (current.count >= 10) RiskLevel.CRITICAL else RiskLevel.HIGH)
                        }
                        Text(PwnedPasswords.verdict(current.count), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is PasswordCheckState.Error -> OsintNotice(current.message, kind = NoticeKind.ERROR)
            else -> Unit
        }
    }
}
