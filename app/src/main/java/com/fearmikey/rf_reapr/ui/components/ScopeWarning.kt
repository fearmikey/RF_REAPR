package com.fearmikey.rf_reapr.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.service.ActiveEngagement
import com.fearmikey.rf_reapr.domain.service.ScopeGate
import com.fearmikey.rf_reapr.domain.service.ScopeMatcher

/**
 * Warns when [target] falls outside the active project's authorized scope. Renders
 * nothing when no project/scope is set, the target is blank, or it is in scope.
 * Drop it under any target input field.
 *
 * @param enforced the tool on this screen sends traffic to the target and refuses to start
 *   when strict scope is on ([ScopeGate]); the banner then says so instead of only warning.
 *   Leave false for tools that only query third-party services about the target.
 */
@Composable
fun ScopeWarning(target: String, modifier: Modifier = Modifier, enforced: Boolean = false) {
    val engagement by ActiveEngagement.current.collectAsStateWithLifecycle()
    val strictScope by ActiveEngagement.strictScope.collectAsStateWithLifecycle()
    val context = engagement ?: return
    if (target.isBlank()) return
    val verdict = remember(target, context) { context.scope.check(target) }
    val blocked = enforced && ScopeGate.isBlocked(verdict, strictScope)
    val message = when (verdict) {
        ScopeMatcher.Verdict.OUT_OF_SCOPE ->
            if (blocked) stringResource(R.string.scope_warning_out_blocked, context.name)
            else stringResource(R.string.scope_warning_out_warn, context.name)
        ScopeMatcher.Verdict.EXCLUDED ->
            if (blocked) stringResource(R.string.scope_warning_excluded_blocked, context.name)
            else stringResource(R.string.scope_warning_excluded_warn, context.name)
        else -> return
    }
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                if (blocked) Icons.Default.Block else Icons.Default.GppMaybe,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
        }
    }
}
