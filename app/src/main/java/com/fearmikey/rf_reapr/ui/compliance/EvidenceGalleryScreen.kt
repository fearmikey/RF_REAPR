package com.fearmikey.rf_reapr.ui.compliance

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.fearmikey.rf_reapr.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.fearmikey.rf_reapr.domain.model.Evidence
import com.fearmikey.rf_reapr.domain.model.EvidenceFolder
import com.fearmikey.rf_reapr.domain.model.EvidenceProject
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvidenceGalleryScreen(
    viewModel: EvidenceCaptureViewModel,
    onBack: () -> Unit,
    onNavigateToCapture: () -> Unit
) {
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val evidenceList by viewModel.evidenceList.collectAsStateWithLifecycle()
    val currentProject by viewModel.currentProject.collectAsStateWithLifecycle()
    val currentFolder by viewModel.currentFolder.collectAsStateWithLifecycle()
    
    var selectedEvidenceForDetail by remember { mutableStateOf<Evidence?>(null) }
    var showCreationDialog by remember { mutableStateOf<CreationType?>(null) }
    var showTransferDialog by remember { mutableStateOf<TransferType?>(null) }
    var showProjectSettings by remember { mutableStateOf(false) }
    
    // Multi-selection state
    val selectedIds = remember { mutableStateListOf<String>() }
    val isInSelectionMode = selectedIds.isNotEmpty()
    var isManualSelectionModeActive by remember { mutableStateOf(false) }
    
    val effectivelyInSelectionMode = isInSelectionMode || isManualSelectionModeActive
    val context = LocalContext.current

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importEvidence(context, uris)
            }
        }
    )

    // Handle back button for selection mode and navigation
    BackHandler(enabled = effectivelyInSelectionMode || currentFolder != null) {
        if (effectivelyInSelectionMode) {
            selectedIds.clear()
            isManualSelectionModeActive = false
        } else if (currentFolder != null) {
            viewModel.navigateUp()
        }
    }

    Scaffold(
        topBar = {
            if (effectivelyInSelectionMode) {
                SelectionTopBar(
                    selectedCount = selectedIds.size,
                    onClearSelection = { 
                        selectedIds.clear()
                        isManualSelectionModeActive = false
                    },
                    onMove = { if (selectedIds.isNotEmpty()) showTransferDialog = TransferType.MOVE },
                    onCopy = { if (selectedIds.isNotEmpty()) showTransferDialog = TransferType.COPY },
                    onDelete = {
                        selectedIds.forEach { fullId ->
                            val id = fullId.substringAfter(":")
                            if (fullId.startsWith("ev:")) {
                                evidenceList.find { it.id == id }?.let { viewModel.deleteEvidence(it) }
                            } else if (fullId.startsWith("fo:")) {
                                viewModel.deleteFolder(id)
                            }
                        }
                        selectedIds.clear()
                        isManualSelectionModeActive = false
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = currentFolder?.name ?: currentProject?.name ?: stringResource(R.string.evidence_gallery_title),
                                style = MaterialTheme.typography.titleLarge
                            )
                            if (currentProject != null && currentFolder != null) {
                                Text(
                                    text = currentProject!!.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (currentFolder != null) {
                                viewModel.navigateUp()
                            } else {
                                onBack()
                            }
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                    },
                    actions = {
                        IconButton(onClick = { isManualSelectionModeActive = true }) {
                            Icon(Icons.Default.Checklist, contentDescription = stringResource(R.string.evidence_gallery_select))
                        }

                        if (currentProject != null && currentFolder == null) {
                            IconButton(onClick = { showProjectSettings = true }) {
                                Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.evidence_gallery_project_settings))
                            }
                        }
                    }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            // The grid always renders the ViewModel's current folder contents, so a Crossfade
            // keyed on the folder only blended two copies of the same (new) content.
            run {
                // Always use SubFolderAndEvidenceGrid because any level can have both
                SubFolderAndEvidenceGrid(
                    folders = folders,
                    evidenceList = evidenceList,
                    selectedIds = selectedIds,
                    isInSelectionMode = effectivelyInSelectionMode,
                    onCreateFolder = { showCreationDialog = CreationType.FOLDER },
                    onTakeImages = onNavigateToCapture,
                    onImportPhotos = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onFolderClick = { clickedFolder ->
                        if (effectivelyInSelectionMode) {
                            val id = "fo:${clickedFolder.id}"
                            if (id in selectedIds) selectedIds.remove(id)
                            else selectedIds.add(id)
                        } else {
                            viewModel.selectFolder(clickedFolder)
                        }
                    },
                    onFolderLongClick = { clickedFolder ->
                        if (!effectivelyInSelectionMode) {
                            selectedIds.add("fo:${clickedFolder.id}")
                        }
                    },
                    onEvidenceClick = { evidence ->
                        if (effectivelyInSelectionMode) {
                            val id = "ev:${evidence.id}"
                            if (id in selectedIds) selectedIds.remove(id)
                            else selectedIds.add(id)
                        } else {
                            selectedEvidenceForDetail = evidence
                        }
                    },
                    onEvidenceLongClick = { evidence ->
                        if (!effectivelyInSelectionMode) {
                            selectedIds.add("ev:${evidence.id}")
                        }
                    }
                )
            }
        }

        if (showCreationDialog != null) {
            CreationDialog(
                type = showCreationDialog!!,
                onCreate = { name ->
                    viewModel.createFolder(name)
                    showCreationDialog = null
                },
                onDismiss = { showCreationDialog = null }
            )
        }

        if (showProjectSettings && currentProject != null) {
            ProjectSettingsDialog(
                project = currentProject!!,
                onUpdate = { gps, date, time ->
                    viewModel.updateProjectSettings(gps, date, time)
                },
                onDismiss = { showProjectSettings = false }
            )
        }

        selectedEvidenceForDetail?.let { evidence ->
            EvidenceDetailDialog(
                evidence = evidence,
                onDismiss = { selectedEvidenceForDetail = null },
                onMove = { 
                    selectedIds.clear()
                    selectedIds.add(evidence.id)
                    showTransferDialog = TransferType.MOVE 
                },
                onCopy = { 
                    selectedIds.clear()
                    selectedIds.add(evidence.id)
                    showTransferDialog = TransferType.COPY 
                },
                onDelete = {
                    viewModel.deleteEvidence(evidence)
                    selectedEvidenceForDetail = null
                },
                viewModel = viewModel
            )
        }

        showTransferDialog?.let { type ->
            currentProject?.let { project ->
                InternalTransferDialog(
                    type = type,
                    projectName = project.name,
                    folders = folders.filter { folder -> 
                        // Filter out currently selected folders to prevent moving into themselves
                        "fo:${folder.id}" !in selectedIds
                    },
                    onConfirm = { targetFolder ->
                        selectedIds.forEach { fullId ->
                            val id = fullId.substringAfter(":")
                            if (fullId.startsWith("ev:")) {
                                if (type == TransferType.MOVE) {
                                    viewModel.moveEvidence(id, project.id, targetFolder?.id)
                                } else {
                                    viewModel.copyEvidence(id, project.id, targetFolder?.id)
                                }
                            } else if (fullId.startsWith("fo:")) {
                                if (type == TransferType.MOVE) {
                                    viewModel.moveFolder(id, project.id, targetFolder?.id)
                                } else {
                                    viewModel.copyFolder(id, project.id, targetFolder?.id)
                                }
                            }
                        }
                        showTransferDialog = null
                        selectedIds.clear()
                        isManualSelectionModeActive = false
                        selectedEvidenceForDetail = null
                    },
                    onDismiss = { showTransferDialog = null },
                    onCreateFolder = { name ->
                        viewModel.createFolder(name)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    TopAppBar(
        title = { Text(stringResource(R.string.evidence_gallery_selected_count, selectedCount)) },
        navigationIcon = {
            IconButton(onClick = onClearSelection) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_clear))
            }
        },
        actions = {
            IconButton(onClick = onMove, enabled = selectedCount > 0) {
                Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = stringResource(R.string.evidence_gallery_move))
            }
            IconButton(onClick = onCopy, enabled = selectedCount > 0) {
                Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.action_copy))
            }
            IconButton(onClick = onDelete, enabled = selectedCount > 0) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    )
}

