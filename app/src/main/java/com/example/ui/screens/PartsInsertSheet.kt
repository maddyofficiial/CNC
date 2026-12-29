package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cad.CadGeometryEngine
import com.example.cad.CadPoint
import com.example.cad.CanvasTheme
import com.example.diagrams.PartCategory
import com.example.diagrams.StandardPart
import com.example.diagrams.StandardPartsLibrary
import com.example.ui.components.CadThumbnailCanvas
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.BlueprintSurfaceHigh
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StandardPartsInsertSheet(
    defaultInsertCenter: CadPoint,
    initialPart: StandardPart? = null,
    onInsertPart: (part: StandardPart, scale: Double, rotationDeg: Double, insertAt: CadPoint) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PartCategory.ALL) }
    var pickedPart by remember { mutableStateOf(initialPart) }
    var scale by remember { mutableFloatStateOf(1.0f) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var posX by remember { mutableStateOf(String.format(Locale.US, "%.0f", defaultInsertCenter.x)) }
    var posY by remember { mutableStateOf(String.format(Locale.US, "%.0f", defaultInsertCenter.y)) }

    val filtered = remember(selectedCategory, query) {
        StandardPartsLibrary.all.filter { part ->
            val catOk = selectedCategory == PartCategory.ALL || part.category == selectedCategory
            val qOk = query.isBlank() ||
                part.name.contains(query, ignoreCase = true) ||
                part.spec.contains(query, ignoreCase = true)
            catOk && qOk
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Standard Parts Library", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search gears, 6204, M10, IPE...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("parts_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PartCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            // Live Scale / Rotate / Position Insert Bar when a part is selected
            AnimatedVisibility(visible = pickedPart != null) {
                pickedPart?.let { part ->
                    val baseDoc = remember(part.id) { part.buildPreviewDocument() }
                    val baseBounds = remember(part.id) { CadGeometryEngine.computeBounds(baseDoc.entities) }
                    val scaledW = (baseBounds?.width ?: 40.0) * scale
                    val scaledH = (baseBounds?.height ?: 40.0) * scale
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BlueprintSurfaceHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CyanPrimary.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .border(0.6.dp, BlueprintOutline, RoundedCornerShape(8.dp))
                                ) {
                                    CadThumbnailCanvas(document = baseDoc, theme = CanvasTheme.MIDNIGHT_BLUE)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(part.name, style = MaterialTheme.typography.titleSmall, color = CyanPrimary)
                                    Text(part.spec, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    Text(
                                        text = "Size: ${CadGeometryEngine.formatCoord(scaledW)} × ${CadGeometryEngine.formatCoord(scaledH)} mm",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = EmeraldTertiary
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "SCALE ${String.format(Locale.US, "%.2f×", scale)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberSecondary,
                                    modifier = Modifier.width(82.dp)
                                )
                                Slider(
                                    value = scale,
                                    onValueChange = { scale = it },
                                    valueRange = 0.25f..4.0f,
                                    colors = SliderDefaults.colors(thumbColor = AmberSecondary, activeTrackColor = AmberSecondary),
                                    modifier = Modifier.weight(1f).height(24.dp).testTag("part_scale_slider")
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf(0.5f, 1.0f, 1.5f, 2.0f, 3.0f).forEach { preset ->
                                    FilterChip(
                                        selected = kotlin.math.abs(scale - preset) < 0.05f,
                                        onClick = { scale = preset },
                                        label = { Text("${preset}×") }
                                    )
                                }
                                listOf(0f, 45f, 90f, 180f).forEach { deg ->
                                    FilterChip(
                                        selected = rotationDeg == deg,
                                        onClick = { rotationDeg = deg },
                                        label = { Text("${deg.toInt()}°") }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = posX, onValueChange = { posX = it }, label = { Text("Insert X") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true, modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = posY, onValueChange = { posY = it }, label = { Text("Insert Y") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true, modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val ix = posX.toDoubleOrNull() ?: defaultInsertCenter.x
                                        val iy = posY.toDoubleOrNull() ?: defaultInsertCenter.y
                                        onInsertPart(part, scale.toDouble(), rotationDeg.toDouble(), CadPoint(ix, iy))
                                        onDismiss()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = BlueprintVoid),
                                    modifier = Modifier.height(52.dp).testTag("confirm_insert_part_btn")
                                ) {
                                    Icon(Icons.Outlined.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Insert")
                                }
                            }
                        }
                    }
                }
            }

            // Grid of Parts
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 148.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 310.dp)
            ) {
                items(filtered, key = { it.id }) { part ->
                    val doc = remember(part.id) { part.buildPreviewDocument() }
                    val selected = pickedPart?.id == part.id
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CyanPrimary.copy(alpha = 0.14f) else BlueprintSurfaceHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (selected) 1.5.dp else 0.7.dp,
                                color = if (selected) CyanPrimary else BlueprintOutline,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { pickedPart = part }
                            .testTag("pick_part_${part.id}")
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            ) {
                                CadThumbnailCanvas(document = doc, theme = CanvasTheme.BLUEPRINT_DARK)
                            }
                            Text(part.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(part.spec, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
