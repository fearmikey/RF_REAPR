package com.fearmikey.rf_reapr.ui.menu

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.AUDIT_TASK_NAME
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import com.fearmikey.rf_reapr.domain.service.ActiveEngagement
import com.fearmikey.rf_reapr.domain.service.ActiveTaskMonitor
import com.fearmikey.rf_reapr.ui.scanner.SeverityBadge

/**
 * Main-menu workspace card: the project scans and findings are currently filed under (the header
 * opens it), that project's open findings by severity, and the two things done with it from here:
 * run an audit (shows live progress while one is running) and triage the findings.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActiveEngagementCard(
    onClick: () -> Unit,
    onRunAudit: () -> Unit,
    /** Open findings by severity; null hides the severity row and the count on the button. */
    openFindings: Map<RiskLevel, Int>? = null,
    onOpenFindings: () -> Unit = {}
) {
    val engagement by ActiveEngagement.current.collectAsStateWithLifecycle()
    val tasks by ActiveTaskMonitor.activeTasks.collectAsStateWithLifecycle()
    val status by ActiveTaskMonitor.statusText.collectAsStateWithLifecycle()
    val auditRunning = AUDIT_TASK_NAME in tasks
    val totalFindings = openFindings?.values?.sum() ?: 0

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Workspaces, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    engagement?.name ?: stringResource(R.string.engagement_card_no_active_project),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    when {
                        engagement == null -> stringResource(R.string.engagement_card_set_project)
                        engagement?.scope?.hasScope == true -> (engagement?.scope?.ruleCount ?: 0).let { pluralStringResource(R.plurals.engagement_card_scope_entries, it, it) }
                        else -> stringResource(R.string.engagement_card_no_scope)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }

        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
            if (totalFindings > 0) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RiskLevel.entries.reversed().forEach { level ->
                        val count = openFindings?.get(level) ?: 0
                        if (count > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SeverityBadge(level)
                                Text(" $count", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
            if (auditRunning) {
                status?.takeIf { it.startsWith(AUDIT_TASK_NAME) }?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val buttonPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                Button(onClick = onRunAudit, modifier = Modifier.weight(1f), contentPadding = buttonPadding) {
                    if (auditRunning) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                    } else {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(if (auditRunning) R.string.engagement_card_audit_running else R.string.engagement_card_run_audit),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(onClick = onOpenFindings, modifier = Modifier.weight(1f), contentPadding = buttonPadding) {
                    Icon(Icons.Default.BugReport, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (totalFindings > 0) stringResource(R.string.engagement_card_findings_count, totalFindings)
                        else stringResource(R.string.engagement_card_view_findings),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