enum class TransferType { MOVE, COPY }
enum class CreationType { PROJECT, FOLDER }

@Composable
fun ProjectFolderGrid(
    projects: List<EvidenceProject>, 
    onProjectClick: (EvidenceProject) -> Unit
) {
    if (projects.isEmpty()) {
        EmptyState(stringResource(R.string.evidence_gallery_no_projects), Icons.Default.FolderOpen)
    } else {
        ScrollbarLazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(projects) { project ->
                FolderItem(
                    name = project.name,
                    icon = Icons.Default.Folder,
                    date = project.createdAt,
                    onClick = { onProjectClick(project) }
                )
            }
        }
    }
}

@Composable
fun SubFolderAndEvidenceGrid(
    folders: List<EvidenceFolder>,
    evidenceList: List<Evidence>,
    selectedIds: List<String>,
    isInSelectionMode: Boolean,
    onCreateFolder: () -> Unit,
    onTakeImages: () -> Unit,
    onImportPhotos: () -> Unit,
    onFolderClick: (EvidenceFolder) -> Unit,
    onFolderLongClick: (EvidenceFolder) -> Unit,
    onEvidenceClick: (Evidence) -> Unit,
    onEvidenceLongClick: (Evidence) -> Unit
) {
    ScrollbarLazyVerticalGrid(
        columns = GridCells.Adaptive(120.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Action Header
        item(span = { GridItemSpan(maxLineSpan) }) {
            ActionRow(
                onCreateFolder = onCreateFolder,
                onTakeImages = onTakeImages,
                onImportPhotos = onImportPhotos
            )
        }

        if (folders.isEmpty() && evidenceList.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState(stringResource(R.string.evidence_gallery_empty_folder), Icons.Default.FolderSpecial)
            }
        } else {
            items(folders) { folder ->
                FolderItem(
                    name = folder.name,
                    icon = Icons.Default.FolderSpecial,
                    date = folder.createdAt,
                    isSelected = "fo:${folder.id}" in selectedIds,
                    isInSelectionMode = isInSelectionMode,
                    onClick = { onFolderClick(folder) },
                    onLongClick = { onFolderLongClick(folder) }
                )
            }
            items(evidenceList) { evidence ->
                GalleryItem(
                    evidence = evidence,
                    isSelected = "ev:${evidence.id}" in selectedIds,
                    isInSelectionMode = isInSelectionMode,
                    onItemClick = { onEvidenceClick(it) },
                    onItemLongClick = { onEvidenceLongClick(it) }
                )
            }
        }
    }
}

