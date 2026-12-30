package com.iconcraft.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.iconcraft.studio.R
import com.iconcraft.studio.engine.PresetCatalog
import com.iconcraft.studio.model.ColorMode
import com.iconcraft.studio.model.FontStyleChoice
import com.iconcraft.studio.model.FontWeightChoice
import com.iconcraft.studio.model.IconEngineType
import com.iconcraft.studio.model.IconShape
import com.iconcraft.studio.model.MaterialStyle
import com.iconcraft.studio.model.TextDecoration
import com.iconcraft.studio.ui.MainUiState
import com.iconcraft.studio.ui.MainViewModel
import com.iconcraft.studio.ui.components.PresetPreviewIcon
import com.iconcraft.studio.ui.components.RenderedAppIcon

private val ColorSwatches = listOf(
    0xFF202530L,
    0xFF3762C4L,
    0xFF5B5F97L,
    0xFF2A9D8FL,
    0xFFE76F51L,
    0xFF6D597AL,
    0xFF3A506BL,
    0xFFF0F2F7L
)

private val ForegroundTintSwatches = listOf(
    0xFFFFFFFFL, // Pure White
    0xFFF2EFE9L, // Warm White
    0xFFCFD6E6L, // Silver
    0xFF1B1F29L, // Ink
    0xFF8CC0FFL, // Sky
    0xFF7FE3C3L  // Mint
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onOpenExportSheet: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenBatchAiApps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isZh = LocalConfiguration.current.locales[0]?.language == "zh"
    val project = state.activeProject
    val previewApps = state.installedApps.take(5)
    val sampleComponent = state.installedApps.firstOrNull()?.componentName
    var showPreviewBatchConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Niagara-style Live Preview Card
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            )
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.studio_preview_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (previewApps.isEmpty()) {
                        Text(
                            text = "Loading installed apps…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            previewApps.forEach { app ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    RenderedAppIcon(
                                        viewModel = viewModel,
                                        app = app,
                                        renderVersion = state.renderVersion,
                                        size = 44.dp
                                    )
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Primary Export CTA
        Button(
            onClick = onOpenExportSheet,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.studio_export_cta))
        }

        // Preset Carousel
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.studio_presets),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(PresetCatalog.all, key = { it.id }) { preset ->
                    val selected = project.presetId == preset.id
                    Card(
                        onClick = { viewModel.applyPreset(preset) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            }
                        ),
                        modifier = Modifier
                            .width(98.dp)
                            .border(
                                width = if (selected) 1.5.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(18.dp)
                            )
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                                .fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PresetPreviewIcon(
                                viewModel = viewModel,
                                preset = preset,
                                sampleComponent = sampleComponent,
                                size = 46.dp
                            )
                            Text(
                                text = if (isZh) preset.nameZh else preset.nameEn,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Default Engine Toggle
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.studio_default_engine),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    IconEngineType.PROCEDURAL to stringResource(R.string.engine_procedural),
                    IconEngineType.TEXT_SYMBOL to stringResource(R.string.engine_text_symbol),
                    IconEngineType.AI_REDRAW to stringResource(R.string.engine_ai_redraw)
                )
                options.forEachIndexed { index, (engineType, label) ->
                    SegmentedButton(
                        selected = project.defaultEngine == engineType,
                        onClick = { viewModel.updateDefaultEngine(engineType) },
                        shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        icon = {
                            if (engineType == IconEngineType.AI_REDRAW) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                        }
                    ) {
                        Text(label, maxLines = 1)
                    }
                }
            }
        }

        // Fine-tuning Controls Card
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val isAiMode = project.defaultEngine == IconEngineType.AI_REDRAW
                val isTextMode = project.defaultEngine == IconEngineType.TEXT_SYMBOL
                if (isAiMode) {
                    val activeProfile = viewModel.activeAiProfile()
                    SectionLabel(stringResource(R.string.studio_ai_workspace_title))

                    if (state.settings.aiProfiles.isEmpty()) {
                        OutlinedButton(
                            onClick = onOpenAiSettings,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.studio_ai_configure_cta))
                        }
                    } else {
                        SectionLabel(stringResource(R.string.studio_ai_active_profile))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.settings.aiProfiles.forEach { profile ->
                                FilterChip(
                                    selected = activeProfile?.id == profile.id,
                                    onClick = { viewModel.selectAiProfile(profile.id) },
                                    label = { Text("${profile.name} (${profile.modelName})") }
                                )
                            }
                        }

                        var aiPromptDraft by remember(project.id, project.aiDefaultPrompt) {
                            mutableStateOf(project.aiDefaultPrompt)
                        }
                        OutlinedTextField(
                            value = aiPromptDraft,
                            onValueChange = {
                                aiPromptDraft = it
                                viewModel.updateAiThemeConfig(defaultPrompt = it)
                            },
                            label = { Text(stringResource(R.string.studio_ai_prompt_label)) },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val promptPresets = listOf(
                                stringResource(R.string.studio_ai_preset_white) to "Pure white minimalist flat glyph icon for {appName}, remove background completely, transparent background, crisp uniform strokes, Niagara Launcher style",
                                stringResource(R.string.studio_ai_preset_glass) to "Sleek translucent frosted glass 3D app icon for {appName}, centered minimal symbol, subtle lighting, no words",
                                stringResource(R.string.studio_ai_preset_line) to "Ultra minimal white monoline outline icon for {appName}, transparent background, uniform stroke width, no text"
                            )
                            promptPresets.forEach { (label, promptText) ->
                                FilterChip(
                                    selected = aiPromptDraft == promptText,
                                    onClick = {
                                        aiPromptDraft = promptText
                                        viewModel.updateAiThemeConfig(defaultPrompt = promptText)
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Button(
                            onClick = { showPreviewBatchConfirm = true },
                            enabled = previewApps.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.studio_ai_preview_5))
                        }

                        OutlinedButton(
                            onClick = onOpenBatchAiApps,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.studio_ai_open_batch_apps))
                        }
                    }
                } else {
                val currentShape = if (isTextMode) project.textSymbolConfig.shape else project.proceduralConfig.shape
                val currentColorMode = if (isTextMode) project.textSymbolConfig.colorMode else project.proceduralConfig.colorMode
                val currentMaterial = if (isTextMode) project.textSymbolConfig.materialStyle else project.proceduralConfig.materialStyle
                val currentPrimary = if (isTextMode) project.textSymbolConfig.primaryColorArgb else project.proceduralConfig.primaryColorArgb
                val currentStroke = if (isTextMode) project.textSymbolConfig.strokeWidth else project.proceduralConfig.strokeWidth
                val currentShadow = if (isTextMode) project.textSymbolConfig.shadowStrength else project.proceduralConfig.shadowStrength

                // Shape
                SectionLabel(stringResource(R.string.studio_shape))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconShape.entries.forEach { shape ->
                        FilterChip(
                            selected = currentShape == shape,
                            onClick = {
                                if (isTextMode) viewModel.updateTextSymbolConfig { it.copy(shape = shape) }
                                else viewModel.updateProceduralConfig { it.copy(shape = shape) }
                            },
                            label = { Text(shapeLabel(shape)) }
                        )
                    }
                }

                // Material
                SectionLabel(stringResource(R.string.studio_material))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MaterialStyle.entries.forEach { style ->
                        FilterChip(
                            selected = currentMaterial == style,
                            onClick = {
                                if (isTextMode) viewModel.updateTextSymbolConfig { it.copy(materialStyle = style) }
                                else viewModel.updateProceduralConfig { it.copy(materialStyle = style) }
                            },
                            label = { Text(materialLabel(style)) }
                        )
                    }
                }

                // Color Mode
                SectionLabel(stringResource(R.string.studio_color_mode))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ColorMode.entries.forEach { mode ->
                        FilterChip(
                            selected = currentColorMode == mode,
                            onClick = {
                                if (isTextMode) viewModel.updateTextSymbolConfig { it.copy(colorMode = mode) }
                                else viewModel.updateProceduralConfig { it.copy(colorMode = mode) }
                            },
                            label = { Text(colorModeLabel(mode)) }
                        )
                    }
                }

                if (currentColorMode == ColorMode.CUSTOM_SOLID || currentColorMode == ColorMode.CUSTOM_GRADIENT) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ColorSwatches.forEach { argb ->
                            val selected = currentPrimary == argb
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        if (isTextMode) viewModel.updateTextSymbolConfig { it.copy(primaryColorArgb = argb) }
                                        else viewModel.updateProceduralConfig { it.copy(primaryColorArgb = argb) }
                                    }
                            )
                        }
                    }
                }

                // Scale Slider
                if (isTextMode) {
                    SliderRow(
                        label = stringResource(R.string.studio_scale),
                        value = project.textSymbolConfig.textScale,
                        range = 0.28f..0.68f,
                        onValueChange = { v -> viewModel.updateTextSymbolConfig { it.copy(textScale = v) } }
                    )

                    SectionLabel(stringResource(R.string.studio_text_decoration))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextDecoration.entries.forEach { deco ->
                            FilterChip(
                                selected = project.textSymbolConfig.decoration == deco,
                                onClick = { viewModel.updateTextSymbolConfig { it.copy(decoration = deco) } },
                                label = { Text(decoLabel(deco)) }
                            )
                        }
                    }

                    SectionLabel(stringResource(R.string.studio_font_style))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FontStyleChoice.entries.forEach { fs ->
                            FilterChip(
                                selected = project.textSymbolConfig.fontStyle == fs,
                                onClick = { viewModel.updateTextSymbolConfig { it.copy(fontStyle = fs) } },
                                label = { Text(fs.name) }
                            )
                        }
                    }

                    SectionLabel(stringResource(R.string.studio_font_weight))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FontWeightChoice.entries.forEach { fw ->
                            FilterChip(
                                selected = project.textSymbolConfig.fontWeight == fw,
                                onClick = { viewModel.updateTextSymbolConfig { it.copy(fontWeight = fw) } },
                                label = { Text(fw.name) }
                            )
                        }
                    }
                } else {
                    SliderRow(
                        label = stringResource(R.string.studio_scale),
                        value = project.proceduralConfig.foregroundScale,
                        range = 0.40f..0.92f,
                        onValueChange = { v -> viewModel.updateProceduralConfig { it.copy(foregroundScale = v) } }
                    )
                    SwitchRow(
                        label = stringResource(R.string.studio_extract_adaptive),
                        checked = project.proceduralConfig.extractAdaptiveForeground,
                        onCheckedChange = { c -> viewModel.updateProceduralConfig { it.copy(extractAdaptiveForeground = c) } }
                    )
                    SwitchRow(
                        label = stringResource(R.string.studio_remove_background),
                        checked = project.proceduralConfig.removeBackground,
                        onCheckedChange = { c -> viewModel.updateProceduralConfig { it.copy(removeBackground = c) } }
                    )
                    if (project.proceduralConfig.removeBackground) {
                        SliderRow(
                            label = stringResource(R.string.studio_removal_tolerance),
                            value = project.proceduralConfig.backgroundRemovalTolerance,
                            range = 0.05f..0.85f,
                            onValueChange = { v -> viewModel.updateProceduralConfig { it.copy(backgroundRemovalTolerance = v) } }
                        )
                    }
                    SwitchRow(
                        label = stringResource(R.string.studio_tint_foreground),
                        checked = project.proceduralConfig.tintForeground,
                        onCheckedChange = { c -> viewModel.updateProceduralConfig { it.copy(tintForeground = c) } }
                    )
                    if (project.proceduralConfig.tintForeground) {
                        SectionLabel(stringResource(R.string.studio_foreground_tint_color))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ForegroundTintSwatches.forEach { argb ->
                                val selected = project.proceduralConfig.foregroundTintArgb == argb
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(
                                            width = if (selected) 2.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            shape = CircleShape
                                        )
                                        .clickable {
                                            viewModel.updateProceduralConfig { it.copy(foregroundTintArgb = argb) }
                                        }
                                )
                            }
                        }
                    }
                }

                SliderRow(
                    label = stringResource(R.string.studio_stroke),
                    value = currentStroke,
                    range = 0f..6f,
                    onValueChange = { v ->
                        if (isTextMode) viewModel.updateTextSymbolConfig { it.copy(strokeWidth = v) }
                        else viewModel.updateProceduralConfig { it.copy(strokeWidth = v) }
                    }
                )
                SliderRow(
                    label = stringResource(R.string.studio_shadow),
                    value = currentShadow,
                    range = 0f..0.6f,
                    onValueChange = { v ->
                        if (isTextMode) viewModel.updateTextSymbolConfig { it.copy(shadowStrength = v) }
                        else viewModel.updateProceduralConfig { it.copy(shadowStrength = v) }
                    }
                )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showPreviewBatchConfirm) {
        val profile = viewModel.activeAiProfile()
        val components = previewApps.map { it.componentName }.toSet()
        val cachedCount = viewModel.getCachedAiCount(components)
        val toGenerate = (components.size - cachedCount).coerceAtLeast(0)
        AlertDialog(
            onDismissRequest = { showPreviewBatchConfirm = false },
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
                            components.size,
                            cachedCount,
                            toGenerate
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPreviewBatchConfirm = false
                        viewModel.startBatchAiGeneration(components.toList())
                    },
                    enabled = profile != null
                ) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPreviewBatchConfirm = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = String.format("%.2f", value),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = range)
    }
}

