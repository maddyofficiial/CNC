package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.example.cnc.GCodeParser
import com.example.cnc.MoveType
import com.example.cnc.ParsedGCode
import com.example.cnc.ToolpathSegment
import com.example.cnc.Vec3
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.CoralError
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkGridMajor
import com.example.ui.theme.DarkGridMinor
import com.example.ui.theme.EmeraldTertiary
import kotlin.math.cos
import kotlin.math.sin

data class ToolheadSnapshot(
    val position: Vec3,
    val activeSegment: ToolpathSegment?
)

fun computeToolheadAt(parsed: ParsedGCode, progress: Float): ToolheadSnapshot {
    val segs = parsed.segments
    if (segs.isEmpty()) return ToolheadSnapshot(Vec3(0.0, 0.0, 5.0), null)
    val totalLen = segs.sumOf { it.lengthMm }.coerceAtLeast(1e-6)
    val targetLen = totalLen * progress.coerceIn(0f, 1f)
    var acc = 0.0
    for (seg in segs) {
        if (acc + seg.lengthMm >= targetLen) {
            val frac = ((targetLen - acc) / seg.lengthMm.coerceAtLeast(1e-6)).coerceIn(0.0, 1.0)
            return ToolheadSnapshot(GCodeParser.pointAlongSegment(seg, frac), seg)
        }
        acc += seg.lengthMm
    }
    return ToolheadSnapshot(segs.last().end, segs.last())
}