@Composable
fun ActionRow(
    onCreateFolder: () -> Unit,
    onTakeImages: () -> Unit,
    onImportPhotos: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ActionCard(
            text = stringResource(R.string.evidence_gallery_create_folder),
            icon = Icons.Default.CreateNewFolder,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.weight(1f),
            onClick = onCreateFolder
        )
        ActionCard(
            text = stringResource(R.string.evidence_gallery_take_images),
            icon = Icons.Default.AddAPhoto,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.weight(1f),
            onClick = onTakeImages
        )
        ActionCard(
            text = stringResource(R.string.evidence_gallery_import_photos),
            icon = Icons.Default.FileUpload,
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.weight(1f),
            onClick = onImportPhotos
        )
    }
}

@Composable
fun ActionCard(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(80.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = color),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = androidx.compose.ui.unit.TextUnit.Unspecified
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderItem(
    name: String, 
    icon: androidx.compose.ui.graphics.vector.ImageVector, 
    date: Date, 
    isSelected: Boolean = false,
    isInSelectionMode: Boolean = false,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 8.dp else 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
        ),
        border = if (isSelected) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary), width = 3.dp) else null
    ) {
        Box {
            Column(
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sdf = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                Text(text = sdf.format(date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Selection indicator
            if (isInSelectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryItem(
    evidence: Evidence, 
    isSelected: Boolean,
    isInSelectionMode: Boolean,
    onItemClick: (Evidence) -> Unit, 
    onItemLongClick: (Evidence) -> Unit
) {
    Card(
        modifier = Modifier
            .aspectRatio(1f)
            .combinedClickable(
                onClick = { onItemClick(evidence) },
                onLongClick = { onItemLongClick(evidence) }
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 8.dp else 2.dp),
        border = if (isSelected) CardDefaults.outlinedCardBorder().copy(brush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary), width = 3.dp) else null
    ) {
        Box {
            AsyncImage(
                model = File(evidence.filePath), 
                contentDescription = null, 
                contentScale = ContentScale.Crop, 
                modifier = Modifier.fillMaxSize().then(
                    if (isSelected) Modifier.background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)) else Modifier
                )
            )
            
            // Selection indicator
            if (isInSelectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            if (evidence.hasStego) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.8f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.Lock, 
                        contentDescription = stringResource(R.string.evidence_gallery_hidden_data), 
                        tint = Color.White, 
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyState(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(16.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
fun EvidenceDetailDialog(
    evidence: Evidence, 
    onDismiss: () -> Unit,
    onMove: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    viewModel: EvidenceCaptureViewModel
) {
    var showStegoDialog by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color.Black
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = File(evidence.filePath),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().align(Alignment.Center),
                    contentScale = ContentScale.Fit
                )
                
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(bottom = 48.dp, start = 24.dp, end = 24.dp, top = 24.dp)
                        .fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sdf = SimpleDateFormat("MMM dd, yyyy - HH:mm:ss", Locale.getDefault())
                        Text(
                            text = sdf.format(evidence.timestamp),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        IconButton(onClick = { showStegoDialog = true }) {
                            Icon(
                                imageVector = if (evidence.hasStego) Icons.Default.LockOpen else Icons.Default.VpnKey,
                                contentDescription = stringResource(R.string.evidence_gallery_stego_vault),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    
                    if (evidence.latitude != null && evidence.longitude != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.evidence_gallery_gps, String.format(Locale.US, "%.6f", evidence.latitude), String.format(Locale.US, "%.6f", evidence.longitude)),
                            color = Color.LightGray,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    
                    if (evidence.notes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = evidence.notes,
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    EvidenceIntegrityRow(
                        evidence = evidence,
                        verify = { viewModel.verifyIntegrity(it) },
                        contentColor = Color.LightGray
                    )
                    if (evidence.findingId != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.evidence_gallery_linked_finding),
                            color = Color.LightGray,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onMove,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.evidence_gallery_move))
                        }
                        Button(
                            onClick = onCopy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_copy))
                        }
                    }
                }
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(top = 48.dp, start = 16.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = Color.White)
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete), tint = Color.White)
                    }
                }
            }
        }

        if (showStegoDialog) {
            StegoVaultDialog(
                evidence = evidence,
                onDismiss = { showStegoDialog = false },
                viewModel = viewModel
            )
        }
    }
}

