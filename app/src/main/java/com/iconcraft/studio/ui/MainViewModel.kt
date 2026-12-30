package com.iconcraft.studio.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.iconcraft.studio.apkbuilder.IconPackApkBuilder
import com.iconcraft.studio.apkbuilder.IconPackEntry
import com.iconcraft.studio.apkbuilder.IconPackSpec
import com.iconcraft.studio.data.AiCacheStats
import com.iconcraft.studio.data.AiIconCache
import com.iconcraft.studio.data.InstalledAppsScanner
import com.iconcraft.studio.data.ThemeRepository
import com.iconcraft.studio.engine.AiIconClient
import com.iconcraft.studio.engine.IconCompositionEngine
import com.iconcraft.studio.engine.PresetCatalog
import com.iconcraft.studio.engine.StylePreset
import com.iconcraft.studio.export.ExportActionResult
import com.iconcraft.studio.export.FlavorPackExporter
import com.iconcraft.studio.export.PackExporter
import com.iconcraft.studio.model.AiProviderProfile
import com.iconcraft.studio.model.AppDiffUtils
import com.iconcraft.studio.model.AppIconOverride
import com.iconcraft.studio.model.AppLanguage
import com.iconcraft.studio.model.AppSettings
import com.iconcraft.studio.model.IconEngineType
import com.iconcraft.studio.model.IconThemeProject
import com.iconcraft.studio.model.InstalledAppInfo
import com.iconcraft.studio.model.ProceduralConfig
import com.iconcraft.studio.model.TextSymbolConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class BatchAiProgress(
    val running: Boolean = false,
    val paused: Boolean = false,
    val total: Int = 0,
    val completed: Int = 0,
    val skippedCached: Int = 0,
    val failed: Int = 0,
    val currentAppLabel: String = "",
    val lastError: String? = null,
    val failedComponents: List<String> = emptyList()
)

data class ExportState(
    val isBuilding: Boolean = false,
    val progressText: String = "",
    val apkFile: File? = null,
    val error: String? = null
)

