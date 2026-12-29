package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.cad.CadSerializer
import com.example.cad.CanvasTheme
import com.example.cad.DxfCodec
import com.example.cnc.GCodeParser
import com.example.data.ProjectEntity
import com.example.ui.components.CadThumbnailCanvas
import com.example.ui.components.CncToolpathCanvas
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.BlueprintOutline
import com.example.ui.theme.BlueprintSurface
import com.example.ui.theme.BlueprintSurfaceElevated
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.InkSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FilesScreen(
    projects: List<ProjectEntity>,
    onOpenProject: (ProjectEntity) -> Unit,
    onNewBlankDrawing: () -> Unit,
    onImportFile: () -> Unit,
    onRenameProject: (Long, String) -> Unit,
    onDuplicateProject: (Long) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onShareProject: (fileName: String, content: String, mime: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf("ALL") }
    var renameTarget by remember { mutableStateOf<ProjectEntity?>(null) }

    val filtered = remember(projects, filter) {
        when (filter) {
            "CAD" -> projects.filter { it.projectType == "CAD" }
            "CNC" -> projects.filter { it.projectType == "CNC" }
            else -> projects
        }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    Column(modifier = modifier.fillMaxSize().background(BlueprintVoid)) {
        Surface(color = BlueprintSurface, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Files & Viewer", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Open local DXF, NC, G-code & SVG files or manage saved projects",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onImportFile,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = BlueprintVoid),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("import_file_btn")
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open DXF / NC")
                    }
                    OutlinedButton(
                        onClick = onNewBlankDrawing,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("new_blank_btn")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("New CAD")
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BlueprintSurface)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("ALL" to "All (${projects.size})", "CAD" to "2D CAD", "CNC" to "CNC / G-Code").forEach { (key, label) ->
                FilterChip(
                    selected = filter == key,
                    onClick = { filter = key },
                    label = { Text(label) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Description, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(48.dp))
                    Text("No saved files yet", style = MaterialTheme.typography.titleMedium)
                    Text("Create a new CAD drawing or import a DXF / G-code file.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.id }) { project ->
                    var menuOpen by remember { mutableStateOf(false) }
                    val isCnc = project.projectType == "CNC"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = BlueprintSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.8.dp, BlueprintOutline, RoundedCornerShape(14.dp))
                            .clickable { onOpenProject(project) }
                            .testTag("project_row_${project.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Live CAD/CNC miniature preview
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .border(0.6.dp, BlueprintOutline, RoundedCornerShape(10.dp))
                            ) {
                                if (isCnc) {
                                    val parsed = remember(project.payload) { GCodeParser.parse(project.payload) }
                                    CncToolpathCanvas(parsed = parsed, progress = 1f, isIsoView = false)
                                } else {
                                    val doc = remember(project.payload) { CadSerializer.fromJson(project.payload, project.title) }
                                    CadThumbnailCanvas(document = doc, theme = CanvasTheme.BLUEPRINT_DARK)
                                }
                            }

                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        color = (if (isCnc) EmeraldTertiary else CyanPrimary).copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(5.dp)
                                    ) {
                                        Text(
                                            text = project.projectType,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isCnc) EmeraldTertiary else CyanPrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = project.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (isCnc) "${project.itemCount} G-code lines" else "${project.itemCount} CAD entities",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary
                                )
                                Text(
                                    text = "Updated ${dateFormatter.format(Date(project.updatedAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AmberSecondary.copy(alpha = 0.8f)
                                )
                            }

                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = "File options")
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Rename") },
                                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, contentDescription = null) },
                                        onClick = { menuOpen = false; renameTarget = project }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Duplicate") },
                                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                                        onClick = { menuOpen = false; onDuplicateProject(project.id) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isCnc) "Share .nc" else "Share .dxf") },
                                        leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                                        onClick = {
                                            menuOpen = false
                                            if (isCnc) {
                                                onShareProject(project.title, project.payload, "text/plain")
                                            } else {
                                                val doc = CadSerializer.fromJson(project.payload, project.title)
                                                onShareProject("${project.title}.dxf", DxfCodec.exportDxf(doc), "application/dxf")
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete") },
                                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = CoralError) },
                                        onClick = { menuOpen = false; onDeleteProject(project.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        TextInputDialog(
            title = "Rename File",
            label = "File Name",
            initialValue = target.title,
            onConfirm = { onRenameProject(target.id, it) },
            onDismiss = { renameTarget = null }
        )
    }
}