@Composable
fun StegoVaultDialog(
    evidence: Evidence,
    onDismiss: () -> Unit,
    viewModel: EvidenceCaptureViewModel
) {
    var passphrase by remember { mutableStateOf("") }
    var secretMessage by remember { mutableStateOf("") }
    var revealedMessage by remember { mutableStateOf<String?>(null) }
    var isRevealing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    
    val coroutineScope = rememberCoroutineScope()
    val decryptionFailedText = stringResource(R.string.evidence_gallery_decryption_failed)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { 
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.VpnKey, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(if (evidence.hasStego) R.string.evidence_gallery_vault_decrypt_title else R.string.evidence_gallery_vault_secure_title))
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (!evidence.hasStego) {
                    Text(
                        stringResource(R.string.evidence_gallery_vault_hide_help),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = secretMessage,
                        onValueChange = { secretMessage = it },
                        label = { Text(stringResource(R.string.evidence_gallery_secret_message)) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )
                } else if (revealedMessage != null) {
                    Text(stringResource(R.string.evidence_gallery_decrypted_message), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = revealedMessage!!,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                if (revealedMessage == null) {
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text(stringResource(R.string.evidence_gallery_passphrase)) },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true
                    )
                }

                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
                
                if (isRevealing) {
                    Spacer(Modifier.height(16.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            if (revealedMessage == null) {
                Button(
                    onClick = {
                        if (evidence.hasStego) {
                            isRevealing = true
                            error = null
                            coroutineScope.launch {
                                val result = viewModel.revealData(evidence, passphrase)
                                isRevealing = false
                                if (result.isSuccess) {
                                    revealedMessage = result.getOrNull()
                                } else {
                                    error = result.exceptionOrNull()?.message ?: decryptionFailedText
                                }
                            }
                        } else {
                            viewModel.hideData(evidence, secretMessage, passphrase)
                            onDismiss()
                        }
                    },
                    enabled = passphrase.isNotBlank() && (evidence.hasStego || secretMessage.isNotBlank()) && !isRevealing
                ) {
                    Text(stringResource(if (evidence.hasStego) R.string.evidence_gallery_decrypt else R.string.evidence_gallery_encrypt_hide))
                }
            } else {
                Button(onClick = onDismiss) { Text(stringResource(R.string.evidence_gallery_done)) }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
fun InternalTransferDialog(
    type: TransferType,
    projectName: String,
    folders: List<EvidenceFolder>,
    onConfirm: (EvidenceFolder?) -> Unit,
    onDismiss: () -> Unit,
    onCreateFolder: (String) -> Unit
) {
    var selectedFolder by remember { mutableStateOf<EvidenceFolder?>(null) }
    var isRootSelected by remember { mutableStateOf(false) }
    var isCreatingFolder by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (type == TransferType.MOVE) R.string.evidence_gallery_move_within else R.string.evidence_gallery_copy_within, projectName)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isCreatingFolder) {
                    Text(stringResource(R.string.evidence_gallery_new_folder_in, projectName), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        label = { Text(stringResource(R.string.evidence_gallery_folder_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.evidence_gallery_select_target), style = MaterialTheme.typography.labelMedium)
                        TextButton(
                            onClick = { isCreatingFolder = true },
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.evidence_gallery_new_folder), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    
                    Spacer(Modifier.height(8.dp))
                    
                    ScrollbarLazyColumn(modifier = Modifier.heightIn(max = 250.dp)) {
                        item {
                            ListItem(
                                headlineContent = { Text(stringResource(R.string.evidence_gallery_project_root)) },
                                modifier = Modifier.clickable { 
                                    isRootSelected = true
                                    selectedFolder = null
                                },
                                leadingContent = { RadioButton(selected = isRootSelected, onClick = null) }
                            )
                        }
                        
                        items(folders) { folder ->
                            ListItem(
                                headlineContent = { Text(folder.name) },
                                modifier = Modifier.clickable { 
                                    selectedFolder = folder
                                    isRootSelected = false
                                },
                                leadingContent = { RadioButton(selected = selectedFolder == folder, onClick = null) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (isCreatingFolder) {
                Button(
                    onClick = {
                        if (newFolderName.isNotBlank()) {
                            onCreateFolder(newFolderName)
                            isCreatingFolder = false
                            newFolderName = ""
                        }
                    },
                    enabled = newFolderName.isNotBlank()
                ) {
                    Text(stringResource(R.string.evidence_gallery_create_select))
                }
            } else {
                Button(
                    onClick = { onConfirm(selectedFolder) },
                    enabled = isRootSelected || selectedFolder != null
                ) {
                    Text(stringResource(if (type == TransferType.MOVE) R.string.evidence_gallery_move else R.string.action_copy))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = { 
                    if (isCreatingFolder) {
                        isCreatingFolder = false
                        newFolderName = ""
                    } else {
                        onDismiss()
                    }
                }
            ) { 
                Text(stringResource(if (isCreatingFolder) R.string.action_back else R.string.action_cancel)) 
            }
        }
    )
}

@Composable
fun CreationDialog(type: CreationType, onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (type == CreationType.PROJECT) R.string.evidence_gallery_new_project else R.string.evidence_gallery_new_folder)) },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.evidence_gallery_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onCreate(name) }, enabled = name.isNotBlank()) { Text(stringResource(R.string.evidence_gallery_create)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
fun ProjectSettingsDialog(
    project: EvidenceProject,
    onUpdate: (gps: Boolean, date: Boolean, time: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var showGps by remember { mutableStateOf(project.showGps) }
    var showDate by remember { mutableStateOf(project.showDate) }
    var showTimestamp by remember { mutableStateOf(project.showTimestamp) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.evidence_gallery_watermark_title)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.evidence_gallery_watermark_help), style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(16.dp))
                
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { showGps = !showGps }) {
                    Checkbox(checked = showGps, onCheckedChange = { showGps = it })
                    Text(stringResource(R.string.evidence_gallery_gps_coordinates))
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { showDate = !showDate }) {
                    Checkbox(checked = showDate, onCheckedChange = { showDate = it })
                    Text(stringResource(R.string.evidence_gallery_date_format))
                }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { showTimestamp = !showTimestamp }) {
                    Checkbox(checked = showTimestamp, onCheckedChange = { showTimestamp = it })
                    Text(stringResource(R.string.evidence_gallery_timestamp_format))
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onUpdate(showGps, showDate, showTimestamp)
                onDismiss()
            }) {
                Text(stringResource(R.string.evidence_gallery_save_settings))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
