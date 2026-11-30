package com.fearmikey.rf_reapr.ui.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.*
import com.fearmikey.rf_reapr.ui.components.ScrollbarLazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fearmikey.rf_reapr.R
import com.fearmikey.rf_reapr.domain.model.MenuLayout
import com.fearmikey.rf_reapr.domain.model.RiskLevel
import com.fearmikey.rf_reapr.ui.navigation.Screen
import androidx.compose.ui.tooling.preview.Preview
import com.fearmikey.rf_reapr.ui.settings.SettingsViewModel
import com.fearmikey.rf_reapr.ui.theme.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Expand/collapse duration of list-layout category cards; the auto-scroll waits for it. */
private const val CATEGORY_ANIM_MS = 250

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainMenuScreen(
    settingsViewModel: SettingsViewModel? = null,
    /** Open findings of the active project by severity; null hides the summary. */
    openFindings: Map<RiskLevel, Int>? = null,
    onNavigate: (String) -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val isPassiveMode by settingsViewModel?.isPassiveMode?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
    val appLaunchCount by settingsViewModel?.appLaunchCount?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(0) }
    val supportDialogNeverAsk by settingsViewModel?.supportDialogNeverAsk?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(false) }
    val favorites by settingsViewModel?.favoriteTools?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(emptySet<String>()) }
    val menuLayout by settingsViewModel?.menuLayout?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(MenuLayout.GRID) }
    val onToggleFavorite: (ToolkitTool) -> Unit = { tool -> settingsViewModel?.toggleFavoriteTool(tool.id) }

    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var showActiveWarning by remember { mutableStateOf(false) }
    // A tool Passive Mode blocks was tapped: explain why and offer to switch.
    var inhibitedTool by remember { mutableStateOf<ToolkitTool?>(null) }
    var showSupportDialog by remember { mutableStateOf(false) }

    LaunchedEffect(appLaunchCount, supportDialogNeverAsk) {
        if (settingsViewModel != null && appLaunchCount >= 3 && !supportDialogNeverAsk) {
            val lastShown = settingsViewModel.getSupportDialogLastShownLaunch()
            if (lastShown != appLaunchCount) {
                showSupportDialog = true
            }
        }
    }

    val onInhibitedClick: (ToolkitTool) -> Unit = { tool -> inhibitedTool = tool }

    var expandedCategory by rememberSaveable { mutableStateOf<ToolCategory?>(null) }
    // Scroll position (index, offset) from before the first category was expanded; restored on collapse.
    var positionBeforeExpand by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var categoryScrollJob by remember { mutableStateOf<Job?>(null) }

    val onCategoryClick: (ToolCategory) -> Unit = { category ->
        categoryScrollJob?.cancel()
        if (expandedCategory == category) {
            expandedCategory = null
            val restore = positionBeforeExpand
            positionBeforeExpand = null
            if (restore != null) {
                categoryScrollJob = scope.launch { listState.animateScrollToItem(restore.first, restore.second) }
            }
        } else {
            // Switching from one open category to another keeps the original position.
            if (expandedCategory == null) {
                positionBeforeExpand = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            }
            expandedCategory = category
            categoryScrollJob = scope.launch {
                delay(CATEGORY_ANIM_MS + 50L)
                val info = listState.layoutInfo
                val item = info.visibleItemsInfo.firstOrNull { it.key == category.name } ?: return@launch
                val viewportStart = info.viewportStartOffset + info.beforeContentPadding
                val viewportEnd = info.viewportEndOffset - info.afterContentPadding
                val overflow = item.offset + item.size - viewportEnd
                if (overflow > 0) {
                    // Bring the bottom into view, but never push the card's header off the top.
                    val maxScroll = item.offset - viewportStart
                    listState.animateScrollBy(minOf(overflow, maxScroll).coerceAtLeast(0).toFloat())
                }
            }
        }
    }
    var sheetCategory by rememberSaveable { mutableStateOf<ToolCategory?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val trimmedQuery = searchQuery.trim()
    val resources = LocalResources.current
    val filteredTools = remember(trimmedQuery, resources) {
        if (trimmedQuery.isBlank()) {
            emptyList()
        } else {
            ToolCatalog.searchable.filter { it.matches(trimmedQuery, resources) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.menu_title)) },
                actions = {
                    val modeSwitchLabel = stringResource(R.string.menu_mode_switch)
                    val modeSwitchState = stringResource(if (isPassiveMode) R.string.menu_mode_passive_badge else R.string.menu_mode_active_badge)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text = stringResource(if (isPassiveMode) R.string.menu_mode_stealth else R.string.menu_mode_detectable),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPassiveMode) NetworkGreen else PhysicalRed,
                            fontWeight = FontWeight.Bold
                        )
                        Switch(
                            checked = !isPassiveMode,
                            onCheckedChange = { active ->
                                if (active) {
                                    showActiveWarning = true
                                } else {
                                    settingsViewModel?.setPassiveMode(true)
                                }
                            },
                            modifier = Modifier
                                .padding(horizontal = 8.dp)
                                .semantics {
                                    contentDescription = modeSwitchLabel
                                    stateDescription = modeSwitchState
                                },
                            thumbContent = {
                                Icon(
                                    imageVector = if (isPassiveMode) Icons.Default.Lock else Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PhysicalRed,
                                checkedTrackColor = PhysicalRed.copy(alpha = 0.5f),
                                uncheckedThumbColor = NetworkGreen,
                                uncheckedTrackColor = NetworkGreen.copy(alpha = 0.5f)
                            )
                        )
                    }
                    IconButton(onClick = { onNavigate(Screen.Settings.route) }) {
                        Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.menu_settings))
                    }
                }
            )
        }
    ) { padding ->
        ScrollbarLazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "search_bar") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.menu_search_placeholder)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.menu_clear_search))
                            }
                        }
                    }
                )
            }

            if (trimmedQuery.isBlank()) {
                item(key = "engagement") {
                    ActiveEngagementCard(
                        onClick = { onNavigate(Screen.Engagement.route) },
                        onRunAudit = { onNavigate(Screen.AuditMode.route) },
                        openFindings = openFindings,
                        onOpenFindings = { onNavigate(Screen.Findings.route) }
                    )
                }
                item(key = "categories_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.menu_categories_header),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Surface(
                            color = (if (isPassiveMode) NetworkGreen else PhysicalRed).copy(alpha = 0.1f),
                            shape = MaterialTheme.shapes.extraSmall,
                            border = androidx.compose.foundation.BorderStroke(1.dp, if (isPassiveMode) NetworkGreen else PhysicalRed)
                        ) {
                            Text(
                                stringResource(if (isPassiveMode) R.string.menu_mode_passive_badge else R.string.menu_mode_active_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPassiveMode) NetworkGreen else PhysicalRed,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val favoriteTools = ToolCatalog.searchable.filter { it.id in favorites }
                if (favoriteTools.isNotEmpty()) {
                    item(key = "favorites") {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = ComplianceGold)
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Text(stringResource(R.string.menu_favorites), fontWeight = FontWeight.Bold)
                                }
                                favoriteTools.forEach { tool ->
                                    ToolItem(tool, isPassiveMode, settingsViewModel, onNavigate, onInhibitedClick, true) { onToggleFavorite(tool) }
                                }
                            }
                        }
                    }
                }

                when (menuLayout) {
                    MenuLayout.LIST -> ToolCategory.entries.forEach { category ->
                        item(key = category.name) {
                            CategoryCard(
                                favorites = favorites,
                                onToggleFavorite = onToggleFavorite,
                                category = category,
                                isExpanded = expandedCategory == category,
                                onClick = { onCategoryClick(category) },
                                tools = ToolCatalog.byCategory[category].orEmpty(),
                                isPassiveMode = isPassiveMode,
                                settingsViewModel = settingsViewModel,
                                onNavigate = onNavigate,
                                onInhibitedClick = onInhibitedClick
                            )
                        }
                    }

                    MenuLayout.GRID -> ToolCategory.entries.chunked(2).forEach { row ->
                        item(key = "grid_" + row.joinToString("_") { it.name }) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                row.forEach { category ->
                                    CategoryTile(
                                        category = category,
                                        toolCount = ToolCatalog.byCategory[category].orEmpty().size,
                                        onClick = { sheetCategory = category },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else if (filteredTools.isEmpty()) {
                item(key = "no_results") {
                    Text(
                        stringResource(R.string.menu_no_tools_match, trimmedQuery),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                }
            } else {
                item(key = "results_header") {
                    Text(
                        pluralStringResource(R.plurals.menu_results_count, filteredTools.size, filteredTools.size),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(filteredTools, key = { "result_${it.id}" }) { tool ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            ToolItem(tool, isPassiveMode, settingsViewModel, onNavigate, onInhibitedClick, tool.id in favorites) { onToggleFavorite(tool) }
                        }
                    }
                }
            }
        }
    }

    // Grid layout: the selected category's tools in a bottom sheet.
    sheetCategory?.let { category ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val closeSheetThen: (() -> Unit) -> Unit = { action ->
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                sheetCategory = null
                action()
            }
        }
        ModalBottomSheet(
            onDismissRequest = { sheetCategory = null },
            sheetState = sheetState
        ) {
            CategorySheetContent(
                category = category,
                tools = ToolCatalog.byCategory[category].orEmpty(),
                isPassiveMode = isPassiveMode,
                settingsViewModel = settingsViewModel,
                favorites = favorites,
                onToggleFavorite = onToggleFavorite,
                onNavigate = { route -> closeSheetThen { onNavigate(route) } },
                onInhibitedClick = { tool -> closeSheetThen { onInhibitedClick(tool) } }
            )
        }
    }

    inhibitedTool?.let { tool ->
        AlertDialog(
            onDismissRequest = { inhibitedTool = null },
            icon = { Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = PhysicalRed) },
            title = { Text(stringResource(R.string.menu_inhibited_dialog_title, stringResource(tool.nameRes))) },
            text = { Text(stringResource(R.string.menu_inhibited_dialog_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        settingsViewModel?.setPassiveMode(false)
                        inhibitedTool = null
                        onNavigate(tool.route)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PhysicalRed)
                ) {
                    Text(stringResource(R.string.menu_enable_and_open))
                }
            },
            dismissButton = {
                TextButton(onClick = { inhibitedTool = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showActiveWarning) {
        AlertDialog(
            onDismissRequest = { showActiveWarning = false },
            title = { Text(stringResource(R.string.menu_active_warning_title)) },
            text = {
                Text(
                    stringResource(R.string.menu_active_warning_message),
                    textAlign = TextAlign.Start
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        settingsViewModel?.setPassiveMode(false)
                        showActiveWarning = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PhysicalRed)
                ) {
                    Text(stringResource(R.string.menu_enable_active_mode))
                }
            },
            dismissButton = {
                TextButton(onClick = { showActiveWarning = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showSupportDialog) {
        AlertDialog(
            onDismissRequest = {
                settingsViewModel?.setSupportDialogLastShownLaunch(appLaunchCount)
                showSupportDialog = false
            },
            icon = {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = PhysicalRed,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.menu_support_title),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.menu_support_message),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    
                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            settingsViewModel?.setSupportDialogNeverAsk(true)
                            showSupportDialog = false
                            uriHandler.openUri("https://buymeacoffee.com/ximw7nxi1j")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.menu_buy_coffee))
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            settingsViewModel?.setSupportDialogLastShownLaunch(appLaunchCount)
                            showSupportDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.menu_ask_later))
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    TextButton(
                        onClick = {
                            settingsViewModel?.setSupportDialogNeverAsk(true)
                            showSupportDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            stringResource(R.string.menu_dont_ask_again),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {}
        )
    }
}

@Composable
private fun toolCountLabel(count: Int) = pluralStringResource(R.plurals.menu_tools_count, count, count)

@Composable
fun CategoryCard(
    category: ToolCategory,
    isExpanded: Boolean,
    onClick: () -> Unit,
    tools: List<ToolkitTool>,
    isPassiveMode: Boolean,
    settingsViewModel: SettingsViewModel?,
    onNavigate: (String) -> Unit,
    onInhibitedClick: (ToolkitTool) -> Unit,
    favorites: Set<String> = emptySet(),
    onToggleFavorite: (ToolkitTool) -> Unit = {}
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column {
            ListItem(
                headlineContent = { Text(stringResource(category.titleRes), fontWeight = FontWeight.Bold) },
                supportingContent = { Text(toolCountLabel(tools.size)) },
                leadingContent = { Icon(category.icon, contentDescription = null, tint = category.tint) },
                trailingContent = {
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null
                    )
                }
            )
            
            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(animationSpec = tween(CATEGORY_ANIM_MS)),
                exit = shrinkVertically(animationSpec = tween(CATEGORY_ANIM_MS))
            ) {
                Column(
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .fillMaxWidth()
                ) {
                    ToolList(tools, isPassiveMode, settingsViewModel, favorites, onToggleFavorite, onNavigate, onInhibitedClick)
                }
            }
        }
    }
}

/** Grid-layout category tile. */
@Composable
fun CategoryTile(
    category: ToolCategory,
    toolCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(onClick = onClick, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(category.icon, contentDescription = null, tint = category.tint, modifier = Modifier.size(32.dp))
            Text(
                stringResource(category.titleRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                toolCountLabel(toolCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Grid-layout bottom sheet body: the category header followed by its tools. */
@Composable
fun CategorySheetContent(
    category: ToolCategory,
    tools: List<ToolkitTool>,
    isPassiveMode: Boolean,
    settingsViewModel: SettingsViewModel?,
    favorites: Set<String>,
    onToggleFavorite: (ToolkitTool) -> Unit,
    onNavigate: (String) -> Unit,
    onInhibitedClick: (ToolkitTool) -> Unit
) {
    ScrollbarLazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 24.dp, end = 16.dp, bottom = 24.dp)
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                Icon(category.icon, contentDescription = null, tint = category.tint)
                Spacer(modifier = Modifier.width(16.dp))
                Text(stringResource(category.titleRes), style = MaterialTheme.typography.titleLarge)
            }
        }
        items(tools, key = { it.id }) { tool ->
            ToolItem(tool, isPassiveMode, settingsViewModel, onNavigate, onInhibitedClick, tool.id in favorites) { onToggleFavorite(tool) }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
        }
    }
}

/** A column of [ToolItem]s separated by thin dividers. */
@Composable
fun ToolList(
    tools: List<ToolkitTool>,
    isPassiveMode: Boolean,
    settingsViewModel: SettingsViewModel?,
    favorites: Set<String>,
    onToggleFavorite: (ToolkitTool) -> Unit,
    onNavigate: (String) -> Unit,
    onInhibitedClick: (ToolkitTool) -> Unit
) {
    val lastIndex = tools.size - 1
    tools.forEachIndexed { index, tool ->
        ToolItem(tool, isPassiveMode, settingsViewModel, onNavigate, onInhibitedClick, tool.id in favorites) { onToggleFavorite(tool) }
        if (index != lastIndex) {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
        }
    }
}

@Composable
fun ToolItem(
    tool: ToolkitTool,
    isPassiveMode: Boolean,
    settingsViewModel: SettingsViewModel?,
    onNavigate: (String) -> Unit,
    /** Called with the tool when Passive Mode blocks it. */
    onInhibitedClick: (ToolkitTool) -> Unit,
    isFavorite: Boolean = false,
    /** Null hides the star (e.g. in previews without a settings store). */
    onToggleFavorite: (() -> Unit)? = null
) {
    val toolName = stringResource(tool.nameRes)
    val isInhibited = isPassiveMode && tool.isAggressive
    val isApiKeyRequired = tool.requiresApiKey
    
    // Check if the required API key is missing
    val isApiKeyMissing = if (isApiKeyRequired) {
        when (tool.route) {
            Screen.HibpChecker.route -> settingsViewModel?.hibpApiKey?.collectAsStateWithLifecycle()?.value.isNullOrBlank()
            Screen.ShodanScanner.route -> settingsViewModel?.shodanApiKey?.collectAsStateWithLifecycle()?.value.isNullOrBlank()
            else -> false
        }
    } else {
        false
    }
    
    val isGreyedOut = isInhibited || isApiKeyMissing
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { 
                if (isInhibited) {
                    onInhibitedClick(tool)
                } else if (isApiKeyMissing) {
                    // Navigate to api keys with highlight param
                    val highlightArg = when (tool.route) {
                        Screen.HibpChecker.route -> "hibp"
                        Screen.ShodanScanner.route -> "shodan"
                        else -> null
                    }
                    onNavigate(Screen.ApiKeys.createRoute(highlightArg))
                } else {
                    onNavigate(tool.route)
                }
            }
            .padding(vertical = 8.dp)
            .alpha(if (isGreyedOut) 0.5f else 1f),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            Icon(
                imageVector = tool.icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = tool.tint ?: tool.category.tint
            )
            if (isInhibited) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    modifier = Modifier
                        .size(12.dp)
                        .align(Alignment.BottomEnd),
                    tint = PhysicalRed
                )
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = toolName, style = MaterialTheme.typography.labelLarge)
            if (isInhibited) {
                 Text(
                    text = stringResource(R.string.menu_inhibited_passive),
                    style = MaterialTheme.typography.bodySmall,
                    color = PhysicalRed
                )
            } else if (isApiKeyMissing) {
                Text(
                    text = stringResource(R.string.menu_requires_api_key),
                    style = MaterialTheme.typography.bodySmall,
                    color = PhysicalRed
                )
            } else {
                 Text(
                    text = stringResource(tool.descriptionRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (onToggleFavorite != null) {
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = stringResource(if (isFavorite) R.string.menu_remove_favorite else R.string.menu_add_favorite, toolName),
                    tint = if (isFavorite) ComplianceGold else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun MainMenuScreenPreview() {
    RF_REAPRTheme {
        MainMenuScreen(onNavigate = {})
    }
}
