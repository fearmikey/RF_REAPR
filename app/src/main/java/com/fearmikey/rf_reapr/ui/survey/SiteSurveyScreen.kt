package com.fearmikey.rf_reapr.ui.survey

import android.graphics.BitmapFactory
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import com.fearmikey.rf_reapr.ui.components.verticalScrollWithScrollbar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.repository.SiteSurveyInfo
import com.fearmikey.rf_reapr.domain.service.HeatPoint
import com.fearmikey.rf_reapr.domain.service.SignalHeatmap
import com.fearmikey.rf_reapr.domain.service.SignalQuality
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Walk-around Wi-Fi site survey: tap where you are standing on the floor plan to measure. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SiteSurveyScreen(viewModel: SiteSurveyViewModel, onBack: () -> Unit) {
    val current by viewModel.current.collectAsStateWithLifecycle()
    val projectName by viewModel.projectName.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() }
    }
    // Back from an open survey returns to the list rather than leaving the tool.
    BackHandler(enabled = current != null) { viewModel.close() }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(current?.name ?: stringResource(R.string.site_survey_title))
                        Text(
                            projectName ?: stringResource(R.string.geo_survey_no_active_project),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { if (current != null) viewModel.close() else onBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { padding ->
        val survey = current
        if (survey == null) SurveyList(viewModel, Modifier.padding(padding))
        else SurveyCanvas(viewModel, survey, Modifier.padding(padding))
    }
}

@Composable
private fun SurveyList(viewModel: SiteSurveyViewModel, modifier: Modifier) {
    val surveys by viewModel.surveys.collectAsStateWithLifecycle()
    var showCreate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<SiteSurveyInfo?>(null) }

    ScrollbarLazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "intro") {
            Text(
                stringResource(R.string.site_survey_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item(key = "new") {
            Button(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.site_survey_new))
            }
        }
        if (surveys.isEmpty()) {
            item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Map, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.site_survey_none_yet), style = MaterialTheme.typography.titleSmall)
                }
            }
        }
        items(surveys, key = { it.id }) { survey ->
            Card(Modifier.fillMaxWidth().clickable { viewModel.open(survey) }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(survey.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            pluralStringResource(R.plurals.site_survey_points, survey.pointCount, survey.pointCount) + " · " +
                                SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(survey.createdAt)) +
                                if (survey.floorPlanPath == null) " · " + stringResource(R.string.site_survey_blank_grid) else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { confirmDelete = survey }) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.site_survey_cd_delete, survey.name))
                    }
                }
            }
        }
    }

    if (showCreate) CreateSurveyDialog(onDismiss = { showCreate = false }) { name, uri ->
        showCreate = false
        viewModel.create(name, uri)
    }
    confirmDelete?.let { survey ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.site_survey_delete_title, survey.name)) },
            text = { Text(stringResource(R.string.site_survey_delete_body, survey.pointCount)) },
            confirmButton = { TextButton(onClick = { viewModel.delete(survey); confirmDelete = null }) { Text(stringResource(R.string.action_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

@Composable
private fun CreateSurveyDialog(onDismiss: () -> Unit, onCreate: (String, String?) -> Unit) {
    var name by remember { mutableStateOf("") }
    var planUri by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { planUri = it.toString() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.site_survey_new)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(stringResource(R.string.site_survey_name_hint)) }, singleLine = true)
                OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(if (planUri == null) stringResource(R.string.site_survey_choose_plan) else stringResource(R.string.site_survey_plan_selected))
                }
                Text(
                    stringResource(R.string.site_survey_plan_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = { TextButton(onClick = { onCreate(name, planUri) }) { Text(stringResource(R.string.site_survey_create)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } }
    )
}

@Composable
private fun SurveyCanvas(viewModel: SiteSurveyViewModel, survey: SiteSurveyInfo, modifier: Modifier) {
    val samples by viewModel.samples.collectAsStateWithLifecycle()
    val networks by viewModel.networks.collectAsStateWithLifecycle()
    val heatmap by viewModel.heatmap.collectAsStateWithLifecycle()
    val measuring by viewModel.measuring.collectAsStateWithLifecycle()
    var showNetworks by remember { mutableStateOf(false) }
    var pointToDelete by remember { mutableStateOf<Long?>(null) }

    val plan by produceState<ImageBitmap?>(null, survey.floorPlanPath) {
        value = survey.floorPlanPath?.let { path -> withContext(Dispatchers.IO) { decodePlan(path) } }
    }
    val aspect = plan?.let { it.width.toFloat() / it.height } ?: (4f / 3f)

    // One position per measured point (a point has one row per access point heard there).
    val positions = remember(samples) { samples.groupBy { it.pointId }.map { (id, atPoint) -> Triple(id, atPoint.first().x, atPoint.first().y) } }
    val cols = 36
    val rows = (cols / aspect).roundToInt().coerceIn(12, 72)
    val grid = remember(heatmap.points, cols, rows) { SignalHeatmap.grid(heatmap.points, cols, rows) }
    val coverage = remember(grid) { SignalHeatmap.coverage(grid) }
    val tapRadiusPx = with(LocalDensity.current) { 22.dp.toPx() }
    val labelPaint = remember { Paint().apply { isAntiAlias = true; textAlign = Paint.Align.CENTER; color = android.graphics.Color.WHITE } }
    val labelSizePx = with(LocalDensity.current) { 10.dp.toPx() }
    val description = heatmap.selection?.let {
        stringResource(R.string.site_survey_plan_description_showing, positions.size, it.ssid.ifBlank { stringResource(R.string.site_survey_hidden_network_plain) })
    } ?: stringResource(R.string.site_survey_plan_description, positions.size)

    Column(modifier.fillMaxSize().verticalScrollWithScrollbar(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Network selector
        Box {
            OutlinedButton(onClick = { showNetworks = true }, enabled = networks.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                Text(
                    heatmap.selection?.let { it.ssid.ifBlank { stringResource(R.string.site_survey_hidden_network) } + (it.bssid?.let { b -> " · $b" } ?: (" · " + stringResource(R.string.site_survey_all_access_points))) }
                        ?: stringResource(R.string.site_survey_no_measurements),
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = showNetworks, onDismissRequest = { showNetworks = false }) {
                networks.take(40).forEach { network ->
                    DropdownMenuItem(
                        text = {
                            Text("${network.ssid.ifBlank { stringResource(R.string.site_survey_hidden_network) }}  ${network.bestRssi} dBm · ${network.bands.sorted().joinToString("/")}")
                        },
                        onClick = { showNetworks = false; viewModel.select(NetworkSelection(network.ssid)) }
                    )
                }
            }
        }
        if (heatmap.accessPoints.size > 1) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val selection = heatmap.selection
                FilterChip(
                    selected = selection?.bssid == null,
                    onClick = { selection?.let { viewModel.select(NetworkSelection(it.ssid)) } },
                    label = { Text(stringResource(R.string.site_survey_all_aps)) }
                )
                heatmap.accessPoints.forEach { ap ->
                    FilterChip(
                        selected = selection?.bssid == ap.bssid,
                        onClick = { viewModel.select(NetworkSelection(ap.ssid, ap.bssid)) },
                        label = { Text("${ap.bssid?.takeLast(8)} · ${ap.bands.sorted().joinToString("/")}") }
                    )
                }
            }
        }

        // Plan + heatmap + points
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(aspect)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .semantics { contentDescription = description }
                .pointerInput(positions) {
                    detectTapGestures { tap ->
                        val hit = positions.minByOrNull { (_, x, y) -> hypot(x * size.width - tap.x, y * size.height - tap.y) }
                            ?.takeIf { (_, x, y) -> hypot(x * size.width - tap.x, y * size.height - tap.y) <= tapRadiusPx }
                        if (hit != null) pointToDelete = hit.first
                        else viewModel.measure(tap.x / size.width, tap.y / size.height)
                    }
                }
        ) {
            plan?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
            Canvas(Modifier.fillMaxSize()) {
                val cellW = size.width / cols
                val cellH = size.height / rows
                if (plan == null) {
                    // Blank grid backdrop so positions can be judged without a plan.
                    val line = Color.Gray.copy(alpha = 0.25f)
                    for (i in 1 until 8) {
                        drawLine(line, Offset(size.width * i / 8, 0f), Offset(size.width * i / 8, size.height))
                        drawLine(line, Offset(0f, size.height * i / 8), Offset(size.width, size.height * i / 8))
                    }
                }
                for (row in 0 until rows) {
                    for (col in 0 until cols) {
                        val value = grid[row * cols + col]
                        if (!value.isNaN()) {
                            // Slight overlap hides hairline seams between cells.
                            drawRect(Color(SignalHeatmap.colorArgb(value)), Offset(col * cellW, row * cellH), Size(cellW + 0.5f, cellH + 0.5f))
                        }
                    }
                }
                val byPosition = heatmap.points.associateBy { it.x to it.y }
                labelPaint.textSize = labelSizePx
                positions.forEach { (_, x, y) ->
                    val center = Offset(x * size.width, y * size.height)
                    val reading: HeatPoint? = byPosition[x to y]
                    drawCircle(Color.Black.copy(alpha = 0.75f), radius = labelSizePx * 1.5f, center = center)
                    drawCircle(Color.White, radius = labelSizePx * 1.5f, center = center, style = Stroke(width = 2f))
                    val label = reading?.rssi?.takeIf { it > SignalHeatmap.NOT_HEARD_RSSI }?.toString() ?: "–"
                    drawContext.canvas.nativeCanvas.drawText(label, center.x, center.y + labelSizePx * 0.35f, labelPaint)
                }
            }
            if (measuring) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
        }

        Text(
            if (positions.isEmpty()) stringResource(R.string.site_survey_tap_first)
            else stringResource(R.string.site_survey_tap_more),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Legend
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(-50, -60, -67, -75, -85).forEach { dbm ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(Color(SignalHeatmap.colorArgb(dbm.toFloat(), alpha = 255))))
                    Text(" $dbm", style = MaterialTheme.typography.labelSmall)
                }
            }
            Text("dBm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Summary
        if (heatmap.points.isNotEmpty()) {
            val heard = heatmap.points.filter { it.rssi > SignalHeatmap.NOT_HEARD_RSSI }
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.site_survey_coverage_summary), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    coverage?.let {
                        Text(stringResource(R.string.site_survey_coverage_line, (it * 100).roundToInt(), SignalQuality.GOOD.minRssi))
                    }
                    if (heard.isNotEmpty()) {
                        Text(
                            stringResource(R.string.site_survey_signal_range, heard.maxOf { it.rssi }, heard.minOf { it.rssi }, heatmap.points.size - heard.size, heatmap.points.size),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    val dead = heatmap.points.count { SignalQuality.of(it.rssi.toFloat()) >= SignalQuality.WEAK }
                    if (dead > 0) {
                        Text(
                            pluralStringResource(R.plurals.site_survey_dead_zones, dead, dead, SignalQuality.FAIR.minRssi),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Text(
                        stringResource(R.string.site_survey_uncoloured_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        OutlinedButton(onClick = viewModel::undoLastPoint, enabled = positions.isNotEmpty() && !measuring) {
            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.site_survey_undo_last))
        }
        Text(
            stringResource(R.string.site_survey_throttle_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    pointToDelete?.let { pointId ->
        AlertDialog(
            onDismissRequest = { pointToDelete = null },
            title = { Text(stringResource(R.string.site_survey_remove_title)) },
            confirmButton = { TextButton(onClick = { viewModel.deletePoint(pointId); pointToDelete = null }) { Text(stringResource(R.string.site_survey_remove)) } },
            dismissButton = { TextButton(onClick = { pointToDelete = null }) { Text(stringResource(R.string.action_cancel)) } }
        )
    }
}

/** Decodes the floor plan downsampled to at most ~2000 px on its long edge. */
private fun decodePlan(path: String): ImageBitmap? {
    if (!File(path).isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 2000) sample *= 2
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}
