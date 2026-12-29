package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.VerticalSplit
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cnc.CncGenerators
import com.example.cnc.DiagnosticSeverity
import com.example.cnc.GCodeParser
import com.example.cnc.GCodeSyntaxVisualTransformation
import com.example.ui.CncUiState
import com.example.ui.DraftForgeViewModel
import com.example.ui.components.CncToolpathCanvas
import com.example.ui.components.computeToolheadAt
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
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

private enum class CncSubMode(val label: String) {
    SPLIT("Workspace"),
    SIMULATE("Simulate"),
    EDITOR("Code"),
    WIZARD("Generators"),
    FEEDS("Feeds/RPM")
}

@Composable
fun CncStudioScreen(
    state: CncUiState,
    viewModel: DraftForgeViewModel,
    onRequestExportNc: () -> Unit,
    onRequestShareNc: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(CncSubMode.SPLIT) }
    var showDiagnostics by remember { mutableStateOf(false) }

    // Smooth animation loop driven by BOTH simSpeed AND real-time Feed Rate Override (%)
    LaunchedEffect(state.isPlaying, state.simSpeed, state.feedOverridePct, state.parsed.segments.size) {
        if (!state.isPlaying) return@LaunchedEffect
        var lastNs = withFrameNanos { it }
        while (state.isPlaying) {
            val nowNs = withFrameNanos { it }
            val dtSec = ((nowNs - lastNs) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.1f)
            lastNs = nowNs
            val effectiveSpeed = state.simSpeed * (state.feedOverridePct / 100f)
            val durationSec = 10f / effectiveSpeed.coerceAtLeast(0.1f)
            val next = state.simProgress + (dtSec / durationSec)
            if (next >= 1f) {
                viewModel.setCncProgress(1f)
                viewModel.setCncPlaying(false)
                break
            } else {
                viewModel.setCncProgress(next)
            }
        }
    }

    val errorCount = state.parsed.errorCount
    val warnCount = state.parsed.warningCount

    Column(modifier = modifier.fillMaxSize().background(BlueprintVoid)) {
        // ---- Top CNC Header with Live Syntax Status Badge ----
        Surface(color = BlueprintSurface, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${state.parsed.segments.size} moves · ${if (state.parsed.unitsMetric) "G21" else "G20"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                        val badgeColor = when {
                            errorCount > 0 -> CoralError
                            warnCount > 0 -> AmberSecondary
                            else -> EmeraldTertiary
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = badgeColor.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clickable { showDiagnostics = !showDiagnostics }
                                .testTag("cnc_diagnostics_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        errorCount > 0 -> Icons.Outlined.ErrorOutline
                                        warnCount > 0 -> Icons.Outlined.WarningAmber
                                        else -> Icons.Outlined.CheckCircle
                                    },
                                    contentDescription = "Syntax status",
                                    tint = badgeColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = when {
                                        errorCount > 0 -> "$errorCount ERR · $warnCount W"
                                        warnCount > 0 -> "$warnCount WARN"
                                        else -> "OK"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = viewModel::saveCurrentCncProject, modifier = Modifier.testTag("cnc_save_btn")) {
                    Icon(Icons.Outlined.Save, contentDescription = "Save G-code program", tint = CyanPrimary, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onRequestExportNc, modifier = Modifier.testTag("cnc_export_btn")) {
                    Icon(Icons.Outlined.FileDownload, contentDescription = "Export .nc file", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onRequestShareNc, modifier = Modifier.testTag("cnc_share_btn")) {
                    Icon(Icons.Outlined.Share, contentDescription = "Share G-code", modifier = Modifier.size(19.dp))
                }
            }
        }

        // ---- Expandable Syntax Diagnostic Drawer ----
        AnimatedVisibility(visible = showDiagnostics && state.parsed.warnings.isNotEmpty()) {
            Surface(
                color = BlueprintSurfaceHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Syntax Diagnostics (${state.parsed.warnings.size})", style = MaterialTheme.typography.labelLarge, color = AmberSecondary)
                        if (state.parsed.warnings.any { it.message.contains("M30") }) {
                            TextButton(onClick = {
                                viewModel.updateCncCode("${state.gcode.trimEnd()}\nM30")
                            }) {
                                Text("Add M30", color = EmeraldTertiary)
                            }
                        }
                    }
                    state.parsed.warnings.take(5).forEach { diag ->
                        val col = if (diag.severity == DiagnosticSeverity.ERROR) CoralError else AmberSecondary
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "L${diag.lineNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = col,
                                modifier = Modifier.width(34.dp)
                            )
                            Text(
                                text = diag.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = col,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // ---- Mode Selector Strip ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BlueprintSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CncSubMode.entries.forEach { m ->
                FilterChip(
                    selected = mode == m,
                    onClick = { mode = m },
                    label = { Text(m.label) },
                    leadingIcon = {
                        val ic = when (m) {
                            CncSubMode.SPLIT -> Icons.Outlined.VerticalSplit
                            CncSubMode.SIMULATE -> Icons.Outlined.PlayArrow
                            CncSubMode.EDITOR -> Icons.Outlined.Code
                            CncSubMode.WIZARD -> Icons.Outlined.AutoFixHigh
                            CncSubMode.FEEDS -> Icons.Outlined.Speed
                        }
                        Icon(ic, contentDescription = null, modifier = Modifier.size(16.dp))
                    },
                    modifier = Modifier.testTag("cnc_mode_${m.name.lowercase()}")
                )
            }
        }
        HorizontalDivider(color = BlueprintOutline, thickness = 1.dp)

        when (mode) {
            CncSubMode.SPLIT -> CncSplitWorkspace(
                state = state,
                viewModel = viewModel,
                modifier = Modifier.weight(1f)
            )
            CncSubMode.SIMULATE -> CncSimulatePane(
                state = state,
                viewModel = viewModel,
                compact = false,
                modifier = Modifier.weight(1f)
            )
            CncSubMode.EDITOR -> CncSyntaxEditorPane(
                state = state,
                viewModel = viewModel,
                modifier = Modifier.weight(1f)
            )
            CncSubMode.WIZARD -> CncWizardPane(
                onGenerated = { title, code ->
                    viewModel.loadGeneratedGCode(title, code)
                    mode = CncSubMode.SPLIT
                },
                modifier = Modifier.weight(1f)
            )
            CncSubMode.FEEDS -> CncFeedsPane(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun CncSplitWorkspace(
    state: CncUiState,
    viewModel: DraftForgeViewModel,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        if (isWide) {
            Row(modifier = Modifier.fillMaxSize()) {
                CncSimulatePane(
                    state = state,
                    viewModel = viewModel,
                    compact = true,
                    modifier = Modifier.weight(1.1f).fillMaxHeight()
                )
                VerticalDivider(color = BlueprintOutline, thickness = 1.dp)
                CncSyntaxEditorPane(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                CncSimulatePane(
                    state = state,
                    viewModel = viewModel,
                    compact = true,
                    modifier = Modifier.weight(1.08f).fillMaxWidth()
                )
                HorizontalDivider(color = CyanPrimary.copy(alpha = 0.45f), thickness = 1.5.dp)
                CncSyntaxEditorPane(
                    state = state,
                    viewModel = viewModel,
                    modifier = Modifier.weight(0.92f).fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun CncSimulatePane(
    state: CncUiState,
    viewModel: DraftForgeViewModel,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    val head = remember(state.parsed, state.simProgress) {
        computeToolheadAt(state.parsed, state.simProgress)
    }
    val baseFeed = head.activeSegment?.feedRate ?: 0.0
    val effectiveFeed = (baseFeed * state.feedOverridePct / 100.0).toInt()
    val effectiveRpm = ((head.activeSegment?.spindleRpm ?: 0.0) * state.spindleOverridePct / 100.0).toInt()
    val adjMinutes = state.parsed.estimatedMinutes / (state.feedOverridePct / 100.0).coerceAtLeast(0.1)

    Column(modifier = modifier.fillMaxSize()) {
        // ---- Toolpath Viewport ----
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CncToolpathCanvas(
                parsed = state.parsed,
                progress = state.simProgress,
                isIsoView = state.isIsoView,
                modifier = Modifier.testTag("cnc_toolpath_canvas")
            )

            // Live DRO Coordinates & Feed/Spindle Overlay
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = BlueprintSurface.copy(alpha = 0.90f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .border(0.8.dp, BlueprintOutline, RoundedCornerShape(10.dp))
            ) {
                Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)) {
                    Text(
                        text = "X ${GCodeParser.fmt(head.position.x)}  Y ${GCodeParser.fmt(head.position.y)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = CyanPrimary
                    )
                    Text(
                        text = "Z ${GCodeParser.fmt(head.position.z)}  F $effectiveFeed  S $effectiveRpm",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (head.position.z < 0.0) CoralError else EmeraldTertiary
                    )
                }
            }

            // 2D XY / 3D ISO Toggle
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (state.isIsoView) CyanPrimary.copy(alpha = 0.22f) else BlueprintSurface.copy(alpha = 0.88f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .minimumInteractiveComponentSize()
                    .border(1.dp, if (state.isIsoView) CyanPrimary else BlueprintOutline, RoundedCornerShape(10.dp))
                    .clickable(onClick = viewModel::toggleCncIsoView)
                    .testTag("cnc_iso_toggle_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Outlined.ViewInAr, contentDescription = "Toggle 3D Isometric view", tint = CyanPrimary, modifier = Modifier.size(16.dp))
                    Text(if (state.isIsoView) "3D ISO" else "2D XY", style = MaterialTheme.typography.labelSmall, color = CyanPrimary)
                }
            }

            // Active G-code Block Overlay
            head.activeSegment?.let { seg ->
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = BlueprintSurface.copy(alpha = 0.90f),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                        .border(0.5.dp, BlueprintOutline, RoundedCornerShape(7.dp))
                ) {
                    Text(
                        text = "N${seg.lineIndex + 1}  ${seg.rawLine}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // ---- Playback & Real-Time Feed Rate Override Panel ----
        Surface(color = BlueprintSurface, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)
            ) {
                if (!compact) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot(CyanPrimary, "G01 Cut")
                        LegendDot(EmeraldTertiary, "G02/03 Arc")
                        LegendDot(AmberSecondary, "G00 Rapid")
                        Text(
                            text = "${(state.simProgress * 100).toInt()}%  ·  ${String.format(Locale.US, "%.1f min", adjMinutes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldTertiary
                        )
                    }
                }

                // Toolpath Scrubber
                Slider(
                    value = state.simProgress,
                    onValueChange = {
                        viewModel.setCncPlaying(false)
                        viewModel.setCncProgress(it)
                    },
                    colors = SliderDefaults.colors(thumbColor = CyanPrimary, activeTrackColor = CyanPrimary),
                    modifier = Modifier.fillMaxWidth().height(26.dp)
                )

                // Single-Block Stepper + Play/Pause Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = { viewModel.setCncPlaying(false); viewModel.setCncProgress(0f) },
                            modifier = Modifier.testTag("cnc_reset_btn")
                        ) {
                            Icon(Icons.Outlined.Replay, contentDescription = "Reset simulation", modifier = Modifier.size(19.dp))
                        }
                        IconButton(
                            onClick = { viewModel.stepCncBlock(-1) },
                            modifier = Modifier.testTag("cnc_step_back_btn")
                        ) {
                            Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous block", modifier = Modifier.size(22.dp))
                        }
                        Button(
                            onClick = { viewModel.setCncPlaying(!state.isPlaying) },
                            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary, contentColor = BlueprintVoid),
                            modifier = Modifier.height(48.dp).testTag("cnc_play_btn")
                        ) {
                            Icon(
                                if (state.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (state.isPlaying) "Pause" else "Run")
                        }
                        IconButton(
                            onClick = { viewModel.stepCncBlock(1) },
                            modifier = Modifier.testTag("cnc_step_fwd_btn")
                        ) {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = "Next block", modifier = Modifier.size(22.dp))
                        }
                    }

                    // Speed multiplier + Feed Override % badge
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = BlueprintSurfaceHigh,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = viewModel::cycleCncSpeed)
                                .testTag("cnc_speed_btn")
                        ) {
                            Text(
                                text = "${state.simSpeed}×",
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
                            )
                        }
                        Text(
                            text = "F ${state.feedOverridePct.toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.feedOverridePct != 100f) AmberSecondary else EmeraldTertiary
                        )
                    }
                }

                // Feed Rate Override Controller Bar (10% - 200%)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("FEED", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    OverrideChip("−10%", { viewModel.setFeedOverridePct(state.feedOverridePct - 10f) })
                    Slider(
                        value = state.feedOverridePct,
                        onValueChange = viewModel::setFeedOverridePct,
                        valueRange = 10f..200f,
                        colors = SliderDefaults.colors(thumbColor = AmberSecondary, activeTrackColor = AmberSecondary),
                        modifier = Modifier.weight(1f).height(24.dp).testTag("cnc_feed_override_slider")
                    )
                    OverrideChip("+10%", { viewModel.setFeedOverridePct(state.feedOverridePct + 10f) })
                    if (!compact) {
                        OverrideChip("100%", { viewModel.setFeedOverridePct(100f) })
                    }
                }

                if (!compact) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("SPINDLE ${state.spindleOverridePct.toInt()}%", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Slider(
                            value = state.spindleOverridePct,
                            onValueChange = viewModel::setSpindleOverridePct,
                            valueRange = 50f..150f,
                            colors = SliderDefaults.colors(thumbColor = EmeraldTertiary, activeTrackColor = EmeraldTertiary),
                            modifier = Modifier.weight(1f).height(24.dp).testTag("cnc_spindle_override_slider")
                        )
                        Text(
                            text = "Cut ${GCodeParser.fmt(state.parsed.cutDistance)}mm",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverrideChip(label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = BlueprintSurfaceHigh,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(0.6.dp, BlueprintOutline, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AmberSecondary,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, RoundedCornerShape(2.dp)))
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
    }
}

/**
 * Syntax-highlighted ISO G-code editor with real-time line number & error/warning gutter.
 */
@Composable
private fun CncSyntaxEditorPane(
    state: CncUiState,
    viewModel: DraftForgeViewModel,
    modifier: Modifier = Modifier
) {
    val snippets = listOf("G00 ", "G01 ", "G02 ", "G03 ", "G21 ", "G90 ", "M03 S12000", "M05", "M30", "Z-2.0 ", "F650 ")
    val diagnosticsByLine = remember(state.parsed) { state.parsed.diagnosticsByLine }
    val visualTransformation = remember(diagnosticsByLine) { GCodeSyntaxVisualTransformation(diagnosticsByLine) }
    val activeSegLine = remember(state.parsed, state.simProgress) {
        computeToolheadAt(state.parsed, state.simProgress).activeSegment?.lineIndex?.plus(1)
    }
    val vScroll = rememberScrollState()
    val lines = remember(state.gcode) { state.gcode.split('\n') }

    Column(modifier = modifier.fillMaxSize().background(BlueprintVoid)) {
        // Quick G-Code snippet insert ribbon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BlueprintSurface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            snippets.forEach { snip ->
                Surface(
                    color = BlueprintSurfaceHigh,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .border(0.6.dp, BlueprintOutline, RoundedCornerShape(6.dp))
                        .clickable { viewModel.updateCncCode("${state.gcode.trimEnd()}\n$snip") }
                ) {
                    Text(
                        text = snip.trim(),
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = BlueprintOutline, thickness = 0.8.dp)

        // Editor Body: Synchronized Line Number + Error Gutter + Syntax-Highlighted BasicTextField
        val codeTextStyle = TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontSize = 12.5.sp,
            lineHeight = 19.sp,
            color = InkPrimary
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(vScroll)
                .padding(vertical = 6.dp)
        ) {
            // Line Number & Diagnostic Gutter
            Column(
                modifier = Modifier
                    .width(46.dp)
                    .background(BlueprintSurface.copy(alpha = 0.6f))
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.End
            ) {
                lines.indices.forEach { idx ->
                    val lineNum = idx + 1
                    val diag = diagnosticsByLine[lineNum]
                    val isActive = activeSegLine == lineNum
                    val numColor = when {
                        diag?.severity == DiagnosticSeverity.ERROR -> CoralError
                        diag != null -> AmberSecondary
                        isActive -> CyanPrimary
                        else -> InkTertiary
                    }
                    Row(
                        modifier = Modifier.height(19.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (diag != null) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(
                                        if (diag.severity == DiagnosticSeverity.ERROR) CoralError else AmberSecondary,
                                        RoundedCornerShape(3.dp)
                                    )
                            )
                            Spacer(Modifier.width(3.dp))
                        } else if (isActive) {
                            Text("▸", fontSize = 10.sp, color = CyanPrimary)
                        }
                        Text(
                            text = "$lineNum",
                            style = codeTextStyle.copy(fontSize = 11.sp, color = numColor),
                            textAlign = TextAlign.End
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            BasicTextField(
                value = state.gcode,
                onValueChange = { viewModel.updateCncCode(it) },
                textStyle = codeTextStyle,
                cursorBrush = SolidColor(CyanPrimary),
                visualTransformation = visualTransformation,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp)
                    .testTag("cnc_code_editor")
            )
        }
    }
}

@Composable
private fun CncWizardPane(
    onGenerated: (title: String, gcode: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ops = listOf("Pocket", "Bolt Circle", "Facing", "Slot", "Contour")
    var selectedOp by remember { mutableIntStateOf(0) }

    var p1 by remember { mutableStateOf("80") }
    var p2 by remember { mutableStateOf("50") }
    var depth by remember { mutableStateOf("6") }
    var stepDown by remember { mutableStateOf("2") }
    var toolDia by remember { mutableStateOf("6") }
    var feed by remember { mutableStateOf("800") }
    var rpm by remember { mutableStateOf("16000") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Conversational CAM Generator", style = MaterialTheme.typography.titleLarge)
        Text("Configure machining parameters and generate ready-to-run G-code.", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)

        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ops.forEachIndexed { idx, name ->
                FilterChip(selected = selectedOp == idx, onClick = { selectedOp = idx }, label = { Text(name) })
            }
        }

        Surface(
            color = BlueprintSurfaceElevated,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().border(0.8.dp, BlueprintOutline, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = p1, onValueChange = { p1 = it },
                        label = {
                            Text(
                                when (selectedOp) {
                                    1 -> "PCD Dia (mm)"
                                    3 -> "Length (mm)"
                                    4 -> "Part Dia (mm)"
                                    else -> "Width (mm)"
                                }
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    if (selectedOp != 4) {
                        OutlinedTextField(
                            value = p2, onValueChange = { p2 = it },
                            label = {
                                Text(
                                    when (selectedOp) {
                                        1 -> "Hole Count"
                                        3 -> "Slot Width (mm)"
                                        else -> "Height (mm)"
                                    }
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true, modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = depth, onValueChange = { depth = it }, label = { Text("Total Depth") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stepDown, onValueChange = { stepDown = it }, label = { Text("Stepdown / Peck") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = toolDia, onValueChange = { toolDia = it }, label = { Text("Tool Ø (mm)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = feed, onValueChange = { feed = it }, label = { Text("Feed (mm/min)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = rpm, onValueChange = { rpm = it }, label = { Text("RPM") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val a = p1.toDoubleOrNull() ?: 80.0
                        val b = p2.toDoubleOrNull() ?: 50.0
                        val d = depth.toDoubleOrNull() ?: 6.0
                        val sd = stepDown.toDoubleOrNull() ?: 2.0
                        val td = toolDia.toDoubleOrNull() ?: 6.0
                        val f = feed.toDoubleOrNull() ?: 800.0
                        val r = rpm.toIntOrNull() ?: 16000
                        val (title, code) = when (selectedOp) {
                            0 -> "Pocket_${a.toInt()}x${b.toInt()}.nc" to CncGenerators.generateRectPocket(a, b, d, sd, td, 55.0, f, r)
                            1 -> "BoltCircle_D${a.toInt()}.nc" to CncGenerators.generateBoltCircle(a, b.toInt().coerceIn(2, 36), d, sd, 0.0, f, r)
                            2 -> "Facing_${a.toInt()}x${b.toInt()}.nc" to CncGenerators.generateFacing(a, b, d, td, f, r)
                            3 -> "Slot_${a.toInt()}x${b.toInt()}.nc" to CncGenerators.generateSlot(a, b, d, sd, td, f, r)
                            else -> "Contour_D${a.toInt()}.nc" to CncGenerators.generateCircularContour(a, d, sd, td, f, r)
                        }
                        onGenerated(title, code)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTertiary, contentColor = BlueprintVoid),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_gcode_btn")
                ) {
                    Icon(Icons.Outlined.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Generate & Open Workspace")
                }
            }
        }
    }
}

@Composable
private fun CncFeedsPane(modifier: Modifier = Modifier) {
    var selectedMaterialIdx by remember { mutableIntStateOf(0) }
    var toolDiaText by remember { mutableStateOf("6") }
    var flutesText by remember { mutableStateOf("3") }
    var docText by remember { mutableStateOf("2.0") }
    var wocText by remember { mutableStateOf("3.0") }

    val material = CncGenerators.materialPresets[selectedMaterialIdx]
    val res = CncGenerators.calculateFeedsAndSpeeds(
        toolDiaMm = toolDiaText.toDoubleOrNull() ?: 6.0,
        flutes = flutesText.toIntOrNull() ?: 3,
        surfaceSpeedMMin = material.surfaceSpeedMMin,
        chipLoadMm = material.chipLoadMmTooth,
        depthOfCutMm = docText.toDoubleOrNull() ?: 2.0,
        widthOfCutMm = wocText.toDoubleOrNull() ?: 3.0
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Feeds & Speeds Calculator", style = MaterialTheme.typography.titleLarge)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CncGenerators.materialPresets.forEachIndexed { idx, preset ->
                FilterChip(
                    selected = selectedMaterialIdx == idx,
                    onClick = { selectedMaterialIdx = idx },
                    label = { Text(preset.name) }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BlueprintSurfaceHigh,
            modifier = Modifier.fillMaxWidth().border(1.dp, CyanPrimary.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MetricBlock("SPINDLE SPEED", "${res.rpm}", "RPM", CyanPrimary)
                    MetricBlock("FEED RATE", "${res.feedMmMin}", "mm/min", EmeraldTertiary)
                }
                HorizontalDivider(color = BlueprintOutline)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    MetricBlock("PLUNGE RATE", "${res.plungeMmMin}", "mm/min", AmberSecondary)
                    MetricBlock("MRR", String.format(Locale.US, "%.2f", res.mrrCm3Min), "cm³/min", InkPrimary)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = toolDiaText, onValueChange = { toolDiaText = it }, label = { Text("Endmill Ø (mm)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true, modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = flutesText, onValueChange = { flutesText = it }, label = { Text("Flutes (Z)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true, modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = docText, onValueChange = { docText = it }, label = { Text("Depth of Cut (mm)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true, modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = wocText, onValueChange = { wocText = it }, label = { Text("Width of Cut (mm)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true, modifier = Modifier.weight(1f)
            )
        }

        Surface(color = BlueprintSurfaceElevated, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "${material.name} preset: Vc = ${material.surfaceSpeedMMin} m/min · fz = ${material.chipLoadMmTooth} mm/tooth · Recommended max stepdown ≈ ${(material.maxStepdownFactor * (toolDiaText.toDoubleOrNull() ?: 6.0)).let { String.format(Locale.US, "%.1f", it) }} mm",
                style = MaterialTheme.typography.bodySmall,
                color = InkSecondary,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun MetricBlock(label: String, value: String, unit: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFamily),
                color = color
            )
            Text(unit, style = MaterialTheme.typography.labelSmall, color = InkSecondary, modifier = Modifier.padding(bottom = 5.dp))
        }
    }
}
