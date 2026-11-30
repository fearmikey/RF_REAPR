package com.fearmikey.rf_reapr.ui.web

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.fearmikey.rf_reapr.ui.components.verticalScrollWithScrollbar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.JwtInspectionResult
import com.fearmikey.rf_reapr.domain.model.PayloadFormat
import com.fearmikey.rf_reapr.ui.scanner.SeverityBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayloadEncoderScreen(
    viewModel: PayloadEncoderViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.payload_title)) },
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
            PrimaryTabRow(selectedTabIndex = uiState.selectedTab) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text(stringResource(R.string.payload_tab_encoder)) },
                    icon = { Icon(Icons.Default.Code, contentDescription = null) }
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text(stringResource(R.string.payload_tab_jwt)) },
                    icon = { Icon(Icons.Default.VpnKey, contentDescription = null) }
                )
            }

            if (uiState.selectedTab == 0) {
                EncoderDecoderContent(
                    uiState = uiState,
                    viewModel = viewModel,
                    clipboardManager = clipboardManager,
                    onShowToast = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                )
            } else {
                JwtInspectorContent(
                    uiState = uiState,
                    viewModel = viewModel,
                    clipboardManager = clipboardManager,
                    onShowToast = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                )
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun EncoderDecoderContent(
    uiState: PayloadEncoderUiState,
    viewModel: PayloadEncoderViewModel,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager,
    onShowToast: (String) -> Unit
) {
    val outputCopiedMessage = stringResource(R.string.payload_output_copied)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithScrollbar(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Format selector chips
        Text(stringResource(R.string.payload_conversion_format), style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PayloadFormat.entries.forEach { format ->
                FilterChip(
                    selected = uiState.format == format,
                    onClick = { viewModel.setFormat(format) },
                    label = { Text(format.displayName) }
                )
            }
        }

        // Mode selector (Encode vs Decode)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = uiState.mode == ConverterMode.ENCODE,
                onClick = { viewModel.setMode(ConverterMode.ENCODE) },
                label = { Text(stringResource(R.string.payload_encode)) },
                leadingIcon = {
                    if (uiState.mode == ConverterMode.ENCODE) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = uiState.mode == ConverterMode.DECODE,
                onClick = { viewModel.setMode(ConverterMode.DECODE) },
                label = { Text(stringResource(R.string.payload_decode)) },
                leadingIcon = {
                    if (uiState.mode == ConverterMode.DECODE) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                },
                modifier = Modifier.weight(1f)
            )
        }

        // Suggestions: what the input looks like, so decoding is one tap instead of trial and error.
        if (uiState.inputLooksLikeJwt) {
            AssistChip(
                onClick = { viewModel.inspectInputAsJwt() },
                label = { Text(stringResource(R.string.payload_looks_like_jwt)) },
                leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }
        val suggestions = uiState.detectedFormats.filterNot { uiState.mode == ConverterMode.DECODE && it == uiState.format }
        if (suggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.payload_looks_like), style = MaterialTheme.typography.labelMedium)
                suggestions.forEach { format ->
                    SuggestionChip(onClick = { viewModel.decodeAs(format) }, label = { Text(stringResource(R.string.payload_decode_format, format.displayName)) })
                }
            }
        }

        // Input card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.payload_input_title, if (uiState.mode == ConverterMode.ENCODE) stringResource(R.string.payload_plaintext) else uiState.format.displayName), style = MaterialTheme.typography.titleSmall)
                    Row {
                        IconButton(onClick = {
                            val clip = clipboardManager.getText()?.text
                            if (!clip.isNullOrBlank()) {
                                viewModel.setInputText(clip)
                            }
                        }) {
                            Icon(Icons.Default.ContentPaste, contentDescription = stringResource(R.string.payload_paste))
                        }
                        if (uiState.inputText.isNotEmpty()) {
                            IconButton(onClick = { viewModel.clearInput() }) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.action_clear))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = uiState.inputText,
                    onValueChange = { viewModel.setInputText(it) },
                    placeholder = { Text(stringResource(R.string.payload_input_placeholder)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                    maxLines = 8,
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
                )
            }
        }

        // Swap button
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            FilledTonalButton(onClick = { viewModel.swapInputOutput() }) {
                Icon(Icons.Default.SwapVert, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.payload_swap))
            }
        }

        // Output card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.payload_output_title, if (uiState.mode == ConverterMode.ENCODE) uiState.format.displayName else stringResource(R.string.payload_plaintext)), style = MaterialTheme.typography.titleSmall)
                    if (uiState.outputText.isNotEmpty()) {
                        IconButton(onClick = {
                            clipboardManager.setText(AnnotatedString(uiState.outputText))
                            onShowToast(outputCopiedMessage)
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.action_copy))
                        }
                    }
                }

                if (uiState.conversionError != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Text(uiState.conversionError, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = uiState.outputText,
                        onValueChange = {},
                        readOnly = true,
                        placeholder = { Text(stringResource(R.string.payload_result_placeholder)) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        maxLines = 8,
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun JwtInspectorContent(
    uiState: PayloadEncoderUiState,
    viewModel: PayloadEncoderViewModel,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager,
    onShowToast: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithScrollbar(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Token input
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.payload_encoded_jwt), style = MaterialTheme.typography.titleSmall)
                    Row {
                        IconButton(onClick = {
                            val clip = clipboardManager.getText()?.text
                            if (!clip.isNullOrBlank()) {
                                viewModel.setJwtInput(clip)
                            }
                        }) {
                            Icon(Icons.Default.ContentPaste, contentDescription = stringResource(R.string.payload_paste))
                        }
                        if (uiState.jwtInput.isNotEmpty()) {
                            IconButton(onClick = { viewModel.clearJwt() }) {
                                Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.action_clear))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = uiState.jwtInput,
                    onValueChange = { viewModel.setJwtInput(it) },
                    placeholder = { Text(stringResource(R.string.payload_jwt_placeholder)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    maxLines = 6,
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        // Sample JWT token for testing/demo
                        val sampleJwt = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIiwibmFtZSI6IkFsaWNlIFNlY3VyaXR5IiwiaWF0IjoxNTE2MjM5MDIyLCJleHAiOjE5MTYyMzkwMjIsImlzcyI6Imh0dHBzOi8vcmYtcmVhcHIubG9jYWwifQ.4pzaw4xkwB-y73eB3770sL4hC67FvO6_Jv82fL6a_8g"
                        viewModel.setJwtInput(sampleJwt)
                    }) {
                        Text(stringResource(R.string.payload_load_sample))
                    }
                }
            }
        }

        uiState.jwtResult?.let { result ->
            if (!result.isValidJwt) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = result.errorMessage ?: stringResource(R.string.payload_invalid_jwt),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                JwtFindingsCard(result)
                if (result.isHmac) {
                    JwtSecretCard(
                        secret = uiState.jwtSecret,
                        verified = uiState.jwtSecretValid,
                        algorithm = result.algorithm.orEmpty(),
                        onSecretChange = viewModel::setJwtSecret,
                        onVerify = viewModel::verifyJwtSecret
                    )
                }
                JwtDetailsView(
                    result = result,
                    clipboardManager = clipboardManager,
                    onShowToast = onShowToast
                )
            }
        }
    }
}

