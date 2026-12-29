package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.ChangeCircle
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FitScreen
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Grid4x4
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LinearScale
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Polyline
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.RotateRight
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Timeline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cad.CadEntity
import com.example.cad.CadGeometryEngine
import com.example.cad.CadPoint
import com.example.cad.CadTool
import com.example.cad.DefaultLayers
import com.example.cad.SnapResult
import com.example.ui.CadUiState
import com.example.ui.DraftForgeViewModel
import com.example.ui.components.drawBlueprintGrid
import com.example.ui.components.drawCadEntity
import com.example.ui.components.drawPolarGuide
import com.example.ui.components.drawPrecisionDimensionOverlays
import com.example.ui.components.drawSnapGlyph
import com.example.ui.components.screenToWorld
import com.example.ui.components.worldToScreen
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.BlueprintSurfaceHigh
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

@Composable
fun CadEditorScreen(
    state: CadUiState,
    exportOptions: com.example.cad.VectorExportOptions,
    viewModel: DraftForgeViewModel,
    onRequestExportDxf: () -> Unit,
    onRequestExportSvg: () -> Unit,
    onRequestShareDxf: () -> Unit,
    onRequestShareSvg: () -> Unit,
    modifier: Modifier = Modifier
) {
    var viewportSize by remember { mutableStateOf(Size(800f, 1000f)) }
    var centerWorld by remember { mutableStateOf(CadPoint(0.0, 0.0)) }
    var zoomPxPerUnit by remember { mutableFloatStateOf(4.2f) }

    var cursorWorld by remember { mutableStateOf(CadPoint(0.0, 0.0)) }
    var activeSnap by remember { mutableStateOf<SnapResult?>(null) }
    var activePolarAngle by remember { mutableStateOf<Double?>(null) }
    var anchorPoint by remember { mutableStateOf<CadPoint?>(null) }
    var arcStartAngle by remember { mutableStateOf<Double?>(null) }
    val polyPoints = remember { mutableStateListOf<CadPoint>() }

    var showLayersSheet by remember { mutableStateOf(false) }
    var showSnapSheet by remember { mutableStateOf(false) }
    var showPartsSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showInspectorSheet by remember { mutableStateOf(false) }
    var showCommandBar by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var pendingTextPos by remember { mutableStateOf<CadPoint?>(null) }
    var showGridDialog by remember { mutableStateOf(false) }
    var commandInput by remember { mutableStateOf("") }

    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
        }
    }

    // Auto zoom-extents whenever requested or a new document loads
    LaunchedEffect(state.zoomExtentsTrigger, viewportSize.width, viewportSize.height) {
        if (viewportSize.width < 10f || viewportSize.height < 10f) return@LaunchedEffect
        val bounds = CadGeometryEngine.computeBounds(state.document.entities)
        if (bounds == null) {
            centerWorld = CadPoint(50.0, 50.0)
            zoomPxPerUnit = 4.5f
        } else {
            val zx = (viewportSize.width * 0.78f) / bounds.width.toFloat()
            val zy = (viewportSize.height * 0.76f) / bounds.height.toFloat()
            zoomPxPerUnit = minOf(zx, zy).coerceIn(0.4f, 60f)
            centerWorld = CadPoint(bounds.centerX, bounds.centerY)
        }
    }

    // Clear in-progress multi-point state when switching tools
    LaunchedEffect(state.activeTool) {
        anchorPoint = null
        arcStartAngle = null
        polyPoints.clear()
        activeSnap = null
    }

    val activeLayer = state.document.layerById(state.activeLayerId)
    val selectedEntity = state.document.entities.firstOrNull { it.id == state.selectedEntityId }

    Column(modifier = modifier.fillMaxSize().background(BlueprintVoid)) {
        // ---- Top Drafting Header ----
        Surface(
            color = BlueprintSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showRenameDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = state.document.name,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (state.isDirty) {
                            Spacer(Modifier.width(5.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AmberSecondary)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier.size(8.dp).clip(CircleShape).background(activeLayer.color)
                        )
                        Text(
                            text = "${activeLayer.id} · ${state.document.entities.size} obj · ${state.document.units.suffix}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    }
                }

                IconButton(
                    onClick = viewModel::undo,
                    enabled = state.undoStack.isNotEmpty(),
                    modifier = Modifier.testTag("cad_undo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = viewModel::redo,
                    enabled = state.redoStack.isNotEmpty(),
                    modifier = Modifier.testTag("cad_redo_btn")
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo", modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = { showLayersSheet = true },
                    modifier = Modifier.testTag("cad_layers_btn")
                ) {
                    Icon(Icons.Outlined.Layers, contentDescription = "Layers", tint = activeLayer.color, modifier = Modifier.size(21.dp))
                }
                IconButton(
                    onClick = { showExportSheet = true },
                    modifier = Modifier.testTag("cad_export_btn")
                ) {
                    Icon(Icons.Outlined.FileUpload, contentDescription = "Export DXF or SVG", tint = EmeraldTertiary, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = viewModel::saveCurrentCadProject,
                    modifier = Modifier.testTag("cad_save_btn")
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = "Save drawing", tint = if (state.isDirty) CyanPrimary else InkSecondary, modifier = Modifier.size(20.dp))
                }
                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.testTag("cad_more_btn")
                    ) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "More CAD options", modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Export / Send to CNC") },
                            leadingIcon = { Icon(Icons.Outlined.FileUpload, contentDescription = null) },
                            onClick = { showMoreMenu = false; showExportSheet = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Zoom Extents") },
                            leadingIcon = { Icon(Icons.Outlined.FitScreen, contentDescription = null) },
                            onClick = { showMoreMenu = false; viewModel.triggerZoomExtents() }
                        )
                        DropdownMenuItem(
                            text = { Text("Canvas: ${state.canvasTheme.label}") },
                            leadingIcon = { Icon(Icons.Outlined.Palette, contentDescription = null) },
                            onClick = { showMoreMenu = false; viewModel.cycleCanvasTheme() }
                        )
                        DropdownMenuItem(
                            text = { Text("Units: ${state.document.units.suffix.uppercase()}") },
                            leadingIcon = { Icon(Icons.Outlined.Straighten, contentDescription = null) },
                            onClick = { showMoreMenu = false; viewModel.toggleUnits() }
                        )
                        DropdownMenuItem(
                            text = { Text("Grid Spacing (${state.document.gridSpacing})") },
                            leadingIcon = { Icon(Icons.Outlined.Grid4x4, contentDescription = null) },
                            onClick = { showMoreMenu = false; showGridDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text("New Blank Drawing") },
                            leadingIcon = { Icon(Icons.Outlined.NoteAdd, contentDescription = null) },
                            onClick = { showMoreMenu = false; viewModel.createNewBlankDrawing() }
                        )
                        DropdownMenuItem(
                            text = { Text("Clear Canvas") },
                            leadingIcon = { Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = CoralError) },
                            onClick = { showMoreMenu = false; viewModel.clearDrawing() }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = BlueprintOutline, thickness = 1.dp)

        // ---- Interactive CAD Canvas Area ----
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { viewportSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .pointerInput(
                    state.activeTool,
                    state.document.entities,
                    state.document.layers,
                    state.gridSnap,
                    state.objectSnap,
                    state.snapSettings,
                    state.orthoMode,
                    state.document.gridSpacing,
                    state.activeLayerId
                ) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)
                        var isMultiTouch = false
                        var moved = false
                        var dragDistance = 0f
                        var lastWorld = screenToWorld(firstDown.position, viewportSize, centerWorld, zoomPxPerUnit)
                        val startWorld = lastWorld

                        // Hit test on start for SELECT dragging
                        val hitOnDown = if (state.activeTool == CadTool.SELECT) {
                            CadGeometryEngine.hitTest(
                                startWorld,
                                state.document.entities,
                                state.document.layers,
                                toleranceWorld = 24.0 / zoomPxPerUnit
                            )
                        } else null
                        var draggedEntityId: String? = null
                        var dragSnapshotted = false

                        do {
                            val event = awaitPointerEvent()
                            val activePointers = event.changes.filter { it.pressed }
                            if (activePointers.size >= 2) {
                                isMultiTouch = true
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                val centroid = event.calculateCentroid(useCurrent = true)
                                if (zoomChange != 1f || panChange != Offset.Zero) {
                                    val beforeWorld = screenToWorld(centroid, viewportSize, centerWorld, zoomPxPerUnit)
                                    zoomPxPerUnit = (zoomPxPerUnit * zoomChange).coerceIn(0.35f, 120f)
                                    val afterWorld = screenToWorld(centroid, viewportSize, centerWorld, zoomPxPerUnit)
                                    centerWorld = CadPoint(
                                        centerWorld.x + (beforeWorld.x - afterWorld.x) - panChange.x / zoomPxPerUnit,
                                        centerWorld.y + (beforeWorld.y - afterWorld.y) + panChange.y / zoomPxPerUnit
                                    )
                                    event.changes.forEach { it.consume() }
                                }
                            } else if (!isMultiTouch && activePointers.size == 1) {
                                val change = activePointers.first()
                                val delta = change.position - change.previousPosition
                                dragDistance += delta.getDistance()
                                if (dragDistance > 6f) moved = true
                                val raw = screenToWorld(change.position, viewportSize, centerWorld, zoomPxPerUnit)
                                val snap = CadGeometryEngine.findSnapPoint(
                                    rawWorld = raw,
                                    entities = state.document.entities,
                                    layers = state.document.layers,
                                    gridSpacing = state.document.gridSpacing,
                                    snapToleranceWorld = 24.0 / zoomPxPerUnit,
                                    enableObjectSnap = state.objectSnap,
                                    enableGridSnap = state.gridSnap,
                                    snapSettings = state.snapSettings,
                                    anchorPoint = anchorPoint
                                )
                                var snapped = snap?.point ?: raw
                                activePolarAngle = null
                                if (state.orthoMode && anchorPoint != null &&
                                    (state.activeTool == CadTool.LINE || state.activeTool == CadTool.POLY || state.activeTool == CadTool.DIM)
                                ) {
                                    snapped = CadGeometryEngine.applyOrtho(anchorPoint!!, snapped)
                                } else if (state.snapSettings.polarTracking && anchorPoint != null && snap == null &&
                                    (state.activeTool == CadTool.LINE || state.activeTool == CadTool.POLY || state.activeTool == CadTool.DIM)
                                ) {
                                    val (pt, ang) = CadGeometryEngine.applyPolarTracking(anchorPoint!!, snapped, state.snapSettings.polarStepDeg)
                                    snapped = pt
                                    activePolarAngle = ang
                                }
                                activeSnap = snap
                                cursorWorld = snapped

                                when (state.activeTool) {
                                    CadTool.PAN -> {
                                        if (moved) {
                                            centerWorld = CadPoint(
                                                centerWorld.x - delta.x / zoomPxPerUnit,
                                                centerWorld.y + delta.y / zoomPxPerUnit
                                            )
                                            change.consume()
                                        }
                                    }
                                    CadTool.SELECT -> {
                                        if (moved && hitOnDown != null && state.selectedEntityId == hitOnDown.id) {
                                            if (!dragSnapshotted) {
                                                viewModel.snapshotForUndo()
                                                dragSnapshotted = true
                                                draggedEntityId = hitOnDown.id
                                            }
                                            val dx = raw.x - lastWorld.x
                                            val dy = raw.y - lastWorld.y
                                            val cur = state.document.entities.firstOrNull { it.id == draggedEntityId }
                                            if (cur != null) {
                                                viewModel.updateEntity(CadGeometryEngine.translate(cur, dx, dy), pushUndo = false)
                                            }
                                            change.consume()
                                        } else if (moved && hitOnDown == null) {
                                            // Free pan when dragging empty space in Select mode
                                            centerWorld = CadPoint(
                                                centerWorld.x - delta.x / zoomPxPerUnit,
                                                centerWorld.y + delta.y / zoomPxPerUnit
                                            )
                                            change.consume()
                                        }
                                    }
                                    else -> {
                                        if (moved) change.consume()
                                    }
                                }
                                lastWorld = raw
                            }
                        } while (event.changes.any { it.pressed })

                        // Handle tap release for drafting tools
                        if (!isMultiTouch && draggedEntityId == null) {
                            val rawTap = screenToWorld(firstDown.position, viewportSize, centerWorld, zoomPxPerUnit)
                            val snap = if (state.activeTool != CadTool.SELECT && state.activeTool != CadTool.ERASE && state.activeTool != CadTool.PAN) {
                                CadGeometryEngine.findSnapPoint(
                                    rawWorld = if (moved) cursorWorld else rawTap,
                                    entities = state.document.entities,
                                    layers = state.document.layers,
                                    gridSpacing = state.document.gridSpacing,
                                    snapToleranceWorld = 24.0 / zoomPxPerUnit,
                                    enableObjectSnap = state.objectSnap,
                                    enableGridSnap = state.gridSnap
                                )
                            } else null
                            var p = snap?.point ?: (if (moved) cursorWorld else rawTap)
                            if (state.orthoMode && anchorPoint != null &&
                                (state.activeTool == CadTool.LINE || state.activeTool == CadTool.POLY || state.activeTool == CadTool.DIM)
                            ) {
                                p = CadGeometryEngine.applyOrtho(anchorPoint!!, p)
                            }
                            activeSnap = snap
                            cursorWorld = p

                            when (state.activeTool) {
                                CadTool.SELECT -> {
                                    if (!moved) {
                                        val hit = CadGeometryEngine.hitTest(rawTap, state.document.entities, state.document.layers, 24.0 / zoomPxPerUnit)
                                        viewModel.selectEntity(hit?.id)
                                    }
                                }
                                CadTool.ERASE -> {
                                    if (!moved) {
                                        val hit = CadGeometryEngine.hitTest(rawTap, state.document.entities, state.document.layers, 26.0 / zoomPxPerUnit)
                                        if (hit != null) viewModel.deleteEntity(hit.id)
                                    }
                                }
                                CadTool.LINE -> {
                                    val a = anchorPoint
                                    if (a == null) anchorPoint = p
                                    else if (a.distanceTo(p) > 0.2) {
                                        viewModel.addEntity(CadEntity.Line(layerId = state.activeLayerId, start = a, end = p))
                                        anchorPoint = null
                                    }
                                }
                                CadTool.RECT -> {
                                    val a = anchorPoint
                                    if (a == null) anchorPoint = p
                                    else if (a.distanceTo(p) > 0.5) {
                                        viewModel.addEntity(CadEntity.Rectangle(layerId = state.activeLayerId, p1 = a, p2 = p))
                                        anchorPoint = null
                                    }
                                }
                                CadTool.CIRCLE -> {
                                    val a = anchorPoint
                                    if (a == null) anchorPoint = p
                                    else {
                                        val r = a.distanceTo(p)
                                        if (r > 0.3) {
                                            viewModel.addEntity(CadEntity.Circle(layerId = state.activeLayerId, center = a, radius = r))
                                            anchorPoint = null
                                        }
                                    }
                                }
                                CadTool.ARC -> {
                                    val a = anchorPoint
                                    val startA = arcStartAngle
                                    if (a == null) {
                                        anchorPoint = p
                                    } else if (startA == null) {
                                        if (a.distanceTo(p) > 0.5) {
                                            arcStartAngle = atan2(p.y - a.y, p.x - a.x) * 180.0 / PI
                                        }
                                    } else {
                                        val endA = atan2(p.y - a.y, p.x - a.x) * 180.0 / PI
                                        var sweep = CadGeometryEngine.normalizeAngleDeg(endA - startA)
                                        if (sweep < 5.0) sweep = 180.0
                                        val r = a.distanceTo(p).coerceAtLeast(1.0)
                                        viewModel.addEntity(
                                            CadEntity.Arc(
                                                layerId = state.activeLayerId,
                                                center = a,
                                                radius = r,
                                                startAngleDeg = CadGeometryEngine.normalizeAngleDeg(startA),
                                                sweepAngleDeg = sweep
                                            )
                                        )
                                        anchorPoint = null
                                        arcStartAngle = null
                                    }
                                }
                                CadTool.POLY -> {
                                    polyPoints.add(p)
                                    anchorPoint = p
                                }
                                CadTool.DIM -> {
                                    val a = anchorPoint
                                    if (a == null) anchorPoint = p
                                    else if (a.distanceTo(p) > 0.5) {
                                        viewModel.addEntity(CadEntity.Dimension(layerId = DefaultLayers.DIMENSIONS, p1 = a, p2 = p, offset = 12.0))
                                        anchorPoint = null
                                    }
                                }
                                CadTool.MEASURE -> {
                                    val a = anchorPoint
                                    if (a == null) {
                                        anchorPoint = p
                                        viewModel.setMeasurement(null)
                                    } else {
                                        viewModel.setMeasurement(CadGeometryEngine.measure(a, p))
                                        anchorPoint = null
                                    }
                                }
                                CadTool.TEXT -> {
                                    if (!moved) pendingTextPos = p
                                }
                                CadTool.PAN -> Unit
                            }
                        }
                    }
                }
        ) {
            // Main Vector CAD Canvas
            Canvas(modifier = Modifier.fillMaxSize().testTag("cad_main_canvas")) {
                if (state.showGrid) {
                    drawBlueprintGrid(centerWorld, zoomPxPerUnit, state.document.gridSpacing, state.canvasTheme)
                } else {
                    drawRect(com.example.ui.components.canvasColors(state.canvasTheme).first)
                }

                // Draw committed entities
                state.document.entities.forEach { entity ->
                    val layer = state.document.layerById(entity.layerId)
                    if (layer.visible) {
                        drawCadEntity(
                            entity = entity,
                            layer = layer,
                            centerWorld = centerWorld,
                            zoomPxPerUnit = zoomPxPerUnit,
                            theme = state.canvasTheme,
                            isSelected = entity.id == state.selectedEntityId,
                            textPaint = textPaint
                        )
                    }
                }

                // Precision Dimensioning Overlays (outer W/H envelope + micro-callouts)
                if (state.showDimensionOverlay) {
                    drawPrecisionDimensionOverlays(
                        document = state.document,
                        centerWorld = centerWorld,
                        zoomPxPerUnit = zoomPxPerUnit,
                        theme = state.canvasTheme,
                        textPaint = textPaint
                    )
                }

                // Live Polar Tracking guide ray
                val polarAng = activePolarAngle
                val polarAnchor = anchorPoint
                if (polarAng != null && polarAnchor != null) {
                    drawPolarGuide(polarAnchor, polarAng, centerWorld, zoomPxPerUnit)
                }

                // Draw active measurement overlay
                state.measurement?.let { m ->
                    val s1 = worldToScreen(m.p1, centerWorld, zoomPxPerUnit)
                    val s2 = worldToScreen(m.p2, centerWorld, zoomPxPerUnit)
                    drawLine(
                        AmberSecondary, s1, s2, strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                    )
                    drawCircle(AmberSecondary, 6f, s1)
                    drawCircle(AmberSecondary, 6f, s2)
                }

                // Draw live rubber-band drafting preview
                val previewDash = PathEffect.dashPathEffect(floatArrayOf(12f, 6f))
                val previewStroke = Stroke(width = 2.6f, cap = StrokeCap.Round, pathEffect = previewDash)
                val anchor = anchorPoint
                if (anchor != null && state.activeTool != CadTool.POLY) {
                    val sa = worldToScreen(anchor, centerWorld, zoomPxPerUnit)
                    val sc = worldToScreen(cursorWorld, centerWorld, zoomPxPerUnit)
                    when (state.activeTool) {
                        CadTool.LINE, CadTool.DIM, CadTool.MEASURE -> {
                            drawLine(CyanPrimary, sa, sc, strokeWidth = 2.6f, pathEffect = previewDash)
                            val dist = CadGeometryEngine.formatCoord(anchor.distanceTo(cursorWorld))
                            val mid = Offset((sa.x + sc.x) / 2f, (sa.y + sc.y) / 2f - 14f)
                            textPaint.color = CyanPrimary.toArgb()
                            textPaint.textSize = 26f
                            textPaint.textAlign = Paint.Align.CENTER
                            drawContext.canvas.nativeCanvas.drawText("$dist ${state.document.units.suffix}", mid.x, mid.y, textPaint)
                        }
                        CadTool.RECT -> {
                            val topLeft = Offset(minOf(sa.x, sc.x), minOf(sa.y, sc.y))
                            val w = kotlin.math.abs(sc.x - sa.x)
                            val h = kotlin.math.abs(sc.y - sa.y)
                            drawRect(CyanPrimary, topLeft, Size(w, h), style = previewStroke)
                        }
                        CadTool.CIRCLE -> {
                            val rPx = hypot(sc.x - sa.x, sc.y - sa.y).coerceAtLeast(1f)
                            drawCircle(CyanPrimary, rPx, sa, style = previewStroke)
                            drawLine(AmberSecondary.copy(alpha = 0.7f), sa, sc, strokeWidth = 1.6f)
                        }
                        CadTool.ARC -> {
                            val rPx = hypot(sc.x - sa.x, sc.y - sa.y).coerceAtLeast(1f)
                            val startA = arcStartAngle
                            if (startA == null) {
                                drawLine(CyanPrimary, sa, sc, strokeWidth = 2f, pathEffect = previewDash)
                            } else {
                                val endA = atan2(cursorWorld.y - anchor.y, cursorWorld.x - anchor.x) * 180.0 / PI
                                val sweep = CadGeometryEngine.normalizeAngleDeg(endA - startA).coerceAtLeast(5.0)
                                drawArc(
                                    CyanPrimary, (-startA).toFloat(), (-sweep).toFloat(), false,
                                    Offset(sa.x - rPx, sa.y - rPx), Size(rPx * 2f, rPx * 2f), style = previewStroke
                                )
                            }
                        }
                        else -> Unit
                    }
                    drawCircle(AmberSecondary, 6f, sa)
                }

                // Active polyline preview
                if (state.activeTool == CadTool.POLY && polyPoints.isNotEmpty()) {
                    val path = Path()
                    val first = worldToScreen(polyPoints.first(), centerWorld, zoomPxPerUnit)
                    path.moveTo(first.x, first.y)
                    polyPoints.drop(1).forEach {
                        val s = worldToScreen(it, centerWorld, zoomPxPerUnit)
                        path.lineTo(s.x, s.y)
                    }
                    val cur = worldToScreen(cursorWorld, centerWorld, zoomPxPerUnit)
                    path.lineTo(cur.x, cur.y)
                    drawPath(path, CyanPrimary, style = Stroke(2.6f, pathEffect = previewDash))
                    polyPoints.forEach {
                        drawCircle(AmberSecondary, 5f, worldToScreen(it, centerWorld, zoomPxPerUnit))
                    }
                }

                // OSNAP marker glyph
                activeSnap?.let { drawSnapGlyph(it, centerWorld, zoomPxPerUnit) }
            }

            // Tool hint pill top-left
            Surface(
                color = BlueprintSurface.copy(alpha = 0.88f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .border(0.5.dp, BlueprintOutline, RoundedCornerShape(8.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = state.activeTool.shortName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanPrimary
                    )
                    Text(
                        text = if (anchorPoint != null) "Tap next point" else state.activeTool.hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }

            // Quick Zoom Extents button top-right
            Surface(
                color = BlueprintSurface.copy(alpha = 0.88f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .border(0.5.dp, BlueprintOutline, CircleShape)
            ) {
                IconButton(onClick = viewModel::triggerZoomExtents) {
                    Icon(Icons.Outlined.FitScreen, contentDescription = "Zoom extents", tint = CyanPrimary, modifier = Modifier.size(20.dp))
                }
            }

            // Polyline finish bar
            androidx.compose.animation.AnimatedVisibility(
                visible = state.activeTool == CadTool.POLY && polyPoints.size >= 2,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = BlueprintSurfaceHigh,
                    tonalElevation = 6.dp,
                    modifier = Modifier.border(1.dp, CyanPrimary.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                ) {
                    Row(modifier = Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            viewModel.addEntity(CadEntity.Polyline(layerId = state.activeLayerId, points = polyPoints.toList(), closed = false))
                            polyPoints.clear(); anchorPoint = null
                        }) {
                            Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Open")
                        }
                        TextButton(onClick = {
                            viewModel.addEntity(CadEntity.Polyline(layerId = state.activeLayerId, points = polyPoints.toList(), closed = true))
                            polyPoints.clear(); anchorPoint = null
                        }) {
                            Text("Close", color = EmeraldTertiary)
                        }
                        IconButton(onClick = { polyPoints.clear(); anchorPoint = null }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cancel polyline", tint = CoralError, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Measure readout overlay
            state.measurement?.let { m ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BlueprintSurface.copy(alpha = 0.94f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp)
                        .border(1.dp, AmberSecondary.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "D = ${CadGeometryEngine.formatCoord(m.distance)} ${state.document.units.suffix}   ∠ ${CadGeometryEngine.formatCoord(m.angleDeg)}°",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = AmberSecondary
                            )
                            Text(
                                text = "ΔX = ${CadGeometryEngine.formatCoord(m.deltaX)}   ΔY = ${CadGeometryEngine.formatCoord(m.deltaY)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                        }
                        IconButton(onClick = { viewModel.setMeasurement(null) }) {
                            Icon(Icons.Outlined.Clear, contentDescription = "Clear measure", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Selected Entity Action Bar
            androidx.compose.animation.AnimatedVisibility(
                visible = selectedEntity != null && state.activeTool == CadTool.SELECT,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp, start = 10.dp, end = 10.dp)
            ) {
                selectedEntity?.let { sel ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BlueprintSurfaceHigh.copy(alpha = 0.96f),
                        modifier = Modifier.border(1.dp, CyanPrimary.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { showInspectorSheet = true }) {
                                Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Props")
                            }
                            IconButton(onClick = viewModel::rotateSelected90) {
                                Icon(Icons.Outlined.RotateRight, contentDescription = "Rotate 90 degrees", modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = viewModel::mirrorSelectedX) {
                                Icon(Icons.Outlined.Flip, contentDescription = "Mirror", modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = viewModel::duplicateSelected) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate", modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { viewModel.deleteEntity(sel.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete entity", tint = CoralError, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        // ---- Precision Coordinates & Toggle Bar ----
        HorizontalDivider(color = BlueprintOutline, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BlueprintSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "X ${CadGeometryEngine.formatCoord(cursorWorld.x)}  Y ${CadGeometryEngine.formatCoord(cursorWorld.y)}",
                style = MaterialTheme.typography.labelSmall,
                color = CyanPrimary,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            activeSnap?.let { s ->
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = AmberSecondary.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = s.type.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
            activePolarAngle?.let { ang ->
                Text(
                    text = "∠${ang.toInt()}°",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmeraldTertiary
                )
            }
            PrecisionTogglePill("PARTS", showPartsSheet, { showPartsSheet = true }, "open_parts_sheet_btn")
            PrecisionTogglePill("DIM+", state.showDimensionOverlay, viewModel::toggleDimensionOverlay, "toggle_dim_overlay_btn")
            PrecisionTogglePill("AUTO-DIM", false, viewModel::autoDimensionBounds, "auto_dim_bounds_btn")
            PrecisionTogglePill("SNAPS", state.objectSnap, { showSnapSheet = true }, "open_snap_sheet_btn")
            PrecisionTogglePill("GRID", state.showGrid, viewModel::toggleGrid, "toggle_grid_btn")
            PrecisionTogglePill("ORTHO", state.orthoMode, viewModel::toggleOrtho, "toggle_ortho_btn")
            PrecisionTogglePill(
                label = "CMD",
                active = showCommandBar,
                onClick = { showCommandBar = !showCommandBar },
                tag = "toggle_cmd_btn",
                icon = Icons.Outlined.Terminal
            )
        }

        // ---- Expandable AutoCAD-style Command Bar ----
        AnimatedVisibility(visible = showCommandBar) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BlueprintSurfaceElevated)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                state.commandFeedback?.let { fb ->
                    Text(
                        text = fb,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (fb.startsWith("ERR")) CoralError else EmeraldTertiary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = commandInput,
                        onValueChange = { commandInput = it },
                        placeholder = {
                            Text(
                                "L 0,0 100,0  |  C 50,50 20  |  HELP",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            viewModel.executeCommand(commandInput)
                            commandInput = ""
                        }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyanPrimary,
                            unfocusedBorderColor = BlueprintOutline
                        ),
                        modifier = Modifier.weight(1f).testTag("cad_command_input")
                    )
                    Surface(
                        color = CyanPrimary,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .height(48.dp)
                            .clickable {
                                viewModel.executeCommand(commandInput)
                                commandInput = ""
                            }
                            .testTag("cad_command_run_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text("RUN", style = MaterialTheme.typography.labelLarge, color = BlueprintVoid)
                        }
                    }
                }
            }
        }

        // ---- Bottom CAD Drawing Tool Dock ----
        HorizontalDivider(color = BlueprintOutline, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BlueprintSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CadTool.entries.forEach { tool ->
                val active = state.activeTool == tool
                val icon = toolIcon(tool)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) CyanPrimary.copy(alpha = 0.18f) else Color.Transparent,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(52.dp)
                        .border(
                            width = if (active) 1.dp else 0.dp,
                            color = if (active) CyanPrimary else Color.Transparent,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { viewModel.setTool(tool) }
                        .testTag("tool_${tool.name.lowercase()}")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 11.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tool.shortName,
                            tint = if (active) CyanPrimary else if (tool == CadTool.ERASE) CoralError.copy(alpha = 0.85f) else InkPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = tool.shortName,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = if (active) CyanPrimary else InkSecondary
                        )
                    }
                }
            }
        }
    }

    // ---- Modal Sheets & Dialogs ----
    if (showLayersSheet) {
        val counts = remember(state.document.entities) {
            state.document.entities.groupingBy { it.layerId }.eachCount()
        }
        LayersBottomSheet(
            layers = state.document.layers,
            activeLayerId = state.activeLayerId,
            entityCountsByLayer = counts,
            onSelectActive = { viewModel.setActiveLayer(it); showLayersSheet = false },
            onToggleVisible = viewModel::toggleLayerVisible,
            onToggleLocked = viewModel::toggleLayerLocked,
            onIsolateLayer = viewModel::isolateLayer,
            onShowAllLayers = viewModel::showAllLayers,
            onDeleteLayer = viewModel::deleteLayer,
            onUpdateLayerStyle = viewModel::updateLayerProperties,
            onAddLayer = viewModel::addCustomLayer,
            onDismiss = { showLayersSheet = false }
        )
    }

    if (showSnapSheet) {
        SnapSettingsSheet(
            snapSettings = state.snapSettings,
            gridSnap = state.gridSnap,
            gridSpacing = state.document.gridSpacing,
            showDimensionOverlay = state.showDimensionOverlay,
            onToggleGridSnap = viewModel::toggleGridSnap,
            onSetGridSpacing = viewModel::setGridSpacing,
            onToggleDimensionOverlay = viewModel::toggleDimensionOverlay,
            onUpdateSnapSettings = viewModel::updateSnapSettings,
            onDismiss = { showSnapSheet = false }
        )
    }

    if (showInspectorSheet && selectedEntity != null) {
        EntityInspectorSheet(
            entity = selectedEntity,
            layers = state.document.layers,
            units = state.document.units,
            onUpdate = { viewModel.updateEntity(it) },
            onDelete = { viewModel.deleteEntity(selectedEntity.id) },
            onDismiss = { showInspectorSheet = false }
        )
    }

    if (showPartsSheet) {
        StandardPartsInsertSheet(
            defaultInsertCenter = centerWorld,
            onInsertPart = { part, scale, rot, pos ->
                viewModel.insertStandardPart(part, scale, rot, pos)
            },
            onDismiss = { showPartsSheet = false }
        )
    }

    if (showExportSheet) {
        ExportAndCncSheet(
            document = state.document,
            exportOptions = exportOptions,
            onUpdateExportOptions = viewModel::updateExportOptions,
            onExportDxf = onRequestExportDxf,
            onExportSvg = onRequestExportSvg,
            onShareDxf = onRequestShareDxf,
            onShareSvg = onRequestShareSvg,
            onSendToCnc = { safeZ, depth, pass, feed, rpm ->
                viewModel.sendCurrentCadToCnc(safeZ, depth, pass, feed, rpm)
            },
            onDismiss = { showExportSheet = false }
        )
    }

    if (showRenameDialog) {
        TextInputDialog(
            title = "Rename Drawing",
            label = "Drawing Title",
            initialValue = state.document.name,
            onConfirm = viewModel::renameCurrentDrawing,
            onDismiss = { showRenameDialog = false }
        )
    }

    if (showGridDialog) {
        TextInputDialog(
            title = "Grid Spacing",
            label = "Spacing (${state.document.units.suffix})",
            initialValue = state.document.gridSpacing.toString(),
            onConfirm = { it.toDoubleOrNull()?.let(viewModel::setGridSpacing) },
            onDismiss = { showGridDialog = false }
        )
    }

    pendingTextPos?.let { pos ->
        TextInputDialog(
            title = "Place Annotation Text",
            label = "Label",
            initialValue = "",
            confirmText = "Place",
            onConfirm = { txt ->
                viewModel.addEntity(
                    CadEntity.TextLabel(layerId = DefaultLayers.TEXT, position = pos, text = txt, heightMm = 5.0)
                )
            },
            onDismiss = { pendingTextPos = null }
        )
    }
}

@Composable
private fun PrecisionTogglePill(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
    icon: ImageVector? = null
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (active) CyanPrimary.copy(alpha = 0.2f) else BlueprintSurfaceElevated,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(
                width = 0.8.dp,
                color = if (active) CyanPrimary else BlueprintOutline,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (active) CyanPrimary else InkSecondary, modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (active) CyanPrimary else InkSecondary
            )
        }
    }
}

private fun toolIcon(tool: CadTool): ImageVector = when (tool) {
    CadTool.SELECT -> Icons.Outlined.NearMe
    CadTool.PAN -> Icons.Outlined.OpenWith
    CadTool.LINE -> Icons.Outlined.Timeline
    CadTool.RECT -> Icons.Outlined.CropSquare
    CadTool.CIRCLE -> Icons.Outlined.RadioButtonUnchecked
    CadTool.ARC -> Icons.Outlined.Gesture
    CadTool.POLY -> Icons.Outlined.Polyline
    CadTool.DIM -> Icons.Outlined.LinearScale
    CadTool.TEXT -> Icons.Outlined.TextFields
    CadTool.MEASURE -> Icons.Outlined.Straighten
    CadTool.ERASE -> Icons.Outlined.DeleteOutline
}
