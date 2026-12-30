package com.iconcraft.studio.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.iconcraft.studio.BuildConfig
import com.iconcraft.studio.R
import com.iconcraft.studio.model.AiProviderProfile
import com.iconcraft.studio.model.AiProviderType
import com.iconcraft.studio.model.AppLanguage
import com.iconcraft.studio.ui.MainUiState
import com.iconcraft.studio.ui.MainViewModel
import java.util.UUID

@Composable
fun SettingsScreen(
    state: MainUiState,
    viewModel: MainViewModel,
    onGoToAiStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingProfile by remember { mutableStateOf<AiProviderProfile?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // AI Provider Profiles
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.settings_ai_profiles),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Button(
                onClick = {
                    editingProfile = AiProviderProfile(
                        id = UUID.randomUUID().toString(),
                        name = "Custom OpenAI",
                        providerType = AiProviderType.OPENAI_IMAGES,
                        baseUrl = "https://api.openai.com/v1",
                        modelName = "gpt-image-1"
                    )
                }
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.settings_add_profile))
            }
        }

        if (state.settings.aiProfiles.isEmpty()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            ) {
                Text(
                    text = "Add any OpenAI-compatible or Gemini API endpoint with your own Base URL, API Key, and custom model name.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        } else {
            val activeProfileId = viewModel.activeAiProfile()?.id
            state.settings.aiProfiles.forEach { profile ->
                val isActive = profile.id == activeProfileId
                Card(
                    onClick = { viewModel.selectAiProfile(profile.id) },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(profile.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                if (isActive) {
                                    AssistChip(
                                        onClick = {},
                                        label = { Text(stringResource(R.string.settings_ai_active_badge)) }
                                    )
                                }
                            }
                            Text(
                                "${profile.providerType.name}  ·  ${profile.modelName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                profile.baseUrl,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        Row {
                            IconButton(onClick = { editingProfile = profile }) {
                                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.edit))
                            }
                            IconButton(onClick = { viewModel.deleteAiProfile(profile.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.delete))
                            }
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = onGoToAiStudio,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.settings_go_ai_studio))
            }
        }

        // Language
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.settings.language == AppLanguage.SYSTEM,
                        onClick = { viewModel.setLanguage(AppLanguage.SYSTEM) },
                        label = { Text(stringResource(R.string.lang_system)) }
                    )
                    FilterChip(
                        selected = state.settings.language == AppLanguage.EN,
                        onClick = { viewModel.setLanguage(AppLanguage.EN) },
                        label = { Text(stringResource(R.string.lang_en)) }
                    )
                    FilterChip(
                        selected = state.settings.language == AppLanguage.ZH_CN,
                        onClick = { viewModel.setLanguage(AppLanguage.ZH_CN) },
                        label = { Text(stringResource(R.string.lang_zh_cn)) }
                    )
                }
            }
        }

        // Cache
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(stringResource(R.string.settings_cache_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    val mb = state.cacheStats.totalBytes / (1024f * 1024f)
                    Text(
                        "${state.cacheStats.fileCount} icons  ·  ${String.format("%.2f MB", mb)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = { viewModel.clearAiCache() },
                    enabled = state.cacheStats.fileCount > 0
                ) {
                    Text(stringResource(R.string.settings_cache_clear))
                }
            }
        }

        // About
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.settings_about), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "IconCraft v${BuildConfig.VERSION_NAME}  ·  ${BuildConfig.FLAVOR_LABEL}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    val draft = editingProfile
    if (draft != null) {
        var name by remember(draft.id) { mutableStateOf(draft.name) }
        var providerType by remember(draft.id) { mutableStateOf(draft.providerType) }
        var baseUrl by remember(draft.id) { mutableStateOf(draft.baseUrl) }
        var apiKey by remember(draft.id) { mutableStateOf(draft.apiKey) }
        var modelName by remember(draft.id) { mutableStateOf(draft.modelName) }
        var prompt by remember(draft.id) { mutableStateOf(draft.defaultPromptTemplate) }
        var useRef by remember(draft.id) { mutableStateOf(draft.useOriginalIconAsReference) }

        AlertDialog(
            onDismissRequest = { editingProfile = null },
            title = { Text(stringResource(R.string.settings_ai_profiles)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.settings_profile_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(stringResource(R.string.settings_provider_type), style = MaterialTheme.typography.labelMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AiProviderType.entries.forEach { type ->
                            FilterChip(
                                selected = providerType == type,
                                onClick = {
                                    providerType = type
                                    if (type == AiProviderType.GEMINI_IMAGE && baseUrl.contains("openai.com")) {
                                        baseUrl = "https://generativelanguage.googleapis.com"
                                        modelName = "gemini-2.0-flash-exp-image-generation"
                                    }
                                },
                                label = { Text(type.name) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text(stringResource(R.string.settings_base_url)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text(stringResource(R.string.settings_api_key)) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text(stringResource(R.string.settings_model_name)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        label = { Text(stringResource(R.string.settings_prompt_template)) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            stringResource(R.string.settings_use_reference),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = useRef, onCheckedChange = { useRef = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveAiProfile(
                            draft.copy(
                                name = name.trim().ifBlank { "AI Profile" },
                                providerType = providerType,
                                baseUrl = baseUrl.trim(),
                                apiKey = apiKey.trim(),
                                modelName = modelName.trim().ifBlank { "gpt-image-1" },
                                defaultPromptTemplate = prompt.trim(),
                                useOriginalIconAsReference = useRef
                            )
                        )
                        editingProfile = null
                    }
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingProfile = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
