package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.cad.CadEntity
import com.example.cad.CadGeometryEngine
import com.example.cad.CadLayer
import com.example.cad.CadPoint
import com.example.cad.LineStyle
import com.example.cad.UnitSystem
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.BlueprintSurfaceHigh
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayersBottomSheet(
    layers: List<CadLayer>,
    activeLayerId: String,
    entityCountsByLayer: Map<String, Int> = emptyMap(),
    onSelectActive: (String) -> Unit,
    onToggleVisible: (String) -> Unit,
    onToggleLocked: (String) -> Unit,
    onIsolateLayer: (String) -> Unit = {},
    onShowAllLayers: () -> Unit = {},
    onDeleteLayer: (String) -> Unit = {},
    onUpdateLayerStyle: (layerId: String, lineWidthMm: Float, style: LineStyle) -> Unit = { _, _, _ -> },
    onAddLayer: (name: String, colorArgb: Long, style: LineStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val presetColors = listOf(0xFFE6EDF3, 0xFF38BDF8, 0xFF34D399, 0xFFF59E0B, 0xFFFB7185, 0xFFA78BFA, 0xFFA3E635)
    var pickedColor by remember { mutableStateOf(presetColors[1]) }
    var pickedStyle by remember { mutableStateOf(LineStyle.SOLID) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Layer Manager", style = MaterialTheme.typography.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = onShowAllLayers) {
                        Text("Show All", color = EmeraldTertiary)
                    }
                    TextButton(
                        onClick = { showCreate = !showCreate },
                        modifier = Modifier.testTag("toggle_add_layer_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showCreate) "Close" else "New")
                    }
                }
            }

            if (showCreate) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BlueprintSurfaceHigh,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("Layer Name") },
                            placeholder = { Text("e.g. CUTOUTS") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            presetColors.forEach { argb ->
                                val selected = pickedColor == argb
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else BlueprintOutline, CircleShape)
                                        .clickable { pickedColor = argb }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LineStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = pickedStyle == style,
                                    onClick = { pickedStyle = style },
                                    label = { Text(style.label) }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (newName.isNotBlank()) {
                                    onAddLayer(newName, pickedColor, pickedStyle)
                                    newName = ""
                                    showCreate = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Create Layer")
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(layers, key = { it.id }) { layer ->
                    val isActive = layer.id == activeLayerId
                    val count = entityCountsByLayer[layer.id] ?: 0
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActive) CyanPrimary.copy(alpha = 0.14f) else BlueprintSurfaceHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isActive) 1.5.dp else 0.5.dp,
                                color = if (isActive) CyanPrimary else BlueprintOutline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectActive(layer.id) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(layer.color)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = layer.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isActive) CyanPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$count obj · ${layer.style.label} · ${layer.lineWidthMm}mm${if (isActive) " · ACTIVE" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkSecondary
                                    )
                                }
                                IconButton(onClick = { onToggleVisible(layer.id) }) {
                                    Icon(
                                        imageVector = if (layer.visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                        contentDescription = "Toggle layer visibility",
                                        tint = if (layer.visible) CyanPrimary else InkSecondary
                                    )
                                }
                                IconButton(onClick = { onToggleLocked(layer.id) }) {
                                    Icon(
                                        imageVector = if (layer.locked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                                        contentDescription = "Toggle layer lock",
                                        tint = if (layer.locked) AmberSecondary else InkSecondary
                                    )
                                }
                            }
                            if (isActive) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LineStyle.entries.forEach { st ->
                                        FilterChip(
                                            selected = layer.style == st,
                                            onClick = { onUpdateLayerStyle(layer.id, layer.lineWidthMm, st) },
                                            label = { Text(st.label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { onIsolateLayer(layer.id) }) {
                                        Text("Solo", style = MaterialTheme.typography.labelSmall, color = AmberSecondary)
                                    }
                                    if (layer.id != "0") {
                                        TextButton(onClick = { onDeleteLayer(layer.id) }) {
                                            Text("Del", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnapSettingsSheet(
    snapSettings: com.example.cad.SnapSettings,
    gridSnap: Boolean,
    gridSpacing: Double,
    showDimensionOverlay: Boolean,
    onToggleGridSnap: () -> Unit,
    onSetGridSpacing: (Double) -> Unit,
    onToggleDimensionOverlay: () -> Unit,
    onUpdateSnapSettings: ((com.example.cad.SnapSettings) -> com.example.cad.SnapSettings) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Snapping & Precision Overlays", style = MaterialTheme.typography.titleLarge)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = gridSnap,
                    onClick = onToggleGridSnap,
                    label = { Text("Grid Snap") },
                    modifier = Modifier.weight(1f).testTag("snap_sheet_grid_btn")
                )
                FilterChip(
                    selected = showDimensionOverlay,
                    onClick = onToggleDimensionOverlay,
                    label = { Text("Dim Overlays") },
                    modifier = Modifier.weight(1f).testTag("snap_sheet_dim_overlay_btn")
                )
            }

            Text("Object Snap Modes (OSNAP)", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = snapSettings.endpoint,
                    onClick = { onUpdateSnapSettings { it.copy(endpoint = !it.endpoint) } },
                    label = { Text("□ End") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = snapSettings.midpoint,
                    onClick = { onUpdateSnapSettings { it.copy(midpoint = !it.midpoint) } },
                    label = { Text("△ Mid") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = snapSettings.center,
                    onClick = { onUpdateSnapSettings { it.copy(center = !it.center) } },
                    label = { Text("○ Cen") },
                    modifier = Modifier.weight(1f)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = snapSettings.quadrant,
                    onClick = { onUpdateSnapSettings { it.copy(quadrant = !it.quadrant) } },
                    label = { Text("◇ Quad") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = snapSettings.intersection,
                    onClick = { onUpdateSnapSettings { it.copy(intersection = !it.intersection) } },
                    label = { Text("✕ Int") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = snapSettings.perpendicular,
                    onClick = { onUpdateSnapSettings { it.copy(perpendicular = !it.perpendicular) } },
                    label = { Text("⊥ Perp") },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = BlueprintOutline)
            Text("Polar Tracking Angle Guides", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = snapSettings.polarTracking,
                    onClick = { onUpdateSnapSettings { it.copy(polarTracking = !it.polarTracking) } },
                    label = { Text("Polar") }
                )
                listOf(15.0, 30.0, 45.0, 90.0).forEach { deg ->
                    FilterChip(
                        selected = snapSettings.polarStepDeg == deg,
                        onClick = { onUpdateSnapSettings { it.copy(polarStepDeg = deg, polarTracking = true) } },
                        label = { Text("${deg.toInt()}°") }
                    )
                }
            }

            HorizontalDivider(color = BlueprintOutline)
            Text("Grid Spacing", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1.0, 2.0, 5.0, 10.0, 25.0).forEach { sp ->
                    FilterChip(
                        selected = gridSpacing == sp,
                        onClick = { onSetGridSpacing(sp) },
                        label = { Text("${sp.toInt()}") }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntityInspectorSheet(
    entity: CadEntity,
    layers: List<CadLayer>,
    units: UnitSystem,
    onUpdate: (CadEntity) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var layerId by remember(entity) { mutableStateOf(entity.layerId) }
    var v1 by remember(entity) {
        mutableStateOf(
            when (entity) {
                is CadEntity.Line -> entity.start.x.toString()
                is CadEntity.Rectangle -> entity.minX.toString()
                is CadEntity.Circle -> entity.center.x.toString()
                is CadEntity.Arc -> entity.center.x.toString()
                is CadEntity.Dimension -> entity.p1.x.toString()
                is CadEntity.TextLabel -> entity.position.x.toString()
                is CadEntity.Polyline -> ""
            }
        )
    }
    var v2 by remember(entity) {
        mutableStateOf(
            when (entity) {
                is CadEntity.Line -> entity.start.y.toString()
                is CadEntity.Rectangle -> entity.minY.toString()
                is CadEntity.Circle -> entity.center.y.toString()
                is CadEntity.Arc -> entity.center.y.toString()
                is CadEntity.Dimension -> entity.p1.y.toString()
                is CadEntity.TextLabel -> entity.position.y.toString()
                is CadEntity.Polyline -> ""
            }
        )
    }
    var v3 by remember(entity) {
        mutableStateOf(
            when (entity) {
                is CadEntity.Line -> entity.end.x.toString()
                is CadEntity.Rectangle -> entity.width.toString()
                is CadEntity.Circle -> entity.radius.toString()
                is CadEntity.Arc -> entity.radius.toString()
                is CadEntity.Dimension -> entity.p2.x.toString()
                is CadEntity.TextLabel -> entity.heightMm.toString()
                is CadEntity.Polyline -> ""
            }
        )
    }
    var v4 by remember(entity) {
        mutableStateOf(
            when (entity) {
                is CadEntity.Line -> entity.end.y.toString()
                is CadEntity.Rectangle -> entity.height.toString()
                is CadEntity.Arc -> entity.sweepAngleDeg.toString()
                is CadEntity.Dimension -> entity.p2.y.toString()
                is CadEntity.TextLabel -> entity.text
                else -> ""
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Entity Properties", style = MaterialTheme.typography.titleLarge)
            Text(
                text = CadGeometryEngine.entitySummary(entity, units),
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = CyanPrimary
            )

            // Numeric fields based on entity type
            if (entity !is CadEntity.Polyline) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = v1, onValueChange = { v1 = it },
                        label = { Text(if (entity is CadEntity.Circle || entity is CadEntity.Arc) "Center X" else "X1") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = v2, onValueChange = { v2 = it },
                        label = { Text(if (entity is CadEntity.Circle || entity is CadEntity.Arc) "Center Y" else "Y1") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = v3, onValueChange = { v3 = it },
                        label = {
                            Text(
                                when (entity) {
                                    is CadEntity.Rectangle -> "Width (${units.suffix})"
                                    is CadEntity.Circle, is CadEntity.Arc -> "Radius (${units.suffix})"
                                    is CadEntity.TextLabel -> "Height (${units.suffix})"
                                    else -> "X2"
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    if (entity !is CadEntity.Circle) {
                        OutlinedTextField(
                            value = v4, onValueChange = { v4 = it },
                            label = {
                                Text(
                                    when (entity) {
                                        is CadEntity.Rectangle -> "Height (${units.suffix})"
                                        is CadEntity.Arc -> "Sweep (°)"
                                        is CadEntity.TextLabel -> "Label Text"
                                        else -> "Y2"
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (entity is CadEntity.TextLabel) KeyboardType.Text else KeyboardType.Decimal
                            ),
                            singleLine = true, modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Text("Layer", style = MaterialTheme.typography.labelLarge, color = InkSecondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                layers.take(4).forEach { l ->
                    FilterChip(
                        selected = layerId == l.id,
                        onClick = { layerId = l.id },
                        label = { Text(l.id, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        onDelete()
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Delete")
                }
                Button(
                    onClick = {
                        val a = v1.toDoubleOrNull()
                        val b = v2.toDoubleOrNull()
                        val c = v3.toDoubleOrNull()
                        val d = v4.toDoubleOrNull()
                        val updated = when (entity) {
                            is CadEntity.Line -> entity.copy(
                                layerId = layerId,
                                start = CadPoint(a ?: entity.start.x, b ?: entity.start.y),
                                end = CadPoint(c ?: entity.end.x, d ?: entity.end.y)
                            )
                            is CadEntity.Rectangle -> {
                                val x = a ?: entity.minX
                                val y = b ?: entity.minY
                                val w = (c ?: entity.width).coerceAtLeast(0.5)
                                val h = (d ?: entity.height).coerceAtLeast(0.5)
                                entity.copy(layerId = layerId, p1 = CadPoint(x, y), p2 = CadPoint(x + w, y + h))
                            }
                            is CadEntity.Circle -> entity.copy(
                                layerId = layerId,
                                center = CadPoint(a ?: entity.center.x, b ?: entity.center.y),
                                radius = (c ?: entity.radius).coerceAtLeast(0.2)
                            )
                            is CadEntity.Arc -> entity.copy(
                                layerId = layerId,
                                center = CadPoint(a ?: entity.center.x, b ?: entity.center.y),
                                radius = (c ?: entity.radius).coerceAtLeast(0.2),
                                sweepAngleDeg = d ?: entity.sweepAngleDeg
                            )
                            is CadEntity.Dimension -> entity.copy(
                                layerId = layerId,
                                p1 = CadPoint(a ?: entity.p1.x, b ?: entity.p1.y),
                                p2 = CadPoint(c ?: entity.p2.x, d ?: entity.p2.y)
                            )
                            is CadEntity.TextLabel -> entity.copy(
                                layerId = layerId,
                                position = CadPoint(a ?: entity.position.x, b ?: entity.position.y),
                                heightMm = (c ?: entity.heightMm).coerceAtLeast(1.0),
                                text = v4.ifBlank { entity.text }
                            )
                            is CadEntity.Polyline -> entity.copy(layerId = layerId)
                        }
                        onUpdate(updated)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Apply")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportAndCncSheet(
    document: com.example.cad.CadDocument,
    exportOptions: com.example.cad.VectorExportOptions = com.example.cad.VectorExportOptions(),
    onUpdateExportOptions: ((com.example.cad.VectorExportOptions) -> com.example.cad.VectorExportOptions) -> Unit = {},
    onExportDxf: () -> Unit,
    onExportSvg: () -> Unit,
    onShareDxf: () -> Unit,
    onShareSvg: () -> Unit = {},
    onSendToCnc: (safeZ: Double, totalDepth: Double, passDepth: Double, feed: Double, rpm: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var safeZ by remember { mutableStateOf("5") }
    var depth by remember { mutableStateOf("3") }
    var stepDown by remember { mutableStateOf("1.5") }
    var feed by remember { mutableStateOf("650") }
    var rpm by remember { mutableStateOf("14000") }

    val filteredDoc = remember(document, exportOptions) {
        com.example.cad.VectorExportModule.filterDocument(document, exportOptions)
    }
    val dxfSize = remember(filteredDoc) {
        com.example.cad.VectorExportModule.formatByteSize(
            com.example.cad.VectorExportModule.buildDxf(document, exportOptions)
        )
    }
    val svgSize = remember(filteredDoc, exportOptions.svgLightBackground) {
        com.example.cad.VectorExportModule.formatByteSize(
            com.example.cad.VectorExportModule.buildSvg(document, exportOptions)
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("DXF / SVG Export & CNC", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "${document.name} · ${filteredDoc.entities.size}/${document.entities.size} entities · DXF $dxfSize · SVG $svgSize",
                style = MaterialTheme.typography.labelSmall,
                color = CyanPrimary
            )

            // Export Content Filters
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = exportOptions.includeDimensions,
                    onClick = { onUpdateExportOptions { it.copy(includeDimensions = !it.includeDimensions) } },
                    label = { Text("Dims") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = exportOptions.includeTextLabels,
                    onClick = { onUpdateExportOptions { it.copy(includeTextLabels = !it.includeTextLabels) } },
                    label = { Text("Text") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = exportOptions.includeHiddenAndCenter,
                    onClick = { onUpdateExportOptions { it.copy(includeHiddenAndCenter = !it.includeHiddenAndCenter) } },
                    label = { Text("CL/Hid") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = exportOptions.svgLightBackground,
                    onClick = { onUpdateExportOptions { it.copy(svgLightBackground = !it.svgLightBackground) } },
                    label = { Text("Paper") },
                    modifier = Modifier.weight(1f)
                )
            }

            // Save to device (SAF zero-permission)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onExportDxf(); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = BlueprintVoid),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_dxf_btn")
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Save .DXF")
                }
                Button(
                    onClick = { onExportSvg(); onDismiss() },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberSecondary, contentColor = BlueprintVoid),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("export_svg_btn")
                ) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Save .SVG")
                }
            }

            // Share directly via FileProvider
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onShareDxf(); onDismiss() },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("share_dxf_btn")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Share DXF")
                }
                OutlinedButton(
                    onClick = { onShareSvg(); onDismiss() },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("share_svg_btn")
                ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Share SVG")
                }
            }

            HorizontalDivider(color = BlueprintOutline)

            Text("Generate CNC G-Code from Drawing", style = MaterialTheme.typography.titleMedium, color = EmeraldTertiary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = depth, onValueChange = { depth = it }, label = { Text("Depth (mm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stepDown, onValueChange = { stepDown = it }, label = { Text("Pass (mm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = safeZ, onValueChange = { safeZ = it }, label = { Text("Safe Z") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = feed, onValueChange = { feed = it }, label = { Text("Feed (mm/min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rpm, onValueChange = { rpm = it }, label = { Text("Spindle RPM") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }

            Button(
                onClick = {
                    onSendToCnc(
                        safeZ.toDoubleOrNull() ?: 5.0,
                        depth.toDoubleOrNull() ?: 3.0,
                        stepDown.toDoubleOrNull() ?: 1.5,
                        feed.toDoubleOrNull() ?: 650.0,
                        rpm.toIntOrNull() ?: 14000
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary, contentColor = BlueprintVoid),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("convert_to_cnc_btn")
            ) {
                Icon(Icons.Outlined.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Convert & Open in CNC Studio")
            }
        }
    }
}

@Composable
fun TextInputDialog(
    title: String,
    label: String,
    initialValue: String,
    confirmText: String = "Apply",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = {
                if (text.isNotBlank()) onConfirm(text.trim())
                onDismiss()
            }) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
