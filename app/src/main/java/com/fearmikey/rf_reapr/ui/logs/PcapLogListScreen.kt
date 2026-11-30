package com.fearmikey.rf_reapr.ui.logs

import android.content.Intent
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.fearmikey.rf_reapr.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PcapLogListScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var pcapFiles by remember { mutableStateOf(listOf<File>()) }
    val exportPcapTitle = stringResource(R.string.pcap_logs_export_pcap)

    // Load files
    LaunchedEffect(Unit) {
        val pcapDir = File(context.filesDir, "pcaps")
        if (pcapDir.exists()) {
            pcapFiles = pcapDir.listFiles()?.asSequence()?.filter { it.extension == "pcap" }?.sortedByDescending { it.lastModified() }?.toList() ?: emptyList()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.pcap_logs_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val pcapDir = File(context.filesDir, "pcaps")
                            if (pcapDir.exists()) {
                                pcapDir.listFiles()?.forEach { it.delete() }
                                pcapFiles = emptyList()
                            }
                        }
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.pcap_logs_clear_all))
                    }
                }
            )
        }
    ) { padding ->
        if (pcapFiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.pcap_logs_empty), style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            ScrollbarLazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = pcapFiles,
                    key = { it.absolutePath }
                ) { file ->
                    PcapFileCard(
                        file = file,
                        onDelete = {
                            if (file.delete()) {
                                pcapFiles = pcapFiles.filter { it.absolutePath != file.absolutePath }
                            }
                        },
                        onExport = {
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/vnd.tcpdump.pcap"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, exportPcapTitle))
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun PcapFileCard(
    file: File,
    onDelete: () -> Unit,
    onExport: () -> Unit
) {
    val date = remember(file.lastModified()) {
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(file.lastModified()))
    }
    
    val sizeKb = file.length() / 1024

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = date, 
                    style = MaterialTheme.typography.labelMedium, 
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Row {
                    IconButton(onClick = onExport, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Share, 
                            contentDescription = stringResource(R.string.action_export),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete, 
                            contentDescription = stringResource(R.string.action_delete), 
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = file.name, 
                style = MaterialTheme.typography.titleMedium, 
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.pcap_logs_size_kb, sizeKb),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
