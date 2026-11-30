package com.fearmikey.rf_reapr.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.fearmikey.rf_reapr.ui.components.verticalScrollWithScrollbar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.ThemePreference
import com.fearmikey.rf_reapr.ui.theme.WebGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiKeysScreen(
    viewModel: SettingsViewModel,
    highlightKey: String? = null,
    onBack: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val currentTheme by viewModel.themePreference.collectAsStateWithLifecycle()
    val apiKey by viewModel.vulnerabilityApiKey.collectAsStateWithLifecycle()
    val hibpApiKey by viewModel.hibpApiKey.collectAsStateWithLifecycle()
    val shodanApiKey by viewModel.shodanApiKey.collectAsStateWithLifecycle()
    val abuseIpDbApiKey by viewModel.abuseIpDbApiKey.collectAsStateWithLifecycle()
    
    var editedApiKey by remember(apiKey) { mutableStateOf(apiKey) }
    var editedHibpApiKey by remember(hibpApiKey) { mutableStateOf(hibpApiKey) }
    var editedShodanApiKey by remember(shodanApiKey) { mutableStateOf(shodanApiKey) }
    var editedAbuseIpDbApiKey by remember(abuseIpDbApiKey) { mutableStateOf(abuseIpDbApiKey) }
    var showApiKey by remember { mutableStateOf(false) }
    var showHibpApiKey by remember { mutableStateOf(false) }
    var showShodanApiKey by remember { mutableStateOf(false) }
    var showAbuseIpDbApiKey by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollState = rememberScrollState()

    var flashTrigger by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.exportStatus.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }
    
    // Auto-scroll to the requested section if highlightKey is provided and trigger flash
    LaunchedEffect(highlightKey) {
        if (highlightKey != null) {
            // Give layout a moment to render before scrolling
            kotlinx.coroutines.delay(300)
            // Estimated scroll positions (can be tuned or measured dynamically)
            val scrollTarget = when(highlightKey) {
                "hibp" -> 150
                "shodan" -> 350
                "abuseipdb" -> 550
                else -> 0
            }
            if (scrollTarget > 0) {
                 scrollState.animateScrollTo(scrollTarget)
            }
            
            // Trigger a double flash
            repeat(2) {
                flashTrigger = true
                kotlinx.coroutines.delay(400)
                flashTrigger = false
                kotlinx.coroutines.delay(400)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.api_keys_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        val highlightAlpha by animateFloatAsState(
            targetValue = if (flashTrigger) 0.6f else 0f,
            animationSpec = tween(300),
            label = "highlightAlpha"
        )
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScrollWithScrollbar(scrollState)
                .padding(16.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_section_vuln_auditing),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            val fontSize = when {
                editedApiKey.length > 35 -> 11.sp
                editedApiKey.length > 25 -> 13.sp
                else -> 16.sp
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = editedApiKey,
                    onValueChange = { editedApiKey = it },
                    label = { Text(stringResource(R.string.api_keys_nvd_label)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = fontSize),
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = stringResource(if (showApiKey) R.string.api_keys_hide_key else R.string.api_keys_show_key)
                            )
                        }
                    },
                    supportingText = {
                        Text(stringResource(R.string.api_keys_nvd_desc))
                    }
                )

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = { viewModel.setVulnerabilityApiKey(editedApiKey) },
                    enabled = editedApiKey != apiKey,
                    modifier = Modifier.padding(bottom = 16.dp) // Align with TextField body, above supporting text
                ) {
                    Text(stringResource(R.string.api_keys_apply))
                }
            }

            val darkTheme = when (currentTheme) {
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }

            TextButton(
                onClick = { uriHandler.openUri("https://nvd.nist.gov/developers/request-an-api-key") },
                modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (darkTheme) WebGold else Color(0xFF8B6B00)
                )
            ) {
                Text(
                    text = stringResource(R.string.api_keys_get_nist),
                    textDecoration = TextDecoration.Underline
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            val hibpFontSize = when {
                editedHibpApiKey.length > 35 -> 11.sp
                editedHibpApiKey.length > 25 -> 13.sp
                else -> 16.sp
            }

            val hibpHighlightColor = if (highlightKey == "hibp") MaterialTheme.colorScheme.primaryContainer.copy(alpha = highlightAlpha) else Color.Transparent
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .background(hibpHighlightColor, shape = MaterialTheme.shapes.small)
                    .padding(if (highlightKey == "hibp") 8.dp else 0.dp)
            ) {
                OutlinedTextField(
                    value = editedHibpApiKey,
                    onValueChange = { editedHibpApiKey = it },
                    label = { Text(stringResource(R.string.api_keys_hibp_label)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = hibpFontSize),
                    visualTransformation = if (showHibpApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showHibpApiKey = !showHibpApiKey }) {
                            Icon(
                                imageVector = if (showHibpApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = stringResource(if (showHibpApiKey) R.string.api_keys_hide_service_key else R.string.api_keys_show_service_key, "HaveIBeenPwned")
                            )
                        }
                    },
                    supportingText = {
                        Text(stringResource(R.string.api_keys_hibp_desc))
                    }
                )

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = { viewModel.setHibpApiKey(editedHibpApiKey) },
                    enabled = editedHibpApiKey != hibpApiKey,
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    Text(stringResource(R.string.api_keys_apply))
                }
            }

            TextButton(
                onClick = { uriHandler.openUri("https://haveibeenpwned.com/API/Key") },
                modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (darkTheme) WebGold else Color(0xFF8B6B00)
                )
            ) {
                Text(
                    text = stringResource(R.string.api_keys_get_hibp),
                    textDecoration = TextDecoration.Underline
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            val shodanFontSize = when {
                editedShodanApiKey.length > 35 -> 11.sp
                editedShodanApiKey.length > 25 -> 13.sp
                else -> 16.sp
            }

            val shodanHighlightColor = if (highlightKey == "shodan") MaterialTheme.colorScheme.primaryContainer.copy(alpha = highlightAlpha) else Color.Transparent
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .background(shodanHighlightColor, shape = MaterialTheme.shapes.small)
                    .padding(if (highlightKey == "shodan") 8.dp else 0.dp)
            ) {
                OutlinedTextField(
                    value = editedShodanApiKey,
                    onValueChange = { editedShodanApiKey = it },
                    label = { Text(stringResource(R.string.api_keys_shodan_label)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = shodanFontSize),
                    visualTransformation = if (showShodanApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showShodanApiKey = !showShodanApiKey }) {
                            Icon(
                                imageVector = if (showShodanApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = stringResource(if (showShodanApiKey) R.string.api_keys_hide_service_key else R.string.api_keys_show_service_key, "Shodan")
                            )
                        }
                    },
                    supportingText = {
                        Text(stringResource(R.string.api_keys_shodan_desc))
                    }
                )

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = { viewModel.setShodanApiKey(editedShodanApiKey) },
                    enabled = editedShodanApiKey != shodanApiKey,
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    Text(stringResource(R.string.api_keys_apply))
                }
            }

            TextButton(
                onClick = { uriHandler.openUri("https://account.shodan.io/") },
                modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (darkTheme) WebGold else Color(0xFF8B6B00)
                )
            ) {
                Text(
                    text = stringResource(R.string.api_keys_get_shodan),
                    textDecoration = TextDecoration.Underline
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.api_keys_section_threat_intel),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            val abuseIpDbFontSize = when {
                editedAbuseIpDbApiKey.length > 35 -> 11.sp
                editedAbuseIpDbApiKey.length > 25 -> 13.sp
                else -> 16.sp
            }

            val abuseHighlightColor = if (highlightKey == "abuseipdb") MaterialTheme.colorScheme.primaryContainer.copy(alpha = highlightAlpha) else Color.Transparent
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .background(abuseHighlightColor, shape = MaterialTheme.shapes.small)
                    .padding(if (highlightKey == "abuseipdb") 8.dp else 0.dp)
            ) {
                OutlinedTextField(
                    value = editedAbuseIpDbApiKey,
                    onValueChange = { editedAbuseIpDbApiKey = it },
                    label = { Text(stringResource(R.string.api_keys_abuseipdb_label)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(fontSize = abuseIpDbFontSize),
                    visualTransformation = if (showAbuseIpDbApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showAbuseIpDbApiKey = !showAbuseIpDbApiKey }) {
                            Icon(
                                imageVector = if (showAbuseIpDbApiKey) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = stringResource(if (showAbuseIpDbApiKey) R.string.api_keys_hide_service_key else R.string.api_keys_show_service_key, "AbuseIPDB")
                            )
                        }
                    },
                    supportingText = {
                        Text(stringResource(R.string.api_keys_abuseipdb_desc))
                    }
                )

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = { viewModel.setAbuseIpDbApiKey(editedAbuseIpDbApiKey) },
                    enabled = editedAbuseIpDbApiKey != abuseIpDbApiKey,
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    Text(stringResource(R.string.api_keys_apply))
                }
            }

            TextButton(
                onClick = { uriHandler.openUri("https://www.abuseipdb.com/pricing") },
                modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = if (darkTheme) WebGold else Color(0xFF8B6B00)
                )
            ) {
                Text(
                    text = stringResource(R.string.api_keys_get_abuseipdb),
                    textDecoration = TextDecoration.Underline
                )
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
