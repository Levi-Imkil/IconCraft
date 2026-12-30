package com.iconcraft.studio.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iconcraft.studio.R
import com.iconcraft.studio.model.AppIconOverride
import com.iconcraft.studio.model.IconEngineType
import com.iconcraft.studio.model.InstalledAppInfo
import com.iconcraft.studio.ui.MainUiState
import com.iconcraft.studio.ui.MainViewModel
import com.iconcraft.studio.ui.components.RenderedAppIcon

private enum class AppFilter { ALL, NEW, OVERRIDE, AI_CACHED }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AppsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    startInMultiSelect: Boolean = false,
    onConsumedMultiSelectTrigger: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(AppFilter.ALL) }
    var multiSelectMode by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var editingInitialEngine by remember { mutableStateOf<IconEngineType?>(null) }
    var showBatchConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(startInMultiSelect) {
        if (startInMultiSelect) {
            multiSelectMode = true
            onConsumedMultiSelectTrigger()
        }
    }

    val overrides = state.activeProject.overrides
    val filteredApps = remember(state.installedApps, query, filter, overrides) {
        state.installedApps.filter { app ->
            val matchesQuery = query.isBlank() ||
                app.label.contains(query, ignoreCase = true) ||
                app.packageName.contains(query, ignoreCase = true)
            val override = overrides[app.componentName]
            val matchesFilter = when (filter) {
                AppFilter.ALL -> true
                AppFilter.NEW -> app.isNewlyInstalled
                AppFilter.OVERRIDE -> override != null
                AppFilter.AI_CACHED -> override?.cachedAiImagePath != null
            }
            matchesQuery && matchesFilter
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search & Multi-select Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.apps_search_hint), maxLines = 1) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        multiSelectMode = !multiSelectMode
                        if (!multiSelectMode) viewModel.clearSelection()
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (multiSelectMode) stringResource(R.string.done) else stringResource(R.string.apps_batch_ai_short),
                        maxLines = 1
                    )
                }
                IconButton(onClick = { viewModel.refreshApps() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
                }
            }

            // Filter Chips + Multi-select toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = filter == AppFilter.ALL,
                    onClick = { filter = AppFilter.ALL },
                    label = { Text(stringResource(R.string.apps_filter_all)) }
                )
                FilterChip(
                    selected = filter == AppFilter.NEW,
                    onClick = { filter = AppFilter.NEW },
                    label = {
                        Text(
                            if (state.newlyInstalledCount > 0) "${stringResource(R.string.apps_filter_new)} (${state.newlyInstalledCount})"
                            else stringResource(R.string.apps_filter_new)
                        )
                    }
                )
                FilterChip(
                    selected = filter == AppFilter.OVERRIDE,
                    onClick = { filter = AppFilter.OVERRIDE },
                    label = { Text(stringResource(R.string.apps_filter_override)) }
                )
                FilterChip(
                    selected = filter == AppFilter.AI_CACHED,
                    onClick = { filter = AppFilter.AI_CACHED },
                    label = { Text(stringResource(R.string.apps_filter_ai)) }
                )
                FilterChip(
                    selected = multiSelectMode,
                    onClick = {
                        multiSelectMode = !multiSelectMode
                        if (!multiSelectMode) viewModel.clearSelection()
                    },
                    label = {
                        Text(
                            if (multiSelectMode) stringResource(R.string.apps_exit_select)
                            else stringResource(R.string.apps_multi_select)
                        )
                    }
                )
            }

            // Pinned New Unadapted Apps Banner
            if (state.newlyInstalledCount > 0) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.NewReleases, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = stringResource(R.string.apps_new_banner_title, state.newlyInstalledCount),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        TextButton(onClick = { viewModel.markAllAppsAdapted() }) {
                            Text(stringResource(R.string.apps_new_banner_action))
                        }
                    }
                }
            }

            if (filteredApps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.apps_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = if (multiSelectMode || state.selectedComponents.isNotEmpty()) 96.dp else 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredApps, key = { it.componentName }) { app ->
                        val override = overrides[app.componentName]
                        val selected = app.componentName in state.selectedComponents
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (multiSelectMode) viewModel.toggleAppSelection(app.componentName)
                                        else {
                                            editingInitialEngine = null
                                            editingApp = app
                                        }
                                    },
                                    onLongClick = {
                                        multiSelectMode = true
                                        viewModel.toggleAppSelection(app.componentName)
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (multiSelectMode) {
                                    Checkbox(
                                        checked = selected,
                                        onCheckedChange = { viewModel.toggleAppSelection(app.componentName) }
                                    )
                                }
                                RenderedAppIcon(
                                    viewModel = viewModel,
                                    app = app,
                                    renderVersion = state.renderVersion,
                                    size = 44.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                when {
                                    app.isNewlyInstalled -> SuggestionChip(
                                        onClick = {
                                            editingInitialEngine = null
                                            editingApp = app
                                        },
                                        label = { Text(stringResource(R.string.apps_filter_new)) }
                                    )
                                    override?.engineType == IconEngineType.AI_REDRAW -> Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = "AI",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    override != null -> Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Custom",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (!multiSelectMode) {
                                    IconButton(
                                        onClick = {
                                            editingInitialEngine = IconEngineType.AI_REDRAW
                                            editingApp = app
                                        }
                                    ) {
                                        Icon(
                                            Icons.Rounded.AutoAwesome,
                                            contentDescription = stringResource(R.string.engine_ai_redraw),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Multi-select Action Bar
        if (multiSelectMode || state.selectedComponents.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                tonalElevation = 6.dp,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.apps_selected_count, state.selectedComponents.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(
                            onClick = {
                                if (state.selectedComponents.size == filteredApps.size && filteredApps.isNotEmpty()) {
                                    viewModel.clearSelection()
                                } else {
                                    viewModel.selectAllVisible(filteredApps.map { it.componentName })
                                }
                            }
                        ) {
                            Text(
                                if (state.selectedComponents.size == filteredApps.size && filteredApps.isNotEmpty()) {
                                    stringResource(R.string.apps_clear_selection)
                                } else {
                                    stringResource(R.string.apps_select_all)
                                }
                            )
                        }
                    }
                    Button(
                        onClick = { showBatchConfirm = true },
                        enabled = state.selectedComponents.isNotEmpty()
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.apps_batch_ai))
                    }
                }
            }
        }
    }

    // Batch AI Confirmation Dialog
    if (showBatchConfirm) {
        val profile = viewModel.activeAiProfile()
        val selected = state.selectedComponents
        val cachedCount = viewModel.getCachedAiCount(selected)
        val toGenerate = (selected.size - cachedCount).coerceAtLeast(0)

        AlertDialog(
            onDismissRequest = { showBatchConfirm = false },
            title = { Text(stringResource(R.string.apps_batch_confirm_title)) },
            text = {
                if (profile == null) {
                    Text(stringResource(R.string.apps_batch_no_profile))
                } else {
                    Text(
                        stringResource(
                            R.string.apps_batch_confirm_body,
                            profile.name,
                            profile.modelName,
                            selected.size,
                            cachedCount,
                            toGenerate
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBatchConfirm = false
                        multiSelectMode = false
                        viewModel.startBatchAiGeneration(selected.toList())
                    },
                    enabled = profile != null
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    // Batch Progress Dialog
    val progress = state.batchAiProgress
    if (progress.running || (progress.total > 0 && (progress.completed > 0 || progress.failed > 0))) {
        AlertDialog(
            onDismissRequest = { if (!progress.running) viewModel.dismissBatchProgress() },
            title = { Text(stringResource(R.string.apps_batch_progress_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val ratio = if (progress.total > 0) (progress.completed + progress.failed).toFloat() / progress.total else 0f
                    LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth())
                    Text("${progress.completed + progress.failed} / ${progress.total}  (Cached: ${progress.skippedCached}, Failed: ${progress.failed})")
                    if (progress.currentAppLabel.isNotBlank()) {
                        Text(
                            text = progress.currentAppLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    progress.lastError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                if (progress.running) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { viewModel.togglePauseBatchAi() }) {
                            Text(if (progress.paused) stringResource(R.string.resume) else stringResource(R.string.pause))
                        }
                        TextButton(onClick = { viewModel.cancelBatchAi() }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (progress.failedComponents.isNotEmpty()) {
                            TextButton(onClick = { viewModel.startBatchAiGeneration(progress.failedComponents, ignoreCache = true) }) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                        Button(onClick = { viewModel.dismissBatchProgress() }) {
                            Text(stringResource(R.string.done))
                        }
                    }
                }
            }
        )
    }

    // Single App Editor Sheet
    val targetApp = editingApp
    if (targetApp != null) {
        val existing = state.activeProject.overrides[targetApp.componentName]
        var selectedEngine by remember(targetApp.componentName, existing, editingInitialEngine) {
            mutableStateOf(editingInitialEngine ?: existing?.engineType ?: state.activeProject.defaultEngine)
        }
        var customText by remember(targetApp.componentName, existing) {
            mutableStateOf(existing?.customLabelText ?: "")
        }
        var customPrompt by remember(targetApp.componentName, existing) {
            mutableStateOf(existing?.aiCustomPrompt ?: "")
        }
        var procConfig by remember(targetApp.componentName, existing, state.activeProject.proceduralConfig) {
            mutableStateOf(existing?.proceduralConfig ?: state.activeProject.proceduralConfig)
        }
        val busyAi = state.singleAiBusyComponent == targetApp.componentName

        ModalBottomSheet(onDismissRequest = { editingApp = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    RenderedAppIcon(
                        viewModel = viewModel,
                        app = targetApp,
                        renderVersion = state.renderVersion,
                        size = 56.dp
                    )
                    Column {
                        Text(targetApp.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            targetApp.packageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val engines = listOf(
                        IconEngineType.PROCEDURAL to stringResource(R.string.engine_procedural),
                        IconEngineType.TEXT_SYMBOL to stringResource(R.string.engine_text_symbol),
                        IconEngineType.AI_REDRAW to stringResource(R.string.engine_ai_redraw)
                    )
                    engines.forEachIndexed { idx, (type, label) ->
                        SegmentedButton(
                            selected = selectedEngine == type,
                            onClick = { selectedEngine = type },
                            shape = SegmentedButtonDefaults.itemShape(idx, engines.size)
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }

                when (selectedEngine) {
                    IconEngineType.TEXT_SYMBOL -> {
                        OutlinedTextField(
                            value = customText,
                            onValueChange = { customText = it },
                            label = { Text(stringResource(R.string.apps_custom_text_hint)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    IconEngineType.AI_REDRAW -> {
                        OutlinedTextField(
                            value = customPrompt,
                            onValueChange = { customPrompt = it },
                            label = { Text(stringResource(R.string.apps_ai_prompt_hint)) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { viewModel.generateSingleAiIcon(targetApp, customPrompt, ignoreCache = false) },
                                enabled = !busyAi,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (busyAi) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.apps_ai_generate))
                            }
                            OutlinedButton(
                                onClick = { viewModel.generateSingleAiIcon(targetApp, customPrompt, ignoreCache = true) },
                                enabled = !busyAi
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                    IconEngineType.PROCEDURAL -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.studio_remove_background), style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = procConfig.removeBackground,
                                    onCheckedChange = { procConfig = procConfig.copy(removeBackground = it) }
                                )
                            }
                            if (procConfig.removeBackground) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(stringResource(R.string.studio_removal_tolerance), style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        String.format("%.2f", procConfig.backgroundRemovalTolerance),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Slider(
                                    value = procConfig.backgroundRemovalTolerance,
                                    onValueChange = { procConfig = procConfig.copy(backgroundRemovalTolerance = it) },
                                    valueRange = 0.05f..0.85f
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.studio_tint_foreground), style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = procConfig.tintForeground,
                                    onCheckedChange = { procConfig = procConfig.copy(tintForeground = it) }
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(stringResource(R.string.apps_invert_glyph), style = MaterialTheme.typography.bodyMedium)
                                Switch(
                                    checked = procConfig.invertGlyphMask,
                                    onCheckedChange = { procConfig = procConfig.copy(invertGlyphMask = it) }
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { viewModel.exportSingleIconPng(targetApp) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.apps_export_png))
                    }
                    Button(
                        onClick = {
                            viewModel.saveAppOverride(
                                AppIconOverride(
                                    componentName = targetApp.componentName,
                                    packageName = targetApp.packageName,
                                    engineType = selectedEngine,
                                    proceduralConfig = if (selectedEngine == IconEngineType.PROCEDURAL) procConfig else existing?.proceduralConfig,
                                    textSymbolConfig = existing?.textSymbolConfig,
                                    aiCustomPrompt = customPrompt.takeIf { it.isNotBlank() },
                                    cachedAiImagePath = existing?.cachedAiImagePath,
                                    customLabelText = customText.takeIf { it.isNotBlank() }
                                )
                            )
                            editingApp = null
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.save))
                    }
                }

                if (existing != null) {
                    TextButton(
                        onClick = {
                            viewModel.resetAppOverride(targetApp.componentName)
                            editingApp = null
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(stringResource(R.string.apps_reset_override))
                    }
                }
            }
        }
    }
}
