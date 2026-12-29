package com.example.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cad.CadPoint
import com.example.cad.CanvasTheme
import com.example.diagrams.DiagramCategory
import com.example.diagrams.DiagramTemplate
import com.example.diagrams.DiagramTemplates
import com.example.diagrams.PartCategory
import com.example.diagrams.StandardPart
import com.example.diagrams.StandardPartsLibrary
import com.example.ui.components.CadThumbnailCanvas
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.InkSecondary

@Composable
fun DiagramsScreen(
    onOpenInCad: (DiagramTemplate) -> Unit,
    onOpenInCnc: (DiagramTemplate) -> Unit,
    onInsertPart: (part: StandardPart, scale: Double, rotationDeg: Double, insertAt: CadPoint) -> Unit,
    modifier: Modifier = Modifier
) {
    var showStandardParts by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(DiagramCategory.ALL) }
    var selectedPartCategory by remember { mutableStateOf(PartCategory.ALL) }
    var insertModalPart by remember { mutableStateOf<StandardPart?>(null) }

    val filteredDiagrams = remember(selectedCategory) {
        if (selectedCategory == DiagramCategory.ALL) DiagramTemplates.all
        else DiagramTemplates.all.filter { it.category == selectedCategory }
    }
    val filteredParts = remember(selectedPartCategory) {
        if (selectedPartCategory == PartCategory.ALL) StandardPartsLibrary.all
        else StandardPartsLibrary.all.filter { it.category == selectedPartCategory }
    }

    Column(modifier = modifier.fillMaxSize().background(BlueprintVoid)) {
        Surface(color = BlueprintSurface, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Diagrams & Standard Parts", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Blueprints, schematics & ISO parts (gears, bearings, fasteners, profiles)",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showStandardParts,
                        onClick = { showStandardParts = false },
                        label = { Text("Blueprints (${DiagramTemplates.all.size})") },
                        modifier = Modifier.testTag("tab_blueprints")
                    )
                    FilterChip(
                        selected = showStandardParts,
                        onClick = { showStandardParts = true },
                        label = { Text("Standard Parts (${StandardPartsLibrary.all.size})") },
                        modifier = Modifier.testTag("tab_standard_parts")
                    )
                }
            }
        }

        if (!showStandardParts) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BlueprintSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DiagramCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("diag_cat_${cat.name.lowercase()}")
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 170.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredDiagrams, key = { it.id }) { template ->
                    val previewDoc = remember(template.id) { template.buildDocument() }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BlueprintSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, BlueprintOutline, RoundedCornerShape(14.dp))
                            .clickable { onOpenInCad(template) }
                            .testTag("template_${template.id}")
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(126.dp)
                                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                            ) {
                                CadThumbnailCanvas(document = previewDoc, theme = CanvasTheme.MIDNIGHT_BLUE)
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = BlueprintVoid.copy(alpha = 0.85f),
                                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                                ) {
                                    Text(
                                        text = template.category.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (template.supportsCnc) CyanPrimary else AmberSecondary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(template.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(template.subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Row(modifier = Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { onOpenInCad(template) },
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = BlueprintVoid),
                                        modifier = Modifier.weight(1f).height(48.dp)
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit", style = MaterialTheme.typography.labelMedium)
                                    }
                                    if (template.supportsCnc) {
                                        OutlinedButton(
                                            onClick = { onOpenInCnc(template) },
                                            contentPadding = PaddingValues(horizontal = 8.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Outlined.Code, contentDescription = "Open in CNC", tint = EmeraldTertiary, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BlueprintSurface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PartCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedPartCategory == cat,
                        onClick = { selectedPartCategory = cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("part_cat_${cat.name.lowercase()}")
                    )
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 166.dp),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredParts, key = { it.id }) { part ->
                    val doc = remember(part.id) { part.buildPreviewDocument() }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BlueprintSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, BlueprintOutline, RoundedCornerShape(14.dp))
                            .clickable { insertModalPart = part }
                            .testTag("std_part_${part.id}")
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(112.dp)
                                    .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
                            ) {
                                CadThumbnailCanvas(document = doc, theme = CanvasTheme.BLUEPRINT_DARK)
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = BlueprintVoid.copy(alpha = 0.85f),
                                    modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                                ) {
                                    Text(
                                        text = part.category.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberSecondary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(part.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(part.spec, style = MaterialTheme.typography.bodySmall, color = InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Button(
                                    onClick = { insertModalPart = part },
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary, contentColor = BlueprintVoid),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Outlined.AddCircleOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Insert & Scale", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    insertModalPart?.let { part ->
        StandardPartsInsertSheet(
            defaultInsertCenter = CadPoint(0.0, 0.0),
            initialPart = part,
            onInsertPart = onInsertPart,
            onDismiss = { insertModalPart = null }
        )
    }
}