@Composable
fun CncToolpathCanvas(
    parsed: ParsedGCode,
    progress: Float,
    isIsoView: Boolean,
    modifier: Modifier = Modifier
) {
    var userZoom by remember { mutableFloatStateOf(1f) }
    var userPan by remember { mutableStateOf(Offset.Zero) }

    val rapidDash = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    userZoom = (userZoom * zoom).coerceIn(0.4f, 8f)
                    userPan += pan
                }
            }
    ) {
        drawRect(BlueprintVoid)

        // Background technical grid
        val gStep = 44f
        var gx = 0f
        while (gx < size.width) {
            drawLine(DarkGridMinor, Offset(gx, 0f), Offset(gx, size.height), 0.8f)
            gx += gStep
        }
        var gy = 0f
        while (gy < size.height) {
            drawLine(DarkGridMinor, Offset(0f, gy), Offset(size.width, gy), 0.8f)
            gy += gStep
        }

        val b = parsed.bounds
        val cx = (b.minX + b.maxX) / 2.0
        val cy = (b.minY + b.maxY) / 2.0
        val cz = (b.minZ + b.maxZ) / 2.0
        val span = maxOf(b.width, b.height, if (isIsoView) b.depth * 2.0 else 10.0)
        val baseScale = (minOf(size.width, size.height) * 0.72f / span.toFloat()).coerceIn(0.3f, 25f)
        val scale = baseScale * userZoom
        val centerScreen = Offset(size.width / 2f, size.height / 2f) + userPan

        fun project(v: Vec3): Offset {
            val dx = (v.x - cx).toFloat()
            val dy = (v.y - cy).toFloat()
            val dz = (v.z - cz).toFloat()
            return if (isIsoView) {
                // True clean 30-degree isometric projection
                val isoX = (dx - dy) * 0.866f
                val isoY = (dx + dy) * 0.42f - dz * 1.15f
                Offset(centerScreen.x + isoX * scale, centerScreen.y + isoY * scale)
            } else {
                Offset(centerScreen.x + dx * scale, centerScreen.y - dy * scale)
            }
        }

        // Draw stock bounding outline at Z=0
        val c00 = project(Vec3(b.minX, b.minY, 0.0))
        val c10 = project(Vec3(b.maxX, b.minY, 0.0))
        val c11 = project(Vec3(b.maxX, b.maxY, 0.0))
        val c01 = project(Vec3(b.minX, b.maxY, 0.0))
        val stockPath = Path().apply {
            moveTo(c00.x, c00.y); lineTo(c10.x, c10.y); lineTo(c11.x, c11.y); lineTo(c01.x, c01.y); close()
        }
        drawPath(stockPath, DarkGridMajor, style = Stroke(width = 1.6f))

        // Draw origin triad (X red, Y green, Z cyan)
        val origin = project(Vec3(0.0, 0.0, 0.0))
        val axLen = (span * 0.14).coerceAtLeast(8.0)
        drawLine(CoralError.copy(alpha = 0.85f), origin, project(Vec3(axLen, 0.0, 0.0)), strokeWidth = 2.6f)
        drawLine(EmeraldTertiary.copy(alpha = 0.85f), origin, project(Vec3(0.0, axLen, 0.0)), strokeWidth = 2.6f)
        if (isIsoView) {
            drawLine(CyanPrimary.copy(alpha = 0.85f), origin, project(Vec3(0.0, 0.0, axLen * 0.7)), strokeWidth = 2.6f)
        }

        val totalLen = parsed.segments.sumOf { it.lengthMm }.coerceAtLeast(1e-6)
        val targetLen = totalLen * progress.coerceIn(0f, 1f)
        var acc = 0.0

        // Draw toolpath segments (ghost ahead, glowing behind current progress)
        parsed.segments.forEach { seg ->
            val segColor = when (seg.type) {
                MoveType.RAPID -> AmberSecondary
                MoveType.LINEAR -> CyanPrimary
                MoveType.ARC_CW, MoveType.ARC_CCW -> EmeraldTertiary
            }
            val isCompleted = acc + seg.lengthMm <= targetLen + 1e-4
            val isPartial = !isCompleted && acc < targetLen
            val alpha = when {
                isCompleted -> if (seg.type == MoveType.RAPID) 0.55f else 0.96f
                isPartial -> 1.0f
                else -> 0.16f
            }
            val sw = when {
                seg.type == MoveType.RAPID -> 1.7f
                isCompleted || isPartial -> 3.0f
                else -> 1.6f
            }
            val pe = if (seg.type == MoveType.RAPID) rapidDash else null

            val segCenter = seg.centerXY
            if ((seg.type == MoveType.ARC_CW || seg.type == MoveType.ARC_CCW) && segCenter != null) {
                val steps = 28
                val path = Path()
                val first = project(seg.start)
                path.moveTo(first.x, first.y)
                for (i in 1..steps) {
                    val t = i.toDouble() / steps
                    val ang = seg.startAngleRad + seg.sweepAngleRad * t
                    val p = Vec3(
                        segCenter.first + seg.radius * cos(ang),
                        segCenter.second + seg.radius * sin(ang),
                        seg.start.z + (seg.end.z - seg.start.z) * t
                    )
                    val s = project(p)
                    path.lineTo(s.x, s.y)
                }
                drawPath(path, segColor.copy(alpha = alpha), style = Stroke(width = sw, cap = StrokeCap.Round))
            } else {
                drawLine(
                    color = segColor.copy(alpha = alpha),
                    start = project(seg.start),
                    end = project(seg.end),
                    strokeWidth = sw,
                    cap = StrokeCap.Round,
                    pathEffect = pe
                )
            }
            acc += seg.lengthMm
        }

        // Animated active spindle / endmill reticle
        val head = computeToolheadAt(parsed, progress)
        val hp = project(head.position)
        val isPlunging = head.position.z < 0.0
        val headColor = if (isPlunging) CoralError else AmberSecondary
        drawCircle(headColor.copy(alpha = 0.28f), radius = 22f, center = hp)
        drawCircle(headColor, radius = 9f, center = hp, style = Stroke(width = 2.6f))
        drawCircle(Color.White, radius = 3.5f, center = hp)
        // Crosshair tick
        drawLine(headColor, Offset(hp.x - 16f, hp.y), Offset(hp.x + 16f, hp.y), 1.5f)
        drawLine(headColor, Offset(hp.x, hp.y - 16f), Offset(hp.x, hp.y + 16f), 1.5f)
    }
}
