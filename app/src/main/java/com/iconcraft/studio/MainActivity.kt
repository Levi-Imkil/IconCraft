package com.iconcraft.studio

import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.iconcraft.studio.model.IconEngineType
import com.iconcraft.studio.ui.MainViewModel
import com.iconcraft.studio.ui.screens.AppsScreen
import com.iconcraft.studio.ui.screens.SettingsScreen
import com.iconcraft.studio.ui.screens.StudioScreen
import com.iconcraft.studio.ui.screens.ThemesScreen
import com.iconcraft.studio.ui.theme.IconCraftTheme

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IconCraftTheme {
                IconCraftApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconCraftApp(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingMultiSelect by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }

    val saveApkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri ->
        val file = state.exportState.apkFile
        if (uri != null && file != null) {
            viewModel.saveExportedApkToUri(file, uri)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val title = when (selectedTab) {
        0 -> stringResource(R.string.studio_title)
        1 -> stringResource(R.string.tab_apps)
        2 -> stringResource(R.string.themes_title)
        else -> stringResource(R.string.tab_settings)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.AutoFixHigh, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_studio)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Apps, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_apps)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.Palette, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_themes)) }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_settings)) }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (selectedTab) {
                0 -> StudioScreen(
                    state = state,
                    viewModel = viewModel,
                    onOpenExportSheet = {
                        showExportSheet = true
                        viewModel.buildIconPackApk()
                    },
                    onOpenAiSettings = {
                        selectedTab = 3
                    },
                    onOpenBatchAiApps = {
                        pendingMultiSelect = true
                        selectedTab = 1
                    }
                )
                1 -> AppsScreen(
                    state = state,
                    viewModel = viewModel,
                    startInMultiSelect = pendingMultiSelect,
                    onConsumedMultiSelectTrigger = { pendingMultiSelect = false }
                )
                2 -> ThemesScreen(state = state, viewModel = viewModel)
                else -> SettingsScreen(
                    state = state,
                    viewModel = viewModel,
                    onGoToAiStudio = {
                        viewModel.updateDefaultEngine(IconEngineType.AI_REDRAW)
                        selectedTab = 0
                    }
                )
            }
        }
    }

    if (showExportSheet) {
        val export = state.exportState
        ModalBottomSheet(
            onDismissRequest = {
                if (!export.isBuilding) {
                    showExportSheet = false
                    viewModel.clearExportState()
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.export_sheet_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${state.activeProject.exportAppName} (${state.activeProject.exportPackageName})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                when {
                    export.isBuilding -> {
                        CircularProgressIndicator(modifier = Modifier.size(36.dp))
                        Text(
                            text = export.progressText.ifBlank { stringResource(R.string.export_building) },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    export.error != null -> {
                        Text(
                            text = export.error,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Button(onClick = { viewModel.buildIconPackApk() }) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                    export.apkFile != null -> {
                        val file = export.apkFile
                        Text(
                            text = stringResource(R.string.export_success),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = String.format("%.2f MB", file.length() / (1024f * 1024f)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (viewModel.exporter.supportsDirectInstall) {
                            Button(
                                onClick = { viewModel.installExportedApk(file) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.InstallMobile, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.export_install_now))
                            }
                        } else {
                            Text(
                                text = stringResource(R.string.export_play_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { saveApkLauncher.launch(file.name) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.export_save_apk))
                            }
                            OutlinedButton(
                                onClick = { viewModel.shareExportedApk(file) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.export_share_apk))
                            }
                        }
                    }
                }
            }
        }
    }
}