@Composable
private fun JwtFindingsCard(result: JwtInspectionResult) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.payload_security_review), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (result.findings.isEmpty()) {
                Text(
                    stringResource(R.string.payload_nothing_stands_out),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            result.findings.forEach { finding ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SeverityBadge(finding.severity)
                        Text(finding.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(finding.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun JwtSecretCard(
    secret: String,
    verified: Boolean?,
    algorithm: String,
    onSecretChange: (String) -> Unit,
    onVerify: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.payload_test_secret, algorithm), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.payload_secret_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = secret,
                    onValueChange = onSecretChange,
                    label = { Text(stringResource(R.string.payload_secret)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace)
                )
                Button(onClick = onVerify, enabled = secret.isNotEmpty()) { Text(stringResource(R.string.payload_verify)) }
            }
            when (verified) {
                true -> Text(
                    stringResource(R.string.payload_signature_matches),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error
                )
                false -> Text(stringResource(R.string.payload_signature_mismatch), style = MaterialTheme.typography.bodySmall)
                null -> Unit
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun JwtDetailsView(
    result: JwtInspectionResult,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager,
    onShowToast: (String) -> Unit
) {
    val signatureCopiedMessage = stringResource(R.string.payload_signature_copied)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Expiration & Algorithm Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = when (result.isExpired) {
                    true -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                    false -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    null -> MaterialTheme.colorScheme.surfaceVariant
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.payload_status, result.expirationRelative ?: stringResource(R.string.payload_no_expiration)),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = when (result.isExpired) {
                            true -> MaterialTheme.colorScheme.error
                            false -> MaterialTheme.colorScheme.primary
                            null -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    SuggestionChip(
                        onClick = {},
                        label = { Text(stringResource(R.string.payload_alg, result.algorithm ?: stringResource(R.string.label_none))) }
                    )
                }

                result.type?.let { typ ->
                    Text(stringResource(R.string.payload_token_type, typ), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // Standard Claims Card
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(stringResource(R.string.payload_standard_claims), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                HorizontalDivider()

                ClaimRow(stringResource(R.string.payload_claim_issuer), result.issuer)
                ClaimRow(stringResource(R.string.payload_claim_subject), result.subject)
                ClaimRow(stringResource(R.string.payload_claim_audience), result.audience)
                ClaimRow(stringResource(R.string.payload_claim_issued_at), result.issuedAtFormatted)
                ClaimRow(stringResource(R.string.payload_claim_expires_at), result.expiresAtFormatted)
                ClaimRow(stringResource(R.string.payload_claim_not_before), result.notBeforeFormatted)
                ClaimRow(stringResource(R.string.payload_claim_jwt_id), result.jwtId)
                ClaimRow(stringResource(R.string.payload_claim_key_id), result.keyId)

                if (result.customClaims.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(stringResource(R.string.payload_custom_claims), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    result.customClaims.forEach { (k, v) ->
                        ClaimRow(k, v)
                    }
                }
            }
        }

        // Decoded Header
        JsonBlockCard(
            title = stringResource(R.string.payload_header_title),
            json = result.headerJson,
            clipboardManager = clipboardManager,
            onShowToast = onShowToast
        )

        // Decoded Payload
        JsonBlockCard(
            title = stringResource(R.string.payload_payload_title),
            json = result.payloadJson,
            clipboardManager = clipboardManager,
            onShowToast = onShowToast
        )

        // Signature Info
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.payload_signature), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (result.signatureHex.isNotEmpty() && result.signatureHex != "None / Unsigned") {
                        IconButton(onClick = {
                            clipboardManager.setText(AnnotatedString(result.signatureHex))
                            onShowToast(signatureCopiedMessage)
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.action_copy))
                        }
                    }
                }
                Text(
                    text = result.signatureHex,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun ClaimRow(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Suppress("DEPRECATION")
@Composable
private fun JsonBlockCard(
    title: String,
    json: String,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager,
    onShowToast: (String) -> Unit
) {
    val copiedMessage = stringResource(R.string.label_copied)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = {
                    clipboardManager.setText(AnnotatedString(json))
                    onShowToast(copiedMessage)
                }) {
                    Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.action_copy))
                }
            }
            OutlinedTextField(
                value = json,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.fillMaxWidth(),
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace, fontSize = MaterialTheme.typography.bodySmall.fontSize)
            )
        }
    }
}