@Composable
private fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun shapeLabel(shape: IconShape): String = when (shape) {
    IconShape.SQUIRCLE -> stringResource(R.string.shape_squircle)
    IconShape.CIRCLE -> stringResource(R.string.shape_circle)
    IconShape.ROUNDED_SQUARE -> stringResource(R.string.shape_rounded_square)
    IconShape.TEARDROP -> stringResource(R.string.shape_teardrop)
    IconShape.HEXAGON -> stringResource(R.string.shape_hexagon)
    IconShape.FRAMELESS -> stringResource(R.string.shape_frameless)
}

@Composable
private fun colorModeLabel(mode: ColorMode): String = when (mode) {
    ColorMode.ORIGINAL_PALETTE -> stringResource(R.string.color_original_palette)
    ColorMode.MATERIAL_YOU -> stringResource(R.string.color_material_you)
    ColorMode.MONOCHROME_LIGHT -> stringResource(R.string.color_mono_light)
    ColorMode.MONOCHROME_DARK -> stringResource(R.string.color_mono_dark)
    ColorMode.CUSTOM_SOLID -> stringResource(R.string.color_custom_solid)
    ColorMode.CUSTOM_GRADIENT -> stringResource(R.string.color_custom_gradient)
}

@Composable
private fun materialLabel(style: MaterialStyle): String = when (style) {
    MaterialStyle.FLAT -> stringResource(R.string.material_flat)
    MaterialStyle.FROSTED_GLASS -> stringResource(R.string.material_frosted_glass)
    MaterialStyle.NEUMORPHIC -> stringResource(R.string.material_neumorphic)
    MaterialStyle.LINE_OUTLINE -> stringResource(R.string.material_line_outline)
    MaterialStyle.MINIMAL_GLYPH -> stringResource(R.string.material_minimal_glyph)
}

@Composable
private fun decoLabel(deco: TextDecoration): String = when (deco) {
    TextDecoration.NONE -> stringResource(R.string.deco_none)
    TextDecoration.RING -> stringResource(R.string.deco_ring)
    TextDecoration.DOT_ACCENT -> stringResource(R.string.deco_dot_accent)
    TextDecoration.CORNER_BADGE -> stringResource(R.string.deco_corner_badge)
    TextDecoration.GEOMETRIC_GRID -> stringResource(R.string.deco_geometric_grid)
    TextDecoration.DIAGONAL_SPLIT -> stringResource(R.string.deco_diagonal_split)
}
