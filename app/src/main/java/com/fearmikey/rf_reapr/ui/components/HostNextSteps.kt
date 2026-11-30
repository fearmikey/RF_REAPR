package com.fearmikey.rf_reapr.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.NetworkNode
import com.fearmikey.rf_reapr.domain.model.OpenPort
import com.fearmikey.rf_reapr.domain.service.PortCatalog
import com.fearmikey.rf_reapr.ui.navigation.Screen

/**
 * Follow-up tools for one host as assist chips, with the host (and port) prefilled: the
 * checks an auditor usually runs next on what a scan found. The destination tools apply
 * Passive Mode and scope rules themselves.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HostNextSteps(
    host: String,
    openPorts: List<OpenPort>,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** False on the Port Scanner itself. */
    showPortScan: Boolean = true,
    /** SNMP answered (UDP probe or community found); otherwise the chip is hidden. */
    hasSnmp: Boolean = false
) {
    val tlsPort = openPorts.firstOrNull { PortCatalog.isTls(it.port, it.serviceName) }?.port
    val webUrl = openPorts.firstNotNullOfOrNull { PortCatalog.webUrl(host, it.port, it.serviceName, it.banner) }

    FlowRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showPortScan) {
            NextStepChip(stringResource(R.string.next_steps_port_scan), Icons.AutoMirrored.Filled.ManageSearch) {
                onNavigate(Screen.PortScanner.createRoute(host))
            }
        }
        if (tlsPort != null) {
            NextStepChip(stringResource(R.string.next_steps_tls), Icons.Default.Lock) {
                onNavigate(Screen.TlsCipherScanner.createRoute(if (tlsPort == 443) host else "$host:$tlsPort"))
            }
        }
        if (webUrl != null) {
            NextStepChip(stringResource(R.string.next_steps_website), Icons.Default.Language) {
                onNavigate(Screen.WebsiteInspector.createRoute(webUrl))
            }
        }
        if (hasSnmp) {
            NextStepChip(stringResource(R.string.next_steps_snmp), Icons.Default.Router) {
                onNavigate(Screen.SnmpBrowser.createRoute(host))
            }
        }
        NextStepChip(stringResource(R.string.next_steps_ping), Icons.Default.NetworkCheck) {
            onNavigate(Screen.PingTool.createRoute(host))
        }
        NextStepChip(stringResource(R.string.next_steps_traceroute), Icons.Default.Route) {
            onNavigate(Screen.Traceroute.createRoute(host))
        }
        if (NetworkNode.isPublicIp(host)) {
            NextStepChip(stringResource(R.string.next_steps_threat_intel), Icons.Default.Security) {
                onNavigate(Screen.ThreatIntel.createRoute(host))
            }
        }
    }
}

@Composable
private fun NextStepChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize)) }
    )
}
