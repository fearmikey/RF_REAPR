package com.fearmikey.rf_reapr.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.repository.FindingsRecorded
import com.fearmikey.rf_reapr.domain.service.ActiveEngagement
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

/**
 * App-wide snackbar for findings a tool just filed ("3 new findings filed under Acme ·
 * View"), so individual tools feed the engagement visibly instead of silently. Drawn over
 * the NavHost; a newer event replaces the one on screen.
 */
@Composable
fun FindingsRecordedSnackbar(
    recorded: Flow<FindingsRecorded>,
    /** True on screens that already show the findings (Findings, Audit Mode). */
    suppressed: Boolean,
    onOpenFindings: () -> Unit
) {
    val hostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val isSuppressed by rememberUpdatedState(suppressed)
    val openFindings by rememberUpdatedState(onOpenFindings)

    LaunchedEffect(recorded) {
        recorded.collectLatest { event ->
            if (isSuppressed) return@collectLatest
            val projectName = ActiveEngagement.current.value?.takeIf { it.projectId == event.projectId }?.name
            val parts = buildList {
                if (event.newCount > 0) {
                    add(
                        if (event.projectId != null && projectName != null) {
                            resources.getQuantityString(R.plurals.findings_recorded_new_project, event.newCount, event.newCount, projectName)
                        } else {
                            resources.getQuantityString(R.plurals.findings_recorded_new_no_project, event.newCount, event.newCount)
                        }
                    )
                }
                if (event.reopenedCount > 0) {
                    add(resources.getQuantityString(R.plurals.findings_recorded_reopened, event.reopenedCount, event.reopenedCount))
                }
            }
            if (parts.isEmpty()) return@collectLatest
            val result = hostState.showSnackbar(
                message = parts.joinToString(" · "),
                actionLabel = resources.getString(R.string.findings_recorded_view),
                withDismissAction = true,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) openFindings()
        }
    }

    Box(Modifier.fillMaxSize()) {
        SnackbarHost(
            hostState = hostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 8.dp)
        )
    }
}
