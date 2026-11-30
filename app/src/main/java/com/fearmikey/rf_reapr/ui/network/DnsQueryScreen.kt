package com.fearmikey.rf_reapr.ui.network

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.repository.DnsResolver
import com.fearmikey.rf_reapr.domain.service.DnsInput
import com.fearmikey.rf_reapr.domain.service.DnsQueryResult
import com.fearmikey.rf_reapr.domain.service.EmailSecurityReport

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DnsQueryScreen(
    viewModel: DnsQueryViewModel,
    onBack: () -> Unit
) {
    val domain by viewModel.domain.collectAsStateWithLifecycle()
    val type by viewModel.type.collectAsStateWithLifecycle()
    val resolver by viewModel.resolver.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val emailSecurity by viewModel.emailSecurity.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()

    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val copiedMessage = stringResource(R.string.dns_query_copied)
    val copy: (String) -> Unit = {
        clipboard.setText(AnnotatedString(it))
        Toast.makeText(context, copiedMessage, Toast.LENGTH_SHORT).show()
    }
    val runQuery: () -> Unit = {
        viewModel.query()
        keyboard?.hide()
    }
    val domainValid = DnsInput.normalize(domain) != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.dns_query_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (results.isNotEmpty()) {
                        IconButton(onClick = { copy(viewModel.resultsAsText()) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.dns_query_copy_all))
                        }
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
            item(key = "input") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = domain,
                        onValueChange = viewModel::setDomain,
                        label = { Text(stringResource(R.string.dns_query_domain_label)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = domain.isNotBlank() && !domainValid,
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Search,
                            autoCorrectEnabled = false
                        ),
                        keyboardActions = KeyboardActions(onSearch = { if (domainValid) runQuery() }),
                        trailingIcon = {
                            if (domain.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setDomain("") }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear))
                                }
                            }
                        }
                    )
                    if (history.size > 1) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            history.drop(1).forEach { h ->
                                SuggestionChip(onClick = { viewModel.setDomain(h) }, label = { Text(h) })
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DnsQueryType.entries.forEach { option ->
                            FilterChip(
                                selected = type == option,
                                onClick = { viewModel.setType(option) },
                                label = { Text(option.label) }
                            )
                        }
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        DnsResolver.entries.forEachIndexed { index, option ->
                            SegmentedButton(
                                selected = resolver == option,
                                onClick = { viewModel.setResolver(option) },
                                shape = SegmentedButtonDefaults.itemShape(index, DnsResolver.entries.size)
                            ) { Text(option.label) }
                        }
                    }
                    Text(
                        text = if (resolver == DnsResolver.DEVICE) {
                            stringResource(R.string.dns_query_resolver_device)
                        } else {
                            stringResource(R.string.dns_query_resolver_doh, resolver.label)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = runQuery,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoading && domainValid
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                        } else {
                            Icon(Icons.Default.Search, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.dns_query_run))
                        }
                    }
                }
            }

            error?.let { item(key = "error") { Text(it, color = MaterialTheme.colorScheme.error) } }

            emailSecurity?.let { report -> item(key = "email") { EmailSecurityCard(report) } }

            items(results, key = { "${it.query}_${it.type}" }) { result ->
                DnsResultCard(result = result, onCopy = copy)
            }
        }
    }
}

@Composable
private fun DnsResultCard(result: DnsQueryResult, onCopy: (String) -> Unit) {
    val ok = result.error == null && result.status == 0
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(result.typeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(
                    result.statusName,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                if (result.authenticated) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Default.VerifiedUser, contentDescription = stringResource(R.string.dns_query_dnssec_validated), tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                    Text(" DNSSEC", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.weight(1f))
                Text("${result.elapsedMs} ms", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(result.query, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.onSurfaceVariant)
            result.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (result.answers.isEmpty() && result.error == null) {
                Text(
                    stringResource(if (result.status == 3) R.string.dns_query_nxdomain else R.string.dns_query_no_records),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                result.authority.firstOrNull()?.let {
                    Text(stringResource(R.string.dns_query_authority, it.data), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    result.answers.forEach { record ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClickLabel = stringResource(R.string.dns_query_copy_record)) { onCopy(record.data) },
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                record.typeName,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(52.dp).padding(top = 2.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(record.data, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                                if (record.name != result.query || record.ttl > 0) {
                                    Text(
                                        buildString {
                                            if (record.name != result.query) append(record.name).append(" · ")
                                            if (record.ttl > 0) append("TTL ").append(DnsInput.formatTtl(record.ttl))
                                        }.trimEnd(' ', '·'),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmailSecurityCard(report: EmailSecurityReport) {
    val healthy = report.findings.isEmpty()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (healthy) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (healthy) Icons.Default.VerifiedUser else Icons.Default.Warning, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.dns_query_email_protection), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(stringResource(R.string.dns_query_spf, report.spfAll ?: stringResource(if (report.spfRecord == null) R.string.dns_query_missing else R.string.dns_query_present)), style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.dns_query_dmarc, report.dmarcPolicy?.let { "p=$it" } ?: stringResource(if (report.dmarcRecord == null) R.string.dns_query_missing else R.string.dns_query_present)), style = MaterialTheme.typography.bodySmall)
            if (healthy) {
                Text(stringResource(R.string.dns_query_healthy), style = MaterialTheme.typography.bodySmall)
            } else {
                report.findings.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