data class MainUiState(
    val projects: List<IconThemeProject> = emptyList(),
    val activeProject: IconThemeProject = IconThemeProject(
        id = "bootstrap",
        name = "Niagara Minimal"
    ),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val cacheStats: AiCacheStats = AiCacheStats(0, 0L),
    val selectedComponents: Set<String> = emptySet(),
    val batchAiProgress: BatchAiProgress = BatchAiProgress(),
    val singleAiBusyComponent: String? = null,
    val exportState: ExportState = ExportState(),
    val isScanningApps: Boolean = false,
    val snackbarMessage: String? = null,
    val renderVersion: Int = 0
) {
    val newlyInstalledCount: Int
        get() = installedApps.count { it.isNewlyInstalled }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val repository = ThemeRepository(context)
    private val appsScanner = InstalledAppsScanner(context)
    private val aiCache = AiIconCache(context)
    private val aiClient = AiIconClient()
    private val apkBuilder = IconPackApkBuilder()
    val exporter: PackExporter = FlavorPackExporter()
    val engine = IconCompositionEngine(context, appsScanner)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var batchJob: Job? = null
    @Volatile
    private var batchPaused: Boolean = false

    init {
        loadInitialData()
    }

    private fun loadInitialData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanningApps = true) }
            val settings = withContext(Dispatchers.IO) { repository.loadSettings() }
            val projects = withContext(Dispatchers.IO) { repository.loadProjects() }
            val active = projects.firstOrNull { it.id == settings.activeThemeId } ?: projects.first()
            val apps = withContext(Dispatchers.IO) {
                appsScanner.scanLauncherApps(
                    adaptedComponents = active.adaptedComponents,
                    excludePackages = setOf(active.exportPackageName)
                )
            }
            val cacheStats = withContext(Dispatchers.IO) { aiCache.stats() }
            applyLanguageInternal(settings.language)
            _uiState.update {
                it.copy(
                    projects = projects,
                    activeProject = active,
                    settings = settings.copy(activeThemeId = active.id),
                    installedApps = apps,
                    cacheStats = cacheStats,
                    isScanningApps = false
                )
            }
        }
    }

    fun refreshApps() {
        viewModelScope.launch {
            val active = _uiState.value.activeProject
            _uiState.update { it.copy(isScanningApps = true) }
            val apps = withContext(Dispatchers.IO) {
                appsScanner.scanLauncherApps(
                    adaptedComponents = active.adaptedComponents,
                    excludePackages = setOf(active.exportPackageName)
                )
            }
            _uiState.update { it.copy(installedApps = apps, isScanningApps = false) }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun showSnackbar(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    private fun commitProject(updated: IconThemeProject, refreshAppFlags: Boolean = false) {
        val stamped = updated.copy(updatedAt = System.currentTimeMillis())
        engine.clearCache()
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveProject(stamped)
        }
        _uiState.update { state ->
            val newList = state.projects.map { if (it.id == stamped.id) stamped else it }
                .ifEmpty { listOf(stamped) }
            val newApps = if (refreshAppFlags) {
                AppDiffUtils.markNewlyInstalled(state.installedApps, stamped.adaptedComponents)
            } else {
                state.installedApps
            }
            state.copy(
                projects = newList,
                activeProject = stamped,
                installedApps = newApps,
                renderVersion = state.renderVersion + 1
            )
        }
    }

    // region Studio & Theme Editing
    fun applyPreset(preset: StylePreset) {
        commitProject(PresetCatalog.applyToProject(_uiState.value.activeProject, preset))
    }

    fun updateDefaultEngine(engineType: IconEngineType) {
        commitProject(_uiState.value.activeProject.copy(defaultEngine = engineType))
    }

    fun updateAiThemeConfig(
        profileId: String? = _uiState.value.activeProject.aiDefaultProfileId,
        defaultPrompt: String = _uiState.value.activeProject.aiDefaultPrompt
    ) {
        val active = _uiState.value.activeProject
        commitProject(
            active.copy(
                aiDefaultProfileId = profileId,
                aiDefaultPrompt = defaultPrompt
            )
        )
    }

    fun selectAiProfile(profileId: String) {
        val active = _uiState.value.activeProject
        commitProject(active.copy(aiDefaultProfileId = profileId))
    }

    fun updateProceduralConfig(transform: (ProceduralConfig) -> ProceduralConfig) {
        val active = _uiState.value.activeProject
        commitProject(active.copy(proceduralConfig = transform(active.proceduralConfig)))
    }

    fun updateTextSymbolConfig(transform: (TextSymbolConfig) -> TextSymbolConfig) {
        val active = _uiState.value.activeProject
        commitProject(active.copy(textSymbolConfig = transform(active.textSymbolConfig)))
    }

    fun updateExportMeta(exportAppName: String, exportPackageName: String) {
        val sanitizedPkg = exportPackageName.trim().lowercase()
            .replace(Regex("[^a-z0-9._]"), "")
            .ifBlank { IconThemeProject.DEFAULT_EXPORT_PACKAGE_NAME }
        commitProject(
            _uiState.value.activeProject.copy(
                exportAppName = exportAppName.trim().ifBlank { "IconCraft Pack" },
                exportPackageName = sanitizedPkg
            )
        )
    }

    fun markAllAppsAdapted() {
        val active = _uiState.value.activeProject
        val allComponents = _uiState.value.installedApps.map { it.componentName }.toSet()
        commitProject(active.copy(adaptedComponents = active.adaptedComponents + allComponents), refreshAppFlags = true)
        showSnackbar("All apps adapted to current theme")
    }
    // endregion

    // region Theme Projects CRUD
    fun switchProject(projectId: String) {
        val target = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        val newSettings = _uiState.value.settings.copy(activeThemeId = target.id)
        viewModelScope.launch(Dispatchers.IO) { repository.saveSettings(newSettings) }
        engine.clearCache()
        val apps = AppDiffUtils.markNewlyInstalled(_uiState.value.installedApps, target.adaptedComponents)
        _uiState.update {
            it.copy(
                activeProject = target,
                settings = newSettings,
                installedApps = apps,
                selectedComponents = emptySet(),
                renderVersion = it.renderVersion + 1
            )
        }
    }

    fun createProject(name: String) {
        val created = repository.createDefaultProject(name.trim().ifBlank { "New Theme" })
        viewModelScope.launch(Dispatchers.IO) { repository.saveProject(created) }
        val newSettings = _uiState.value.settings.copy(activeThemeId = created.id)
        viewModelScope.launch(Dispatchers.IO) { repository.saveSettings(newSettings) }
        engine.clearCache()
        _uiState.update {
            it.copy(
                projects = listOf(created) + it.projects,
                activeProject = created,
                settings = newSettings,
                installedApps = AppDiffUtils.markNewlyInstalled(it.installedApps, created.adaptedComponents),
                renderVersion = it.renderVersion + 1
            )
        }
    }

    fun duplicateProject(project: IconThemeProject) {
        val copy = project.copy(
            id = UUID.randomUUID().toString(),
            name = "${project.name} Copy",
            exportBuildNumber = 1,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) { repository.saveProject(copy) }
        _uiState.update { it.copy(projects = listOf(copy) + it.projects) }
    }

    fun renameProject(projectId: String, newName: String) {
        val target = _uiState.value.projects.firstOrNull { it.id == projectId } ?: return
        val renamed = target.copy(name = newName.trim().ifBlank { target.name }, updatedAt = System.currentTimeMillis())
        viewModelScope.launch(Dispatchers.IO) { repository.saveProject(renamed) }
        _uiState.update { state ->
            state.copy(
                projects = state.projects.map { if (it.id == renamed.id) renamed else it },
                activeProject = if (state.activeProject.id == renamed.id) renamed else state.activeProject
            )
        }
    }

    fun deleteProject(projectId: String) {
        if (_uiState.value.projects.size <= 1) {
            showSnackbar("Keep at least one theme project")
            return
        }
        viewModelScope.launch(Dispatchers.IO) { repository.deleteProject(projectId) }
        val remaining = _uiState.value.projects.filterNot { it.id == projectId }
        val nextActive = if (_uiState.value.activeProject.id == projectId) remaining.first() else _uiState.value.activeProject
        _uiState.update {
            it.copy(
                projects = remaining,
                activeProject = nextActive,
                installedApps = AppDiffUtils.markNewlyInstalled(it.installedApps, nextActive.adaptedComponents),
                renderVersion = it.renderVersion + 1
            )
        }
    }
    // endregion

    // region Single-App Override & PNG Export
    fun saveAppOverride(override: AppIconOverride) {
        val active = _uiState.value.activeProject
        val updatedOverrides = active.overrides.toMutableMap().apply {
            put(override.componentName, override.copy(updatedAt = System.currentTimeMillis()))
        }
        commitProject(
            active.copy(
                overrides = updatedOverrides,
                adaptedComponents = active.adaptedComponents + override.componentName
            ),
            refreshAppFlags = true
        )
    }

    fun resetAppOverride(componentName: String) {
        val active = _uiState.value.activeProject
        if (componentName !in active.overrides) return
        val updatedOverrides = active.overrides.toMutableMap().apply { remove(componentName) }
        commitProject(active.copy(overrides = updatedOverrides))
    }

    fun exportSingleIconPng(app: InstalledAppInfo) {
        viewModelScope.launch {
            val active = _uiState.value.activeProject
            val bytes = withContext(Dispatchers.IO) {
                engine.renderToPngBytes(app, active, size = 512)
            }
            when (val res = exporter.saveSingleIconPng(context, "${app.label}_${active.presetId}", bytes)) {
                is ExportActionResult.Success -> showSnackbar("Saved PNG to Pictures/IconCraft")
                is ExportActionResult.Error -> showSnackbar(res.message)
                ExportActionResult.NeedsInstallPermission -> Unit
            }
        }
    }
    // endregion

    // region AI Selection, Single & Batch Generation
    fun toggleAppSelection(componentName: String) {
        _uiState.update { state ->
            val set = state.selectedComponents.toMutableSet()
            if (!set.add(componentName)) set.remove(componentName)
            state.copy(selectedComponents = set)
        }
    }

    fun selectAllVisible(components: Collection<String>) {
        _uiState.update { it.copy(selectedComponents = components.toSet()) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedComponents = emptySet()) }
    }

    fun getCachedAiCount(components: Set<String>): Int {
        val projectId = _uiState.value.activeProject.id
        return components.count { aiCache.getCachedPath(projectId, it) != null }
    }

    fun activeAiProfile(): AiProviderProfile? {
        val settings = _uiState.value.settings
        val defaultId = _uiState.value.activeProject.aiDefaultProfileId
        return settings.aiProfiles.firstOrNull { it.id == defaultId }
            ?: settings.aiProfiles.firstOrNull()
    }

    fun generateSingleAiIcon(app: InstalledAppInfo, customPrompt: String?, ignoreCache: Boolean) {
        val profile = activeAiProfile()
        if (profile == null) {
            showSnackbar("Please add an AI provider profile in Settings first")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(singleAiBusyComponent = app.componentName) }
            try {
                val active = _uiState.value.activeProject
                val cachedPath = if (!ignoreCache) aiCache.getCachedPath(active.id, app.componentName) else null
                val finalPath = if (cachedPath != null) {
                    cachedPath
                } else {
                    val refBytes = if (profile.useOriginalIconAsReference) {
                        withContext(Dispatchers.IO) { appsScanner.loadOriginalIconPngBytes(app.packageName, 256) }
                    } else null
                    val prompt = customPrompt?.takeIf { it.isNotBlank() } ?: active.aiDefaultPrompt
                    val bytes = withContext(Dispatchers.IO) {
                        aiClient.generateIcon(profile, app.label, prompt, refBytes)
                    }
                    withContext(Dispatchers.IO) { aiCache.save(active.id, app.componentName, bytes) }
                }

                val existing = _uiState.value.activeProject.overrides[app.componentName]
                saveAppOverride(
                    AppIconOverride(
                        componentName = app.componentName,
                        packageName = app.packageName,
                        engineType = IconEngineType.AI_REDRAW,
                        proceduralConfig = existing?.proceduralConfig,
                        textSymbolConfig = existing?.textSymbolConfig,
                        aiCustomPrompt = customPrompt?.takeIf { it.isNotBlank() } ?: existing?.aiCustomPrompt,
                        cachedAiImagePath = finalPath,
                        customLabelText = existing?.customLabelText
                    )
                )
                refreshCacheStats()
                showSnackbar("AI icon ready for ${app.label}")
            } catch (t: Throwable) {
                showSnackbar(t.message ?: "AI generation failed")
            } finally {
                _uiState.update { it.copy(singleAiBusyComponent = null) }
            }
        }
    }

    fun startBatchAiGeneration(components: List<String>, ignoreCache: Boolean = false) {
        val profile = activeAiProfile()
        if (profile == null) {
            showSnackbar("Please add an AI provider profile in Settings first")
            return
        }
        val appMap = _uiState.value.installedApps.associateBy { it.componentName }
        val targets = components.mapNotNull { appMap[it] }
        if (targets.isEmpty()) return

        batchJob?.cancel()
        batchPaused = false
        batchJob = viewModelScope.launch {
            val active = _uiState.value.activeProject
            var completed = 0
            var skipped = 0
            val failedList = mutableListOf<String>()
            var lastErr: String? = null

            _uiState.update {
                it.copy(
                    batchAiProgress = BatchAiProgress(
                        running = true,
                        paused = false,
                        total = targets.size
                    )
                )
            }

            try {
                for (app in targets) {
                    while (batchPaused) {
                        delay(200)
                    }
                    _uiState.update {
                        it.copy(batchAiProgress = it.batchAiProgress.copy(currentAppLabel = app.label))
                    }
                    val cached = if (!ignoreCache) aiCache.getCachedPath(active.id, app.componentName) else null
                    if (cached != null) {
                        skipped++
                        completed++
                        applyAiOverrideQuietly(app, cached)
                    } else {
                        try {
                            val refBytes = if (profile.useOriginalIconAsReference) {
                                withContext(Dispatchers.IO) { appsScanner.loadOriginalIconPngBytes(app.packageName, 256) }
                            } else null
                            val existingPrompt = _uiState.value.activeProject.overrides[app.componentName]?.aiCustomPrompt
                            val prompt = existingPrompt?.takeIf { it.isNotBlank() } ?: active.aiDefaultPrompt
                            val bytes = withContext(Dispatchers.IO) {
                                aiClient.generateIcon(profile, app.label, prompt, refBytes)
                            }
                            val savedPath = withContext(Dispatchers.IO) {
                                aiCache.save(active.id, app.componentName, bytes)
                            }
                            applyAiOverrideQuietly(app, savedPath)
                            completed++
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (t: Throwable) {
                            failedList.add(app.componentName)
                            lastErr = t.message
                        }
                    }

                    _uiState.update {
                        it.copy(
                            batchAiProgress = it.batchAiProgress.copy(
                                completed = completed,
                                skippedCached = skipped,
                                failed = failedList.size,
                                lastError = lastErr,
                                failedComponents = failedList.toList()
                            )
                        )
                    }
                }
            } finally {
                refreshCacheStats()
                _uiState.update {
                    it.copy(
                        batchAiProgress = it.batchAiProgress.copy(
                            running = false,
                            paused = false,
                            currentAppLabel = ""
                        ),
                        selectedComponents = if (failedList.isEmpty()) emptySet() else failedList.toSet()
                    )
                }
            }
        }
    }

    private fun applyAiOverrideQuietly(app: InstalledAppInfo, path: String) {
        val active = _uiState.value.activeProject
        val existing = active.overrides[app.componentName]
        val updatedOverride = AppIconOverride(
            componentName = app.componentName,
            packageName = app.packageName,
            engineType = IconEngineType.AI_REDRAW,
            proceduralConfig = existing?.proceduralConfig,
            textSymbolConfig = existing?.textSymbolConfig,
            aiCustomPrompt = existing?.aiCustomPrompt,
            cachedAiImagePath = path,
            customLabelText = existing?.customLabelText,
            updatedAt = System.currentTimeMillis()
        )
        val overrides = active.overrides.toMutableMap().apply { put(app.componentName, updatedOverride) }
        commitProject(
            active.copy(
                overrides = overrides,
                adaptedComponents = active.adaptedComponents + app.componentName
            ),
            refreshAppFlags = true
        )
    }

    fun togglePauseBatchAi() {
        batchPaused = !batchPaused
        _uiState.update {
            it.copy(batchAiProgress = it.batchAiProgress.copy(paused = batchPaused))
        }
    }

    fun cancelBatchAi() {
        batchJob?.cancel()
        batchPaused = false
    }

    fun dismissBatchProgress() {
        _uiState.update { it.copy(batchAiProgress = BatchAiProgress()) }
    }
    // endregion

    // region Icon Pack APK Export
    fun buildIconPackApk() {
        if (_uiState.value.exportState.isBuilding) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(exportState = ExportState(isBuilding = true, progressText = "Preparing icons…"))
            }
            try {
                val active = _uiState.value.activeProject
                val apps = _uiState.value.installedApps
                val nextBuild = active.exportBuildNumber + 1
                val exportDir = File(context.filesDir, "exports").apply { mkdirs() }
                val signingDir = File(context.filesDir, "signing").apply { mkdirs() }
                val outputApk = File(exportDir, "${active.exportPackageName}.apk")

                val entries = withContext(Dispatchers.Default) {
                    apps.mapIndexed { idx, app ->
                        if (idx % 12 == 0) {
                            _uiState.update {
                                it.copy(
                                    exportState = it.exportState.copy(
                                        progressText = "Rendering ${idx + 1}/${apps.size} icons…"
                                    )
                                )
                            }
                        }
                        IconPackEntry(
                            componentName = app.componentName,
                            drawableName = app.packageName.replace('.', '_'),
                            pngBytes = engine.renderToPngBytes(app, active, size = 192)
                        )
                    }
                }

                _uiState.update {
                    it.copy(exportState = it.exportState.copy(progressText = "Assembling & signing APK…"))
                }

                val isFrameless = active.proceduralConfig.shape == com.iconcraft.studio.model.IconShape.FRAMELESS
                val spec = IconPackSpec(
                    packageName = active.exportPackageName,
                    appName = active.exportAppName,
                    versionCode = nextBuild,
                    versionName = "1.0.$nextBuild",
                    launcherIconPng = withContext(Dispatchers.Default) { engine.renderPackLauncherIconPng(active, 192) },
                    iconBackPng = if (isFrameless) null else withContext(Dispatchers.Default) { engine.generateFallbackBackPng(active, 192) },
                    iconMaskPng = if (isFrameless) null else withContext(Dispatchers.Default) { engine.generateFallbackMaskPng(active, 192) },
                    iconUponPng = if (isFrameless) null else withContext(Dispatchers.Default) { engine.generateFallbackUponPng(active, 192) },
                    scaleFactor = 0.85f,
                    entries = entries
                )

                val builtFile = withContext(Dispatchers.IO) {
                    apkBuilder.build(spec, signingDir, outputApk)
                }

                commitProject(
                    active.copy(
                        exportBuildNumber = nextBuild,
                        adaptedComponents = active.adaptedComponents + apps.map { it.componentName }.toSet()
                    ),
                    refreshAppFlags = true
                )

                _uiState.update {
                    it.copy(exportState = ExportState(isBuilding = false, apkFile = builtFile))
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(exportState = ExportState(isBuilding = false, error = t.message ?: "Build failed"))
                }
            }
        }
    }

    fun clearExportState() {
        _uiState.update { it.copy(exportState = ExportState()) }
    }

    fun installExportedApk(file: File) {
        when (val res = exporter.installApk(context, file)) {
            ExportActionResult.Success -> Unit
            ExportActionResult.NeedsInstallPermission -> showSnackbar("Please allow installing unknown apps, then tap Install again")
            is ExportActionResult.Error -> showSnackbar(res.message)
        }
    }

    fun shareExportedApk(file: File) {
        when (val res = exporter.shareApk(context, file)) {
            ExportActionResult.Success -> Unit
            is ExportActionResult.Error -> showSnackbar(res.message)
            ExportActionResult.NeedsInstallPermission -> Unit
        }
    }

    fun saveExportedApkToUri(file: File, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            when (val res = exporter.copyApkToUri(context, file, uri)) {
                ExportActionResult.Success -> showSnackbar("APK saved successfully")
                is ExportActionResult.Error -> showSnackbar(res.message)
                ExportActionResult.NeedsInstallPermission -> Unit
            }
        }
    }
    // endregion

    // region Settings & AI Profiles
    fun saveAiProfile(profile: AiProviderProfile) {
        val current = _uiState.value.settings
        val exists = current.aiProfiles.any { it.id == profile.id }
        val updatedProfiles = if (exists) {
            current.aiProfiles.map { if (it.id == profile.id) profile else it }
        } else {
            current.aiProfiles + profile
        }
        val nextSettings = current.copy(aiProfiles = updatedProfiles)
        viewModelScope.launch(Dispatchers.IO) { repository.saveSettings(nextSettings) }
        _uiState.update { it.copy(settings = nextSettings) }
        if (_uiState.value.activeProject.aiDefaultProfileId == null) {
            commitProject(_uiState.value.activeProject.copy(aiDefaultProfileId = profile.id))
        }
    }

    fun deleteAiProfile(profileId: String) {
        val current = _uiState.value.settings
        val nextSettings = current.copy(aiProfiles = current.aiProfiles.filterNot { it.id == profileId })
        viewModelScope.launch(Dispatchers.IO) { repository.saveSettings(nextSettings) }
        _uiState.update { it.copy(settings = nextSettings) }
    }

    fun setLanguage(language: AppLanguage) {
        val nextSettings = _uiState.value.settings.copy(language = language)
        viewModelScope.launch(Dispatchers.IO) { repository.saveSettings(nextSettings) }
        _uiState.update { it.copy(settings = nextSettings) }
        applyLanguageInternal(language)
    }

    private fun applyLanguageInternal(language: AppLanguage) {
        val tags = when (language) {
            AppLanguage.SYSTEM -> ""
            AppLanguage.EN -> "en"
            AppLanguage.ZH_CN -> "zh-CN"
        }
        AppCompatDelegate.setApplicationLocales(
            if (tags.isEmpty()) LocaleListCompat.getEmptyLocaleList()
            else LocaleListCompat.forLanguageTags(tags)
        )
    }

    fun refreshCacheStats() {
        viewModelScope.launch(Dispatchers.IO) {
            val stats = aiCache.stats()
            _uiState.update { it.copy(cacheStats = stats) }
        }
    }

    fun clearAiCache() {
        viewModelScope.launch(Dispatchers.IO) {
            aiCache.clearAll()
            val stats = aiCache.stats()
            _uiState.update { it.copy(cacheStats = stats) }
            showSnackbar("AI cache cleared")
        }
    }

    fun renderIconBitmap(app: InstalledAppInfo, size: Int = 128): Bitmap {
        return engine.render(app, _uiState.value.activeProject, size)
    }

    fun renderPresetPreviewBitmap(preset: StylePreset, size: Int = 112): Bitmap {
        val sample = _uiState.value.installedApps.firstOrNull()
        return engine.renderPresetPreview(sample, preset, size)
    }
    // endregion
}
