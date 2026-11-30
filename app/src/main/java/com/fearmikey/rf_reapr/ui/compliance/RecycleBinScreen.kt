package com.fearmikey.rf_reapr.ui.compliance

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.Evidence
import com.fearmikey.rf_reapr.domain.model.EvidenceFolder
import com.fearmikey.rf_reapr.domain.model.EvidenceProject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecycleBinScreen(
    viewModel: RecycleBinViewModel,
    onBack: () -> Unit
) {
    val deletedProjects by viewModel.deletedProjects.collectAsStateWithLifecycle()
    val deletedFolders by viewModel.deletedFolders.collectAsStateWithLifecycle()
    val deletedEvidence by viewModel.deletedEvidence.collectAsStateWithLifecycle()
    val deletedAuditRuns by viewModel.deletedAuditRuns.collectAsStateWithLifecycle()
    val isEmpty by viewModel.isEmpty.collectAsStateWithLifecycle()

    val resources = LocalResources.current
    var showEmptyConfirm by remember { mutableStateOf(false) }
    /** A permanent delete awaiting confirmation: (what will be lost, the delete itself). */
    var pendingPurge by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }

    pendingPurge?.let { (description, purge) ->
        AlertDialog(
            onDismissRequest = { pendingPurge = null },
            icon = { Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.recycle_bin_purge_title)) },
            text = { Text(stringResource(R.string.recycle_bin_purge_body, description)) },
            confirmButton = {
                TextButton(
                    onClick = { purge(); pendingPurge = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { pendingPurge = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.recycle_bin_title))
                        Text(
                            stringResource(R.string.recycle_bin_auto_purge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (!isEmpty) {
                        IconButton(onClick = { showEmptyConfirm = true }) {
                            Icon(Icons.Default.DeleteForever, contentDescription = stringResource(R.string.recycle_bin_empty_bin), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (isEmpty) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.recycle_bin_is_empty), style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            ScrollbarLazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (deletedProjects.isNotEmpty()) {
                    item { Text(stringResource(R.string.recycle_bin_deleted_projects), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(deletedProjects) { project ->
                        TrashHierarchyItem(
                            name = project.name,
                            icon = Icons.Default.Folder,
                            deletedAt = project.deletedAt,
                            onRestore = { viewModel.restoreProject(project) },
                            onPurge = {
                                pendingPurge = resources.getString(R.string.recycle_bin_purge_project, project.name) to { viewModel.purgeProject(project) }
                            }
                        )
                    }
                }

                if (deletedAuditRuns.isNotEmpty()) {
                    item { Text(stringResource(R.string.recycle_bin_deleted_audit_runs), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(deletedAuditRuns, key = { "audit-${it.run.id}" }) { item ->
                        val run = item.run
                        val finished = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(run.finishedAt))
                        TrashHierarchyItem(
                            name = resources.getString(R.string.recycle_bin_audit_name, finished),
                            icon = Icons.Default.History,
                            deletedAt = run.deletedAt?.let(::Date),
                            detail = listOf(
                                resources.getString(R.string.recycle_bin_audit_grade, run.grade),
                                resources.getQuantityString(R.plurals.recycle_bin_audit_findings, run.findings.size, run.findings.size),
                                when {
                                    run.projectId == null -> resources.getString(R.string.recycle_bin_audit_no_project)
                                    item.projectDeleted -> resources.getString(R.string.recycle_bin_audit_project_in_bin, item.projectName ?: resources.getString(R.string.recycle_bin_audit_project_fallback))
                                    else -> item.projectName ?: resources.getString(R.string.recycle_bin_audit_project_fallback)
                                }
                            ).joinToString(" · "),
                            onRestore = { viewModel.restoreAuditRun(run) },
                            onPurge = {
                                pendingPurge = resources.getString(R.string.recycle_bin_purge_audit_run, finished) to { viewModel.purgeAuditRun(run) }
                            }
                        )
                    }
                }

                if (deletedFolders.isNotEmpty()) {
                    item { Text(stringResource(R.string.recycle_bin_deleted_folders), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    items(deletedFolders) { folder ->
                        TrashHierarchyItem(
                            name = folder.name,
                            icon = Icons.Default.FolderSpecial,
                            deletedAt = folder.deletedAt,
                            onRestore = { viewModel.restoreFolder(folder) },
                            onPurge = {
                                pendingPurge = resources.getString(R.string.recycle_bin_purge_folder, folder.name) to { viewModel.purgeFolder(folder) }
                            }
                        )
                    }
                }

                if (deletedEvidence.isNotEmpty()) {
                    item { Text(stringResource(R.string.recycle_bin_deleted_photos), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                    item {
                        ScrollbarLazyVerticalGrid(
                            columns = GridCells.Adaptive(100.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.heightIn(max = 2000.dp) // Large enough to scroll
                        ) {
                            items(deletedEvidence) { evidence ->
                                TrashPhotoItem(
                                    evidence = evidence,
                                    onRestore = { viewModel.restoreEvidence(evidence) },
                                    onPurge = { pendingPurge = resources.getString(R.string.recycle_bin_purge_photo) to { viewModel.purgeEvidence(evidence) } }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showEmptyConfirm) {
            AlertDialog(
                onDismissRequest = { showEmptyConfirm = false },
                title = { Text(stringResource(R.string.recycle_bin_empty_title)) },
                text = { Text(stringResource(R.string.recycle_bin_empty_body)) },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.emptyRecycleBin()
                            showEmptyConfirm = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text(stringResource(R.string.recycle_bin_empty_bin))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showEmptyConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
                }
            )
        }
    }
}

@Composable
fun TrashHierarchyItem(
    name: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    deletedAt: Date?,
    onRestore: () -> Unit,
    onPurge: () -> Unit,
    /** Optional extra line under the name (what the item is / where it belongs). */
    detail: String? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        ListItem(
            headlineContent = { Text(name) },
            leadingContent = { Icon(icon, contentDescription = null) },
            supportingContent = {
                val daysRemaining = deletedAt?.let {
                    val diff = it.time + TimeUnit.DAYS.toMillis(30) - System.currentTimeMillis()
                    (diff / TimeUnit.DAYS.toMillis(1)).coerceAtLeast(0)
                } ?: 30
                Column {
                    detail?.let { Text(it) }
                    Text(stringResource(R.string.recycle_bin_purges_in, daysRemaining), color = MaterialTheme.colorScheme.error)
                }
            },
            trailingContent = {
                Row {
                    IconButton(onClick = onRestore) {
                        Icon(Icons.Default.Restore, contentDescription = stringResource(R.string.action_restore))
                    }
                    IconButton(onClick = onPurge) {
                        Icon(Icons.Default.DeleteForever, contentDescription = stringResource(R.string.recycle_bin_purge), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
    }
}

@Composable
fun TrashPhotoItem(
    evidence: Evidence,
    onRestore: () -> Unit,
    onPurge: () -> Unit
) {
    Card(
        modifier = Modifier.aspectRatio(1f),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box {
            AsyncImage(
                model = File(evidence.filePath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.6f)
            )
            
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.4f)),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = onRestore, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Restore, contentDescription = stringResource(R.string.action_restore), tint = Color.White)
                }
                IconButton(onClick = onPurge, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.DeleteForever, contentDescription = stringResource(R.string.recycle_bin_purge), tint = Color.White)
                }
            }
        }
    }
}
