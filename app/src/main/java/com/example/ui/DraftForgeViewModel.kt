package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.cad.CadCommandParser
import com.example.cad.CadDocument
import com.example.cad.CadEntity
import com.example.cad.CadGeometryEngine
import com.example.cad.CadLayer
import com.example.cad.CadPoint
import com.example.cad.CadSerializer
import com.example.cad.CadTool
import com.example.cad.CanvasTheme
import com.example.cad.CommandResult
import com.example.cad.DefaultLayers
import com.example.cad.DxfCodec
import com.example.cad.LineStyle
import com.example.cad.MeasurementReadout
import com.example.cad.SnapSettings
import com.example.cad.UnitSystem
import com.example.cad.VectorExportModule
import com.example.cad.VectorExportOptions
import com.example.cnc.CncGenerators
import com.example.cnc.GCodeParser
import com.example.cnc.ParsedGCode
import com.example.data.DraftForgeDatabase
import com.example.data.ProjectEntity
import com.example.data.ProjectRepository
import com.example.diagrams.DiagramTemplate
import com.example.diagrams.DiagramTemplates
import com.example.diagrams.StandardPart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    DRAFT("Draft"),
    CNC("CNC"),
    DIAGRAMS("Diagrams"),
    FILES("Files")
}

data class CadUiState(
    val projectId: Long? = null,
    val document: CadDocument = DiagramTemplates.all.first().buildDocument(),
    val activeLayerId: String = DefaultLayers.OUTLINE,
    val activeTool: CadTool = CadTool.LINE,
    val canvasTheme: CanvasTheme = CanvasTheme.BLUEPRINT_DARK,
    val showGrid: Boolean = true,
    val gridSnap: Boolean = true,
    val objectSnap: Boolean = true,
    val snapSettings: SnapSettings = SnapSettings(),
    val showDimensionOverlay: Boolean = true,
    val orthoMode: Boolean = false,
    val selectedEntityId: String? = null,
    val undoStack: List<List<CadEntity>> = emptyList(),
    val redoStack: List<List<CadEntity>> = emptyList(),
    val measurement: MeasurementReadout? = null,
    val commandFeedback: String? = null,
    val zoomExtentsTrigger: Int = 1,
    val isDirty: Boolean = false
)

data class CncUiState(
    val projectId: Long? = null,
    val title: String = "Housing Pocket Mill.nc",
    val gcode: String = DiagramTemplates.sampleGCodePocket,
    val parsed: ParsedGCode = GCodeParser.parse(DiagramTemplates.sampleGCodePocket),
    val isPlaying: Boolean = false,
    val simProgress: Float = 1.0f,
    val simSpeed: Float = 1.0f,
    val feedOverridePct: Float = 100f,
    val spindleOverridePct: Float = 100f,
    val isIsoView: Boolean = false
)

class DraftForgeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ProjectRepository(
        DraftForgeDatabase.getInstance(application).projectDao()
    )

    val projects: StateFlow<List<ProjectEntity>> = repository.allProjects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeTab = MutableStateFlow(AppTab.DRAFT)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _cadState = MutableStateFlow(CadUiState())
    val cadState: StateFlow<CadUiState> = _cadState.asStateFlow()

    private val _cncState = MutableStateFlow(CncUiState())
    val cncState: StateFlow<CncUiState> = _cncState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _exportOptions = MutableStateFlow(VectorExportOptions())
    val exportOptions: StateFlow<VectorExportOptions> = _exportOptions.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.seedIfEmpty()
        }
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    private fun postToast(msg: String) {
        _toastMessage.value = msg
    }

    // ---- CAD Operations ----

    fun setTool(tool: CadTool) {
        _cadState.update {
            it.copy(
                activeTool = tool,
                measurement = if (tool != CadTool.MEASURE) null else it.measurement
            )
        }
    }

    fun selectEntity(entityId: String?) {
        _cadState.update { it.copy(selectedEntityId = entityId) }
    }

    fun toggleGrid() = _cadState.update { it.copy(showGrid = !it.showGrid) }
    fun toggleGridSnap() = _cadState.update { it.copy(gridSnap = !it.gridSnap) }
    fun toggleObjectSnap() = _cadState.update { it.copy(objectSnap = !it.objectSnap) }
    fun toggleOrtho() = _cadState.update { it.copy(orthoMode = !it.orthoMode) }
    fun toggleDimensionOverlay() = _cadState.update { it.copy(showDimensionOverlay = !it.showDimensionOverlay) }

    fun updateSnapSettings(transform: (SnapSettings) -> SnapSettings) {
        _cadState.update { it.copy(snapSettings = transform(it.snapSettings), objectSnap = true) }
    }

    fun autoDimensionBounds() {
        val bounds = CadGeometryEngine.computeBounds(_cadState.value.document.entities) ?: run {
            postToast("Add geometry first to auto-dimension")
            return
        }
        val offset = maxOf(bounds.width, bounds.height) * 0.14
        val dimW = CadEntity.Dimension(
            layerId = DefaultLayers.DIMENSIONS,
            p1 = CadPoint(bounds.minX, bounds.minY),
            p2 = CadPoint(bounds.maxX, bounds.minY),
            offset = -offset
        )
        val dimH = CadEntity.Dimension(
            layerId = DefaultLayers.DIMENSIONS,
            p1 = CadPoint(bounds.maxX, bounds.minY),
            p2 = CadPoint(bounds.maxX, bounds.maxY),
            offset = offset
        )
        snapshotForUndo()
        _cadState.update { s ->
            s.copy(
                document = s.document.copy(entities = s.document.entities + listOf(dimW, dimH)),
                isDirty = true,
                zoomExtentsTrigger = s.zoomExtentsTrigger + 1
            )
        }
        postToast("Added overall W×H dimensions")
    }

    fun cycleCanvasTheme() {
        _cadState.update { s ->
            val values = CanvasTheme.entries
            val next = values[(values.indexOf(s.canvasTheme) + 1) % values.size]
            s.copy(canvasTheme = next)
        }
    }

    fun setGridSpacing(spacing: Double) {
        _cadState.update { it.copy(document = it.document.copy(gridSpacing = spacing.coerceIn(0.5, 100.0))) }
        postToast("Grid set to ${CadGeometryEngine.formatCoord(spacing)} ${_cadState.value.document.units.suffix}")
    }

    fun toggleUnits() {
        _cadState.update { s ->
            val next = if (s.document.units == UnitSystem.MM) UnitSystem.INCH else UnitSystem.MM
            s.copy(document = s.document.copy(units = next), isDirty = true)
        }
    }

    fun triggerZoomExtents() {
        _cadState.update { it.copy(zoomExtentsTrigger = it.zoomExtentsTrigger + 1) }
    }

    fun setMeasurement(readout: MeasurementReadout?) {
        _cadState.update { it.copy(measurement = readout) }
    }

    fun renameCurrentDrawing(name: String) {
        val clean = name.trim().ifEmpty { return }
        _cadState.update { it.copy(document = it.document.copy(name = clean), isDirty = true) }
    }

    fun addEntity(entity: CadEntity) {
        _cadState.update { s ->
            val history = (s.undoStack + listOf(s.document.entities)).takeLast(40)
            s.copy(
                document = s.document.copy(entities = s.document.entities + entity),
                undoStack = history,
                redoStack = emptyList(),
                isDirty = true
            )
        }
    }

    fun updateEntity(updated: CadEntity, pushUndo: Boolean = true) {
        _cadState.update { s ->
            val nextEntities = s.document.entities.map { if (it.id == updated.id) updated else it }
            s.copy(
                document = s.document.copy(entities = nextEntities),
                undoStack = if (pushUndo) (s.undoStack + listOf(s.document.entities)).takeLast(40) else s.undoStack,
                redoStack = if (pushUndo) emptyList() else s.redoStack,
                isDirty = true
            )
        }
    }

    fun snapshotForUndo() {
        _cadState.update { s ->
            s.copy(
                undoStack = (s.undoStack + listOf(s.document.entities)).takeLast(40),
                redoStack = emptyList()
            )
        }
    }

    fun deleteEntity(entityId: String) {
        _cadState.update { s ->
            if (s.document.entities.none { it.id == entityId }) return@update s
            s.copy(
                document = s.document.copy(entities = s.document.entities.filterNot { it.id == entityId }),
                undoStack = (s.undoStack + listOf(s.document.entities)).takeLast(40),
                redoStack = emptyList(),
                selectedEntityId = if (s.selectedEntityId == entityId) null else s.selectedEntityId,
                isDirty = true
            )
        }
    }

    fun duplicateSelected() {
        val id = _cadState.value.selectedEntityId ?: return
        val entity = _cadState.value.document.entities.firstOrNull { it.id == id } ?: return
        val copy = CadGeometryEngine.duplicate(entity, _cadState.value.document.gridSpacing)
        addEntity(copy)
        _cadState.update { it.copy(selectedEntityId = copy.id) }
    }

    fun rotateSelected90() {
        val id = _cadState.value.selectedEntityId ?: return
        val entity = _cadState.value.document.entities.firstOrNull { it.id == id } ?: return
        updateEntity(CadGeometryEngine.rotate90(entity))
    }

    fun mirrorSelectedX() {
        val id = _cadState.value.selectedEntityId ?: return
        val entity = _cadState.value.document.entities.firstOrNull { it.id == id } ?: return
        updateEntity(CadGeometryEngine.mirrorX(entity))
    }

    fun undo() {
        _cadState.update { s ->
            if (s.undoStack.isEmpty()) return@update s
            val prev = s.undoStack.last()
            s.copy(
                document = s.document.copy(entities = prev),
                undoStack = s.undoStack.dropLast(1),
                redoStack = s.redoStack + listOf(s.document.entities),
                selectedEntityId = null,
                isDirty = true
            )
        }
    }

    fun redo() {
        _cadState.update { s ->
            if (s.redoStack.isEmpty()) return@update s
            val next = s.redoStack.last()
            s.copy(
                document = s.document.copy(entities = next),
                redoStack = s.redoStack.dropLast(1),
                undoStack = s.undoStack + listOf(s.document.entities),
                selectedEntityId = null,
                isDirty = true
            )
        }
    }

    fun clearDrawing() {
        _cadState.update { s ->
            s.copy(
                document = s.document.copy(entities = emptyList()),
                undoStack = (s.undoStack + listOf(s.document.entities)).takeLast(40),
                redoStack = emptyList(),
                selectedEntityId = null,
                measurement = null,
                isDirty = true
            )
        }
        postToast("Canvas cleared")
    }

    fun createNewBlankDrawing(title: String = "New Drawing") {
        val doc = CadDocument(
            name = title.ifBlank { "New Drawing" },
            entities = emptyList(),
            layers = DefaultLayers.createAll()
        )
        _cadState.update {
            CadUiState(
                projectId = null,
                document = doc,
                activeTool = CadTool.LINE,
                zoomExtentsTrigger = it.zoomExtentsTrigger + 1,
                isDirty = false
            )
        }
        _activeTab.value = AppTab.DRAFT
        postToast("Started new drawing")
    }

    // ---- Layers ----

    fun setActiveLayer(layerId: String) {
        _cadState.update { it.copy(activeLayerId = layerId) }
    }

    fun toggleLayerVisible(layerId: String) {
        _cadState.update { s ->
            val layers = s.document.layers.map {
                if (it.id == layerId) it.copy(visible = !it.visible) else it
            }
            s.copy(document = s.document.copy(layers = layers), isDirty = true)
        }
    }

    fun toggleLayerLocked(layerId: String) {
        _cadState.update { s ->
            val layers = s.document.layers.map {
                if (it.id == layerId) it.copy(locked = !it.locked) else it
            }
            s.copy(document = s.document.copy(layers = layers), isDirty = true)
        }
    }

    fun isolateLayer(layerId: String) {
        _cadState.update { s ->
            val layers = s.document.layers.map { it.copy(visible = it.id == layerId) }
            s.copy(document = s.document.copy(layers = layers), activeLayerId = layerId, isDirty = true)
        }
        postToast("Isolated layer $layerId")
    }

    fun showAllLayers() {
        _cadState.update { s ->
            val layers = s.document.layers.map { it.copy(visible = true) }
            s.copy(document = s.document.copy(layers = layers), isDirty = true)
        }
    }

    fun updateLayerProperties(layerId: String, lineWidthMm: Float, style: LineStyle) {
        _cadState.update { s ->
            val layers = s.document.layers.map {
                if (it.id == layerId) it.copy(lineWidthMm = lineWidthMm, style = style) else it
            }
            s.copy(document = s.document.copy(layers = layers), isDirty = true)
        }
    }

    fun deleteLayer(layerId: String) {
        if (layerId == DefaultLayers.OUTLINE) {
            postToast("Default layer '0' cannot be deleted")
            return
        }
        _cadState.update { s ->
            val remaining = s.document.layers.filterNot { it.id == layerId }
            val reassigned = s.document.entities.map { e ->
                if (e.layerId == layerId) {
                    when (e) {
                        is CadEntity.Line -> e.copy(layerId = DefaultLayers.OUTLINE)
                        is CadEntity.Rectangle -> e.copy(layerId = DefaultLayers.OUTLINE)
                        is CadEntity.Circle -> e.copy(layerId = DefaultLayers.OUTLINE)
                        is CadEntity.Arc -> e.copy(layerId = DefaultLayers.OUTLINE)
                        is CadEntity.Polyline -> e.copy(layerId = DefaultLayers.OUTLINE)
                        is CadEntity.Dimension -> e.copy(layerId = DefaultLayers.OUTLINE)
                        is CadEntity.TextLabel -> e.copy(layerId = DefaultLayers.OUTLINE)
                    }
                } else e
            }
            s.copy(
                document = s.document.copy(layers = remaining, entities = reassigned),
                activeLayerId = if (s.activeLayerId == layerId) DefaultLayers.OUTLINE else s.activeLayerId,
                isDirty = true
            )
        }
        postToast("Layer deleted (objects moved to layer 0)")
    }

    fun addCustomLayer(name: String, colorArgb: Long, style: LineStyle) {
        val clean = name.trim().ifEmpty { return }
        val id = clean.uppercase().replace(Regex("[^A-Z0-9_]"), "_").take(12)
            .ifEmpty { "L_${_cadState.value.document.layers.size + 1}" }
        val uniqueId = if (_cadState.value.document.layers.any { it.id == id }) "${id}_${_cadState.value.document.layers.size}" else id
        val newLayer = CadLayer(uniqueId, clean, colorArgb, 1.6f, style)
        _cadState.update { s ->
            s.copy(
                document = s.document.copy(layers = s.document.layers + newLayer),
                activeLayerId = uniqueId,
                isDirty = true
            )
        }
        postToast("Layer '$clean' created")
    }

    // ---- Command Line ----

    fun executeCommand(raw: String) {
        val layerId = _cadState.value.activeLayerId
        val result = CadCommandParser.parse(raw, layerId)
        val feedback = when (result) {
            is CommandResult.AddEntity -> {
                addEntity(result.entity)
                triggerZoomExtents()
                result.message
            }
            is CommandResult.SetGrid -> {
                setGridSpacing(result.spacing)
                "Grid spacing = ${result.spacing}"
            }
            is CommandResult.SwitchTool -> {
                setTool(result.tool)
                "Tool -> ${result.tool.shortName}"
            }
            CommandResult.ZoomExtents -> {
                triggerZoomExtents()
                "Zoomed to extents"
            }
            CommandResult.Undo -> {
                undo()
                "Undo"
            }
            CommandResult.Redo -> {
                redo()
                "Redo"
            }
            CommandResult.ClearAll -> {
                clearDrawing()
                "All entities cleared"
            }
            is CommandResult.Info -> result.message
            is CommandResult.Error -> "ERR: ${result.message}"
        }
        _cadState.update { it.copy(commandFeedback = feedback) }
    }

    fun clearCommandFeedback() {
        _cadState.update { it.copy(commandFeedback = null) }
    }

    // ---- CNC Operations ----

    fun updateCncCode(gcode: String, title: String? = null) {
        val parsed = GCodeParser.parse(gcode)
        _cncState.update { s ->
            s.copy(
                gcode = gcode,
                title = title ?: s.title,
                parsed = parsed,
                simProgress = if (s.simProgress > 1f) 1f else s.simProgress
            )
        }
    }

    fun setCncPlaying(playing: Boolean) {
        _cncState.update { s ->
            val restart = playing && s.simProgress >= 0.995f
            s.copy(
                isPlaying = playing,
                simProgress = if (restart) 0f else s.simProgress
            )
        }
    }

    fun setCncProgress(progress: Float) {
        _cncState.update { it.copy(simProgress = progress.coerceIn(0f, 1f)) }
    }

    fun cycleCncSpeed() {
        _cncState.update { s ->
            val next = when {
                s.simSpeed < 1.5f -> 2.0f
                s.simSpeed < 3.0f -> 4.0f
                else -> 0.5f
            }
            s.copy(simSpeed = next)
        }
    }

    fun toggleCncIsoView() {
        _cncState.update { it.copy(isIsoView = !it.isIsoView) }
    }

    fun setFeedOverridePct(pct: Float) {
        _cncState.update { it.copy(feedOverridePct = pct.coerceIn(10f, 200f)) }
    }

    fun setSpindleOverridePct(pct: Float) {
        _cncState.update { it.copy(spindleOverridePct = pct.coerceIn(50f, 150f)) }
    }

    fun stepCncBlock(delta: Int) {
        _cncState.update { s ->
            val segs = s.parsed.segments
            if (segs.isEmpty()) return@update s
            val totalLen = segs.sumOf { it.lengthMm }.coerceAtLeast(1e-6)
            val targetLen = totalLen * s.simProgress
            var acc = 0.0
            var curIdx = segs.lastIndex
            for (i in segs.indices) {
                if (acc + segs[i].lengthMm >= targetLen - 1e-4) {
                    curIdx = i
                    break
                }
                acc += segs[i].lengthMm
            }
            val nextIdx = (curIdx + delta).coerceIn(0, segs.lastIndex)
            val newLen = segs.take(nextIdx + 1).sumOf { it.lengthMm }
            s.copy(isPlaying = false, simProgress = (newLen / totalLen).toFloat().coerceIn(0f, 1f))
        }
    }

    fun sendCurrentCadToCnc(
        safeZ: Double = 5.0,
        totalDepth: Double = 3.0,
        passDepth: Double = 1.5,
        feedRate: Double = 600.0,
        spindleRpm: Int = 14000
    ) {
        val doc = _cadState.value.document
        val gcode = CncGenerators.generateFromCad(
            doc = doc,
            safeZ = safeZ,
            totalDepth = totalDepth,
            passDepth = passDepth,
            feedRate = feedRate,
            spindleRpm = spindleRpm
        )
        val parsed = GCodeParser.parse(gcode)
        _cncState.value = CncUiState(
            projectId = null,
            title = "${doc.name}.nc",
            gcode = gcode,
            parsed = parsed,
            isPlaying = false,
            simProgress = 1f,
            isIsoView = false
        )
        _activeTab.value = AppTab.CNC
        postToast("Converted ${doc.entities.size} entities to G-code")
    }

    fun loadGeneratedGCode(title: String, gcode: String) {
        val parsed = GCodeParser.parse(gcode)
        _cncState.value = CncUiState(
            projectId = null,
            title = title,
            gcode = gcode,
            parsed = parsed,
            isPlaying = false,
            simProgress = 1f,
            isIsoView = _cncState.value.isIsoView
        )
        postToast("Generated $title")
    }

    // ---- Templates & Projects Persistence ----

    fun openTemplateInCad(template: DiagramTemplate) {
        val doc = template.buildDocument()
        _cadState.update {
            CadUiState(
                projectId = null,
                document = doc,
                activeTool = CadTool.SELECT,
                zoomExtentsTrigger = it.zoomExtentsTrigger + 1,
                isDirty = true
            )
        }
        _activeTab.value = AppTab.DRAFT
        postToast("Opened ${template.title}")
    }

    fun openTemplateInCnc(template: DiagramTemplate) {
        val doc = template.buildDocument()
        val gcode = CncGenerators.generateFromCad(doc)
        _cncState.value = CncUiState(
            projectId = null,
            title = "${template.title}.nc",
            gcode = gcode,
            parsed = GCodeParser.parse(gcode),
            simProgress = 1f
        )
        _activeTab.value = AppTab.CNC
        postToast("Generated toolpath for ${template.title}")
    }

    fun saveCurrentCadProject() {
        val s = _cadState.value
        viewModelScope.launch(Dispatchers.IO) {
            val id = repository.saveCadProject(s.projectId, s.document)
            _cadState.update { it.copy(projectId = id, isDirty = false) }
            postToast("Saved \"${s.document.name}\"")
        }
    }

    fun saveCurrentCncProject() {
        val s = _cncState.value
        viewModelScope.launch(Dispatchers.IO) {
            val id = repository.saveCncProject(s.projectId, s.title, s.gcode)
            _cncState.update { it.copy(projectId = id) }
            postToast("Saved \"${s.title}\"")
        }
    }

    fun openProject(project: ProjectEntity) {
        if (project.projectType == "CNC") {
            _cncState.value = CncUiState(
                projectId = project.id,
                title = project.title,
                gcode = project.payload,
                parsed = GCodeParser.parse(project.payload),
                simProgress = 1f
            )
            _activeTab.value = AppTab.CNC
        } else {
            val doc = CadSerializer.fromJson(project.payload, project.title)
            _cadState.update {
                CadUiState(
                    projectId = project.id,
                    document = doc,
                    activeTool = CadTool.SELECT,
                    zoomExtentsTrigger = it.zoomExtentsTrigger + 1,
                    isDirty = false
                )
            }
            _activeTab.value = AppTab.DRAFT
        }
        postToast("Loaded ${project.title}")
    }

    fun renameProject(id: Long, newTitle: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.rename(id, newTitle)
            if (_cadState.value.projectId == id) {
                _cadState.update { it.copy(document = it.document.copy(name = newTitle.trim())) }
            }
            if (_cncState.value.projectId == id) {
                _cncState.update { it.copy(title = newTitle.trim()) }
            }
        }
    }

    fun duplicateProject(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.duplicate(id)
            postToast("Project duplicated")
        }
    }

    fun deleteProject(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.delete(id)
            if (_cadState.value.projectId == id) _cadState.update { it.copy(projectId = null) }
            if (_cncState.value.projectId == id) _cncState.update { it.copy(projectId = null) }
            postToast("Project deleted")
        }
    }

    fun importExternalFile(fileName: String, content: String) {
        val lower = fileName.lowercase()
        when {
            lower.endsWith(".dxf") -> {
                val doc = DxfCodec.parseDxf(content, fileName.removeSuffix(".dxf").removeSuffix(".DXF"))
                _cadState.update {
                    CadUiState(
                        projectId = null,
                        document = doc,
                        activeTool = CadTool.SELECT,
                        zoomExtentsTrigger = it.zoomExtentsTrigger + 1,
                        isDirty = true
                    )
                }
                viewModelScope.launch(Dispatchers.IO) {
                    val savedId = repository.saveCadProject(null, doc)
                    _cadState.update { it.copy(projectId = savedId, isDirty = false) }
                }
                _activeTab.value = AppTab.DRAFT
                postToast("Imported DXF: ${doc.entities.size} entities")
            }
            lower.endsWith(".nc") || lower.endsWith(".gcode") || lower.endsWith(".tap") || lower.endsWith(".cnc") || lower.endsWith(".txt") -> {
                val parsed = GCodeParser.parse(content)
                _cncState.value = CncUiState(
                    projectId = null,
                    title = fileName,
                    gcode = content,
                    parsed = parsed,
                    simProgress = 1f
                )
                viewModelScope.launch(Dispatchers.IO) {
                    val savedId = repository.saveCncProject(null, fileName, content)
                    _cncState.update { it.copy(projectId = savedId) }
                }
                _activeTab.value = AppTab.CNC
                postToast("Imported CNC: ${parsed.segments.size} moves")
            }
            else -> {
                // Attempt DXF detection first, fallback to CNC
                if (content.contains("ENTITIES") && content.contains("ENDSEC")) {
                    importExternalFile("$fileName.dxf", content)
                } else {
                    importExternalFile("$fileName.nc", content)
                }
            }
        }
    }

    fun updateExportOptions(transform: (VectorExportOptions) -> VectorExportOptions) {
        _exportOptions.update(transform)
    }

    fun insertStandardPart(part: StandardPart, scale: Double, rotationDeg: Double, insertAt: CadPoint) {
        val raw = part.buildEntities()
        val placed = CadGeometryEngine.scaleAndPlace(raw, scale, rotationDeg, insertAt)
        if (placed.isEmpty()) return
        snapshotForUndo()
        _cadState.update { s ->
            s.copy(
                document = s.document.copy(entities = s.document.entities + placed),
                isDirty = true,
                zoomExtentsTrigger = s.zoomExtentsTrigger + 1
            )
        }
        _activeTab.value = AppTab.DRAFT
        postToast("Inserted ${part.name} (${String.format(java.util.Locale.US, "%.2f×", scale)})")
    }

    fun buildCurrentDxf(options: VectorExportOptions = _exportOptions.value): String =
        VectorExportModule.buildDxf(_cadState.value.document, options)

    fun buildCurrentSvg(options: VectorExportOptions = _exportOptions.value): String =
        VectorExportModule.buildSvg(_cadState.value.document, options)

    // Helper for quick CAD entity placement dialog
    fun addQuickEntity(p1: CadPoint, p2: CadPoint, tool: CadTool) {
        val layer = _cadState.value.activeLayerId
        val e = when (tool) {
            CadTool.LINE -> CadEntity.Line(layerId = layer, start = p1, end = p2)
            CadTool.RECT -> CadEntity.Rectangle(layerId = layer, p1 = p1, p2 = p2)
            CadTool.CIRCLE -> CadEntity.Circle(layerId = layer, center = p1, radius = p1.distanceTo(p2).coerceAtLeast(0.5))
            CadTool.DIM -> CadEntity.Dimension(layerId = DefaultLayers.DIMENSIONS, p1 = p1, p2 = p2)
            else -> return
        }
        addEntity(e)
    }
}
