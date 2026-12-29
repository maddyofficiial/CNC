package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.Schema
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PrecisionManufacturing
import androidx.compose.material.icons.outlined.Schema
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.FileExportHelper
import com.example.ui.AppTab
import com.example.ui.DraftForgeViewModel
import com.example.ui.screens.CadEditorScreen
import com.example.ui.screens.CncStudioScreen
import com.example.ui.screens.DiagramsScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DraftForgeTheme
import com.example.ui.theme.InkSecondary

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(BlueprintSurface.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(BlueprintSurface.toArgb())
        )
        setContent {
            DraftForgeTheme {
                DraftForgeApp()
            }
        }
    }
}

private enum class ExportKind { DXF, SVG, NC }

@Composable
private fun DraftForgeApp(viewModel: DraftForgeViewModel = viewModel()) {
    val context = LocalContext.current
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val cadState by viewModel.cadState.collectAsStateWithLifecycle()
    val exportOptions by viewModel.exportOptions.collectAsStateWithLifecycle()
    val cncState by viewModel.cncState.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val toastMsg by viewModel.toastMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingExportKind by remember { mutableStateOf(ExportKind.DXF) }

    LaunchedEffect(toastMsg) {
        val msg = toastMsg ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeToast()
    }

    // Back button from secondary tabs returns to Draft workspace
    BackHandler(enabled = activeTab != AppTab.DRAFT) {
        viewModel.selectTab(AppTab.DRAFT)
    }

    // Zero-permission SAF File Importer (.dxf, .nc, .gcode, .tap, .txt)
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val result = FileExportHelper.readFromUri(context, uri)
            if (result != null) {
                viewModel.importExternalFile(result.first, result.second)
            }
        }
    }

    // Zero-permission SAF File Exporter (.dxf, .svg, .nc)
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            val content = when (pendingExportKind) {
                ExportKind.DXF -> viewModel.buildCurrentDxf()
                ExportKind.SVG -> viewModel.buildCurrentSvg()
                ExportKind.NC -> cncState.gcode
            }
            FileExportHelper.writeToUri(context, uri, content)
        }
    }

    val onExportDxf: () -> Unit = {
        pendingExportKind = ExportKind.DXF
        exportLauncher.launch(FileExportHelper.sanitizeFileName(cadState.document.name, "dxf"))
    }
    val onExportSvg: () -> Unit = {
        pendingExportKind = ExportKind.SVG
        exportLauncher.launch(FileExportHelper.sanitizeFileName(cadState.document.name, "svg"))
    }
    val onExportNc: () -> Unit = {
        pendingExportKind = ExportKind.NC
        exportLauncher.launch(FileExportHelper.sanitizeFileName(cncState.title, "nc"))
    }
    val onShareDxf: () -> Unit = {
        FileExportHelper.shareTextFile(
            context,
            FileExportHelper.sanitizeFileName(cadState.document.name, "dxf"),
            viewModel.buildCurrentDxf(exportOptions),
            "application/dxf"
        )
    }
    val onShareSvg: () -> Unit = {
        FileExportHelper.shareTextFile(
            context,
            FileExportHelper.sanitizeFileName(cadState.document.name, "svg"),
            viewModel.buildCurrentSvg(exportOptions),
            "image/svg+xml"
        )
    }
    val onShareNc: () -> Unit = {
        FileExportHelper.shareTextFile(
            context,
            FileExportHelper.sanitizeFileName(cncState.title, "nc"),
            cncState.gcode,
            "text/plain"
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                NavigationRail(
                    containerColor = BlueprintSurface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    AppTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { Icon(tabIcon(tab, selected), contentDescription = tab.label) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = BlueprintVoid,
                                selectedTextColor = CyanPrimary,
                                indicatorColor = CyanPrimary,
                                unselectedIconColor = InkSecondary,
                                unselectedTextColor = InkSecondary
                            ),
                            modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                        )
                    }
                }
                Scaffold(
                    containerColor = BlueprintVoid,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets(0.dp)
                ) { inner ->
                    Box(modifier = Modifier.fillMaxSize().padding(inner)) {
                        ActiveTabContent(
                            activeTab = activeTab,
                            viewModel = viewModel,
                            cadState = cadState,
                            exportOptions = exportOptions,
                            cncState = cncState,
                            projects = projects,
                            onExportDxf = onExportDxf,
                            onExportSvg = onExportSvg,
                            onExportNc = onExportNc,
                            onShareDxf = onShareDxf,
                            onShareSvg = onShareSvg,
                            onShareNc = onShareNc,
                            onImport = { importLauncher.launch(arrayOf("*/*")) },
                            onShareProject = { name, content, mime ->
                                FileExportHelper.shareTextFile(context, name, content, mime)
                            }
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = BlueprintVoid,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(
                        containerColor = BlueprintSurface,
                        tonalElevation = 0.dp
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(tabIcon(tab, selected), contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = BlueprintVoid,
                                    selectedTextColor = CyanPrimary,
                                    indicatorColor = CyanPrimary,
                                    unselectedIconColor = InkSecondary,
                                    unselectedTextColor = InkSecondary
                                ),
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    ActiveTabContent(
                        activeTab = activeTab,
                        viewModel = viewModel,
                        cadState = cadState,
                        exportOptions = exportOptions,
                        cncState = cncState,
                        projects = projects,
                        onExportDxf = onExportDxf,
                        onExportSvg = onExportSvg,
                        onExportNc = onExportNc,
                        onShareDxf = onShareDxf,
                        onShareSvg = onShareSvg,
                        onShareNc = onShareNc,
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                        onShareProject = { name, content, mime ->
                            FileExportHelper.shareTextFile(context, name, content, mime)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveTabContent(
    activeTab: AppTab,
    viewModel: DraftForgeViewModel,
    cadState: com.example.ui.CadUiState,
    exportOptions: com.example.cad.VectorExportOptions,
    cncState: com.example.ui.CncUiState,
    projects: List<com.example.data.ProjectEntity>,
    onExportDxf: () -> Unit,
    onExportSvg: () -> Unit,
    onExportNc: () -> Unit,
    onShareDxf: () -> Unit,
    onShareSvg: () -> Unit,
    onShareNc: () -> Unit,
    onImport: () -> Unit,
    onShareProject: (String, String, String) -> Unit
) {
    when (activeTab) {
        AppTab.DRAFT -> CadEditorScreen(
            state = cadState,
            exportOptions = exportOptions,
            viewModel = viewModel,
            onRequestExportDxf = onExportDxf,
            onRequestExportSvg = onExportSvg,
            onRequestShareDxf = onShareDxf,
            onRequestShareSvg = onShareSvg
        )
        AppTab.CNC -> CncStudioScreen(
            state = cncState,
            viewModel = viewModel,
            onRequestExportNc = onExportNc,
            onRequestShareNc = onShareNc
        )
        AppTab.DIAGRAMS -> DiagramsScreen(
            onOpenInCad = viewModel::openTemplateInCad,
            onOpenInCnc = viewModel::openTemplateInCnc,
            onInsertPart = { part, scale, rot, pos ->
                viewModel.insertStandardPart(part, scale, rot, pos)
            }
        )
        AppTab.FILES -> FilesScreen(
            projects = projects,
            onOpenProject = viewModel::openProject,
            onNewBlankDrawing = { viewModel.createNewBlankDrawing() },
            onImportFile = onImport,
            onRenameProject = viewModel::renameProject,
            onDuplicateProject = viewModel::duplicateProject,
            onDeleteProject = viewModel::deleteProject,
            onShareProject = onShareProject
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.DRAFT -> if (selected) Icons.Filled.Architecture else Icons.Outlined.Architecture
    AppTab.CNC -> if (selected) Icons.Filled.PrecisionManufacturing else Icons.Outlined.PrecisionManufacturing
    AppTab.DIAGRAMS -> if (selected) Icons.Filled.Schema else Icons.Outlined.Schema
    AppTab.FILES -> if (selected) Icons.Filled.FolderOpen else Icons.Outlined.FolderOpen
}
