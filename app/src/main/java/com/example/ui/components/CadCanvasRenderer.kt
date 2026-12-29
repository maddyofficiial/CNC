package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.cad.CadDocument
import com.example.cad.CadEntity
import com.example.cad.CadGeometryEngine
import com.example.cad.CadLayer
import com.example.cad.CadPoint
import com.example.cad.CanvasTheme
import com.example.cad.LineStyle
import com.example.cad.SnapResult
import com.example.cad.SnapType
import com.example.ui.theme.AmberSecondary
import com.example.ui.theme.BlueprintVoid
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkGridMajor
import com.example.ui.theme.DarkGridMinor
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.MidnightCanvasBg
import com.example.ui.theme.MidnightGridMajor
import com.example.ui.theme.MidnightGridMinor
import com.example.ui.theme.PaperCanvasBg
import com.example.ui.theme.PaperGridMajor
import com.example.ui.theme.PaperGridMinor
import com.example.ui.theme.PaperInk
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.sin

fun canvasColors(theme: CanvasTheme): Triple<Color, Color, Color> = when (theme) {
    CanvasTheme.BLUEPRINT_DARK -> Triple(BlueprintVoid, DarkGridMajor, DarkGridMinor)
    CanvasTheme.PAPER_LIGHT -> Triple(PaperCanvasBg, PaperGridMajor, PaperGridMinor)
    CanvasTheme.MIDNIGHT_BLUE -> Triple(MidnightCanvasBg, MidnightGridMajor, MidnightGridMinor)
}

fun DrawScope.worldToScreen(p: CadPoint, centerWorld: CadPoint, zoomPxPerUnit: Float): Offset {
    val sx = size.width / 2f + ((p.x - centerWorld.x) * zoomPxPerUnit).toFloat()
    val sy = size.height / 2f - ((p.y - centerWorld.y) * zoomPxPerUnit).toFloat()
    return Offset(sx, sy)
}

fun screenToWorld(offset: Offset, viewportSize: Size, centerWorld: CadPoint, zoomPxPerUnit: Float): CadPoint {
    val wx = centerWorld.x + (offset.x - viewportSize.width / 2f) / zoomPxPerUnit
    val wy = centerWorld.y - (offset.y - viewportSize.height / 2f) / zoomPxPerUnit
    return CadPoint(wx, wy)
}

fun resolveEntityColor(layer: CadLayer, theme: CanvasTheme, isSelected: Boolean): Color {
    if (isSelected) return CyanPrimary
    if (theme == CanvasTheme.PAPER_LIGHT && layer.colorArgb == 0xFFE6EDF3) {
        return PaperInk
    }
    if (theme == CanvasTheme.PAPER_LIGHT && layer.colorArgb == 0xFFFDE68A) {
        return Color(0xFFB45309)
    }
    return layer.color
}

fun pathEffectFor(style: LineStyle, densityScale: Float = 1f): PathEffect? = when (style) {
    LineStyle.SOLID -> null
    LineStyle.DASHED -> PathEffect.dashPathEffect(floatArrayOf(14f * densityScale, 8f * densityScale), 0f)
    LineStyle.CENTER -> PathEffect.dashPathEffect(
        floatArrayOf(22f * densityScale, 6f * densityScale, 4f * densityScale, 6f * densityScale),
        0f
    )
}

fun DrawScope.drawBlueprintGrid(
    centerWorld: CadPoint,
    zoomPxPerUnit: Float,
    gridSpacing: Double,
    theme: CanvasTheme
) {
    val (bg, major, minor) = canvasColors(theme)
    drawRect(bg)

    val halfW = (size.width / 2f) / zoomPxPerUnit
    val halfH = (size.height / 2f) / zoomPxPerUnit

    var step = gridSpacing.coerceAtLeast(0.5)
    while (step * zoomPxPerUnit < 16f) step *= 2.0
    while (step * zoomPxPerUnit > 90f && step > 1.0) step /= 2.0
    val majorStep = step * 5.0

    val minX = floor((centerWorld.x - halfW) / step) * step
    val maxX = ceil((centerWorld.x + halfW) / step) * step
    val minY = floor((centerWorld.y - halfH) / step) * step
    val maxY = ceil((centerWorld.y + halfH) / step) * step

    var gx = minX
    var safety = 0
    while (gx <= maxX && safety < 180) {
        val sx = worldToScreen(CadPoint(gx, 0.0), centerWorld, zoomPxPerUnit).x
        val isMajor = kotlin.math.abs(gx / majorStep - kotlin.math.round(gx / majorStep)) < 0.01
        drawLine(
            color = if (isMajor) major else minor,
            start = Offset(sx, 0f),
            end = Offset(sx, size.height),
            strokeWidth = if (isMajor) 1.3f else 0.8f
        )
        gx += step
        safety++
    }

    var gy = minY
    safety = 0
    while (gy <= maxY && safety < 180) {
        val sy = worldToScreen(CadPoint(0.0, gy), centerWorld, zoomPxPerUnit).y
        val isMajor = kotlin.math.abs(gy / majorStep - kotlin.math.round(gy / majorStep)) < 0.01
        drawLine(
            color = if (isMajor) major else minor,
            start = Offset(0f, sy),
            end = Offset(size.width, sy),
            strokeWidth = if (isMajor) 1.3f else 0.8f
        )
        gy += step
        safety++
    }

    // World origin X/Y axes (AutoCAD style red X / green Y)
    val origin = worldToScreen(CadPoint(0.0, 0.0), centerWorld, zoomPxPerUnit)
    if (origin.y in -20f..(size.height + 20f)) {
        drawLine(Color(0x66FB7185), Offset(0f, origin.y), Offset(size.width, origin.y), strokeWidth = 1.6f)
    }
    if (origin.x in -20f..(size.width + 20f)) {
        drawLine(Color(0x6634D399), Offset(origin.x, 0f), Offset(origin.x, size.height), strokeWidth = 1.6f)
    }
    // Origin UCS badge
    if (origin.x in -20f..(size.width + 20f) && origin.y in -20f..(size.height + 20f)) {
        drawLine(Color(0xFFFB7185), origin, origin + Offset(26f, 0f), strokeWidth = 3f)
        drawLine(Color(0xFF34D399), origin, origin + Offset(0f, -26f), strokeWidth = 3f)
        drawCircle(CyanPrimary, radius = 4f, center = origin)
    }
}

fun DrawScope.drawCadEntity(
    entity: CadEntity,
    layer: CadLayer,
    centerWorld: CadPoint,
    zoomPxPerUnit: Float,
    theme: CanvasTheme,
    isSelected: Boolean,
    textPaint: Paint,
    strokeMultiplier: Float = 1.25f,
    showTextLabels: Boolean = true
) {
    val color = resolveEntityColor(layer, theme, isSelected)
    val strokeW = (layer.lineWidthMm * strokeMultiplier * if (isSelected) 1.6f else 1f).coerceIn(1.2f, 8f)
    val pe = if (isSelected) null else pathEffectFor(layer.style)
    val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = pe)

    if (isSelected) {
        // Subtle glow under selected entity
        val glowColor = CyanPrimary.copy(alpha = 0.28f)
        val glowStroke = Stroke(width = strokeW + 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawEntityGeometryOnly(entity, centerWorld, zoomPxPerUnit, glowColor, glowStroke)
    }

    when (entity) {
        is CadEntity.Line -> {
            drawLine(
                color = color,
                start = worldToScreen(entity.start, centerWorld, zoomPxPerUnit),
                end = worldToScreen(entity.end, centerWorld, zoomPxPerUnit),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
                pathEffect = pe
            )
            if (isSelected) drawGripHandles(listOf(entity.start, entity.end), centerWorld, zoomPxPerUnit)
        }
        is CadEntity.Rectangle -> {
            val p1 = worldToScreen(CadPoint(entity.minX, entity.maxY), centerWorld, zoomPxPerUnit)
            val p2 = worldToScreen(CadPoint(entity.maxX, entity.minY), centerWorld, zoomPxPerUnit)
            drawRect(
                color = color,
                topLeft = p1,
                size = Size(p2.x - p1.x, p2.y - p1.y),
                style = stroke
            )
            if (isSelected) drawGripHandles(entity.corners(), centerWorld, zoomPxPerUnit)
        }
        is CadEntity.Circle -> {
            val c = worldToScreen(entity.center, centerWorld, zoomPxPerUnit)
            val rPx = (entity.radius * zoomPxPerUnit).toFloat().coerceAtLeast(1f)
            drawCircle(color = color, radius = rPx, center = c, style = stroke)
            if (isSelected) drawGripHandles(
                listOf(
                    entity.center,
                    CadPoint(entity.center.x + entity.radius, entity.center.y),
                    CadPoint(entity.center.x - entity.radius, entity.center.y)
                ),
                centerWorld, zoomPxPerUnit
            )
        }
        is CadEntity.Arc -> {
            val c = worldToScreen(entity.center, centerWorld, zoomPxPerUnit)
            val rPx = (entity.radius * zoomPxPerUnit).toFloat().coerceAtLeast(1f)
            // Compose Y grows down, CAD Y grows up -> negate angles
            drawArc(
                color = color,
                startAngle = (-entity.startAngleDeg).toFloat(),
                sweepAngle = (-entity.sweepAngleDeg).toFloat(),
                useCenter = false,
                topLeft = Offset(c.x - rPx, c.y - rPx),
                size = Size(rPx * 2f, rPx * 2f),
                style = stroke
            )
            if (isSelected) drawGripHandles(listOf(entity.center, entity.startPoint, entity.endPoint), centerWorld, zoomPxPerUnit)
        }
        is CadEntity.Polyline -> {
            if (entity.points.size >= 2) {
                val path = Path()
                val first = worldToScreen(entity.points.first(), centerWorld, zoomPxPerUnit)
                path.moveTo(first.x, first.y)
                entity.points.drop(1).forEach {
                    val s = worldToScreen(it, centerWorld, zoomPxPerUnit)
                    path.lineTo(s.x, s.y)
                }
                if (entity.closed) path.close()
                drawPath(path, color = color, style = stroke)
                if (isSelected) drawGripHandles(entity.points, centerWorld, zoomPxPerUnit)
            }
        }
        is CadEntity.Dimension -> {
            val dx = entity.p2.x - entity.p1.x
            val dy = entity.p2.y - entity.p1.y
            val len = hypot(dx, dy).coerceAtLeast(1e-6)
            val nx = -dy / len * entity.offset
            val ny = dx / len * entity.offset
            val d1 = CadPoint(entity.p1.x + nx, entity.p1.y + ny)
            val d2 = CadPoint(entity.p2.x + nx, entity.p2.y + ny)
            val sP1 = worldToScreen(entity.p1, centerWorld, zoomPxPerUnit)
            val sP2 = worldToScreen(entity.p2, centerWorld, zoomPxPerUnit)
            val sD1 = worldToScreen(d1, centerWorld, zoomPxPerUnit)
            val sD2 = worldToScreen(d2, centerWorld, zoomPxPerUnit)

            // Extension lines
            drawLine(color.copy(alpha = 0.65f), sP1, sD1, strokeWidth = 1.4f)
            drawLine(color.copy(alpha = 0.65f), sP2, sD2, strokeWidth = 1.4f)
            // Main dimension line
            drawLine(color, sD1, sD2, strokeWidth = 2.0f)
            // Arrow ticks
            val ang = atan2(sD2.y - sD1.y, sD2.x - sD1.x)
            val tick = 9f
            drawLine(color, sD1, Offset(sD1.x + tick * cos(ang + 0.45f), sD1.y + tick * sin(ang + 0.45f)), 2f)
            drawLine(color, sD1, Offset(sD1.x + tick * cos(ang - 0.45f), sD1.y + tick * sin(ang - 0.45f)), 2f)
            drawLine(color, sD2, Offset(sD2.x - tick * cos(ang + 0.45f), sD2.y - tick * sin(ang + 0.45f)), 2f)
            drawLine(color, sD2, Offset(sD2.x - tick * cos(ang - 0.45f), sD2.y - tick * sin(ang - 0.45f)), 2f)

            if (showTextLabels) {
                val label = entity.labelOverride ?: CadGeometryEngine.formatCoord(entity.distance)
                val mid = Offset((sD1.x + sD2.x) / 2f, (sD1.y + sD2.y) / 2f)
                textPaint.color = color.toArgb()
                textPaint.textSize = 26f
                textPaint.textAlign = Paint.Align.CENTER
                val bgColor = canvasColors(theme).first
                val halfTw = textPaint.measureText(label) / 2f + 8f
                drawRect(bgColor.copy(alpha = 0.9f), Offset(mid.x - halfTw, mid.y - 16f), Size(halfTw * 2f, 28f))
                drawContext.canvas.nativeCanvas.drawText(label, mid.x, mid.y + 6f, textPaint)
            }
            if (isSelected) drawGripHandles(listOf(entity.p1, entity.p2), centerWorld, zoomPxPerUnit)
        }
        is CadEntity.TextLabel -> {
            if (showTextLabels) {
                val pos = worldToScreen(entity.position, centerWorld, zoomPxPerUnit)
                val pxSize = (entity.heightMm * zoomPxPerUnit * 1.15f).toFloat().coerceIn(13f, 54f)
                textPaint.color = color.toArgb()
                textPaint.textSize = pxSize
                textPaint.textAlign = Paint.Align.LEFT
                rotate(degrees = (-entity.rotationDeg).toFloat(), pivot = pos) {
                    drawContext.canvas.nativeCanvas.drawText(entity.text, pos.x, pos.y, textPaint)
                }
            }
            if (isSelected) drawGripHandles(listOf(entity.position), centerWorld, zoomPxPerUnit)
        }
    }
}

private fun DrawScope.drawEntityGeometryOnly(
    entity: CadEntity,
    centerWorld: CadPoint,
    zoomPxPerUnit: Float,
    color: Color,
    stroke: Stroke
) {
    when (entity) {
        is CadEntity.Line -> drawLine(
            color,
            worldToScreen(entity.start, centerWorld, zoomPxPerUnit),
            worldToScreen(entity.end, centerWorld, zoomPxPerUnit),
            stroke.width, StrokeCap.Round
        )
        is CadEntity.Rectangle -> {
            val p1 = worldToScreen(CadPoint(entity.minX, entity.maxY), centerWorld, zoomPxPerUnit)
            val p2 = worldToScreen(CadPoint(entity.maxX, entity.minY), centerWorld, zoomPxPerUnit)
            drawRect(color, p1, Size(p2.x - p1.x, p2.y - p1.y), style = stroke)
        }
        is CadEntity.Circle -> {
            val c = worldToScreen(entity.center, centerWorld, zoomPxPerUnit)
            drawCircle(color, (entity.radius * zoomPxPerUnit).toFloat().coerceAtLeast(1f), c, style = stroke)
        }
        is CadEntity.Arc -> {
            val c = worldToScreen(entity.center, centerWorld, zoomPxPerUnit)
            val rPx = (entity.radius * zoomPxPerUnit).toFloat().coerceAtLeast(1f)
            drawArc(
                color, (-entity.startAngleDeg).toFloat(), (-entity.sweepAngleDeg).toFloat(),
                false, Offset(c.x - rPx, c.y - rPx), Size(rPx * 2f, rPx * 2f), style = stroke
            )
        }
        is CadEntity.Polyline -> if (entity.points.size >= 2) {
            val p = Path()
            val f = worldToScreen(entity.points.first(), centerWorld, zoomPxPerUnit)
            p.moveTo(f.x, f.y)
            entity.points.drop(1).forEach {
                val s = worldToScreen(it, centerWorld, zoomPxPerUnit)
                p.lineTo(s.x, s.y)
            }
            if (entity.closed) p.close()
            drawPath(p, color, style = stroke)
        }
        else -> Unit
    }
}

private fun DrawScope.drawGripHandles(pts: List<CadPoint>, centerWorld: CadPoint, zoomPxPerUnit: Float) {
    pts.forEach { pt ->
        val s = worldToScreen(pt, centerWorld, zoomPxPerUnit)
        drawRect(BlueprintVoid, Offset(s.x - 6f, s.y - 6f), Size(12f, 12f))
        drawRect(CyanPrimary, Offset(s.x - 5f, s.y - 5f), Size(10f, 10f), style = Stroke(2.2f))
    }
}

fun DrawScope.drawSnapGlyph(snap: SnapResult, centerWorld: CadPoint, zoomPxPerUnit: Float) {
    val s = worldToScreen(snap.point, centerWorld, zoomPxPerUnit)
    when (snap.type) {
        SnapType.ENDPOINT -> {
            drawRect(AmberSecondary, Offset(s.x - 8f, s.y - 8f), Size(16f, 16f), style = Stroke(2.5f))
        }
        SnapType.MIDPOINT -> {
            val tri = Path().apply {
                moveTo(s.x, s.y - 10f)
                lineTo(s.x - 9f, s.y + 7f)
                lineTo(s.x + 9f, s.y + 7f)
                close()
            }
            drawPath(tri, EmeraldTertiary, style = Stroke(2.5f))
        }
        SnapType.CENTER -> {
            drawCircle(CyanPrimary, 9f, s, style = Stroke(2.5f))
            drawLine(CyanPrimary, Offset(s.x - 12f, s.y), Offset(s.x + 12f, s.y), 1.6f)
            drawLine(CyanPrimary, Offset(s.x, s.y - 12f), Offset(s.x, s.y + 12f), 1.6f)
        }
        SnapType.QUADRANT -> {
            val diamond = Path().apply {
                moveTo(s.x, s.y - 10f)
                lineTo(s.x + 10f, s.y)
                lineTo(s.x, s.y + 10f)
                lineTo(s.x - 10f, s.y)
                close()
            }
            drawPath(diamond, Color(0xFFA78BFA), style = Stroke(2.5f))
        }
        SnapType.INTERSECTION -> {
            val c = Color(0xFFFB7185)
            drawLine(c, Offset(s.x - 9f, s.y - 9f), Offset(s.x + 9f, s.y + 9f), 2.8f)
            drawLine(c, Offset(s.x + 9f, s.y - 9f), Offset(s.x - 9f, s.y + 9f), 2.8f)
        }
        SnapType.PERPENDICULAR -> {
            val c = EmeraldTertiary
            val path = Path().apply {
                moveTo(s.x - 9f, s.y - 9f)
                lineTo(s.x - 9f, s.y + 9f)
                lineTo(s.x + 9f, s.y + 9f)
            }
            drawPath(path, c, style = Stroke(2.5f))
            drawRect(c, Offset(s.x - 9f, s.y + 1f), Size(8f, 8f), style = Stroke(1.8f))
        }
        SnapType.GRID -> {
            drawLine(CyanPrimary.copy(alpha = 0.8f), Offset(s.x - 6f, s.y - 6f), Offset(s.x + 6f, s.y + 6f), 2f)
            drawLine(CyanPrimary.copy(alpha = 0.8f), Offset(s.x + 6f, s.y - 6f), Offset(s.x - 6f, s.y + 6f), 2f)
        }
    }
}

fun DrawScope.drawPolarGuide(
    anchor: CadPoint,
    angleDeg: Double,
    centerWorld: CadPoint,
    zoomPxPerUnit: Float
) {
    val rad = angleDeg * PI / 180.0
    val far = CadPoint(anchor.x + cos(rad) * 2000.0, anchor.y + sin(rad) * 2000.0)
    val neg = CadPoint(anchor.x - cos(rad) * 2000.0, anchor.y - sin(rad) * 2000.0)
    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
    drawLine(
        color = EmeraldTertiary.copy(alpha = 0.55f),
        start = worldToScreen(neg, centerWorld, zoomPxPerUnit),
        end = worldToScreen(far, centerWorld, zoomPxPerUnit),
        strokeWidth = 1.6f,
        pathEffect = dash
    )
}

/**
 * Renders live precision dimensioning overlays: overall bounding envelope W/H callouts
 * plus smart non-destructive micro-labels on lines, rectangles, circles, and arcs.
 */
fun DrawScope.drawPrecisionDimensionOverlays(
    document: CadDocument,
    centerWorld: CadPoint,
    zoomPxPerUnit: Float,
    theme: CanvasTheme,
    textPaint: Paint
) {
    val visibleIds = document.layers.filter { it.visible }.map { it.id }.toSet()
    val visibleEntities = document.entities.filter { it.layerId in visibleIds }
    if (visibleEntities.isEmpty()) return

    val bgColor = canvasColors(theme).first.copy(alpha = 0.88f)
    val unit = document.units.suffix
    val dimColor = EmeraldTertiary.copy(alpha = 0.9f)

    // 1) Overall Bounding Box Envelope + W x H outer dimension rails
    val bounds = CadGeometryEngine.computeBounds(visibleEntities)
    if (bounds != null) {
        val bl = worldToScreen(CadPoint(bounds.minX, bounds.minY), centerWorld, zoomPxPerUnit)
        val tr = worldToScreen(CadPoint(bounds.maxX, bounds.maxY), centerWorld, zoomPxPerUnit)
        val rectLeft = minOf(bl.x, tr.x)
        val rectRight = maxOf(bl.x, tr.x)
        val rectTop = minOf(bl.y, tr.y)
        val rectBottom = maxOf(bl.y, tr.y)
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)

        drawRect(
            color = CyanPrimary.copy(alpha = 0.25f),
            topLeft = Offset(rectLeft, rectTop),
            size = Size(rectRight - rectLeft, rectBottom - rectTop),
            style = Stroke(width = 1.2f, pathEffect = dash)
        )

        if (rectRight - rectLeft > 60f) {
            val yRail = rectTop - 22f
            drawLine(dimColor, Offset(rectLeft, rectTop - 4f), Offset(rectLeft, yRail - 5f), 1.1f)
            drawLine(dimColor, Offset(rectRight, rectTop - 4f), Offset(rectRight, yRail - 5f), 1.1f)
            drawLine(dimColor, Offset(rectLeft, yRail), Offset(rectRight, yRail), 1.5f)
            val wLabel = "W ${CadGeometryEngine.formatCoord(bounds.width)} $unit"
            drawPillLabel(wLabel, Offset((rectLeft + rectRight) / 2f, yRail), dimColor, bgColor, textPaint)
        }

        if (rectBottom - rectTop > 60f) {
            val xRail = rectRight + 22f
            drawLine(dimColor, Offset(rectRight + 4f, rectTop), Offset(xRail + 5f, rectTop), 1.1f)
            drawLine(dimColor, Offset(rectRight + 4f, rectBottom), Offset(xRail + 5f, rectBottom), 1.1f)
            drawLine(dimColor, Offset(xRail, rectTop), Offset(xRail, rectBottom), 1.5f)
            val hLabel = "H ${CadGeometryEngine.formatCoord(bounds.height)}"
            drawPillLabel(hLabel, Offset(xRail + 10f, (rectTop + rectBottom) / 2f), dimColor, bgColor, textPaint)
        }
    }

    // 2) Smart per-entity micro-callouts (capped for clean readability on dense drawings)
    var callouts = 0
    val maxCallouts = 14
    for (e in visibleEntities) {
        if (callouts >= maxCallouts) break
        when (e) {
            is CadEntity.Line -> {
                val lenPx = e.length * zoomPxPerUnit
                if (lenPx > 68.0) {
                    val mid = worldToScreen(CadPoint((e.start.x + e.end.x) / 2.0, (e.start.y + e.end.y) / 2.0), centerWorld, zoomPxPerUnit)
                    drawPillLabel(CadGeometryEngine.formatCoord(e.length), Offset(mid.x, mid.y - 12f), CyanPrimary.copy(alpha = 0.85f), bgColor, textPaint)
                    callouts++
                }
            }
            is CadEntity.Rectangle -> {
                val wPx = e.width * zoomPxPerUnit
                if (wPx > 64.0) {
                    val c = worldToScreen(CadPoint((e.minX + e.maxX) / 2.0, e.maxY), centerWorld, zoomPxPerUnit)
                    drawPillLabel("${CadGeometryEngine.formatCoord(e.width)}×${CadGeometryEngine.formatCoord(e.height)}", Offset(c.x, c.y + 18f), CyanPrimary.copy(alpha = 0.85f), bgColor, textPaint)
                    callouts++
                }
            }
            is CadEntity.Circle -> {
                val dPx = e.radius * 2.0 * zoomPxPerUnit
                if (dPx > 46.0) {
                    val pt = worldToScreen(CadPoint(e.center.x, e.center.y + e.radius), centerWorld, zoomPxPerUnit)
                    drawPillLabel("Ø${CadGeometryEngine.formatCoord(e.radius * 2)}", Offset(pt.x, pt.y - 10f), AmberSecondary.copy(alpha = 0.9f), bgColor, textPaint)
                    callouts++
                }
            }
            is CadEntity.Arc -> {
                val rPx = e.radius * zoomPxPerUnit
                if (rPx > 32.0) {
                    val pt = worldToScreen(e.center, centerWorld, zoomPxPerUnit)
                    drawPillLabel("R${CadGeometryEngine.formatCoord(e.radius)}", pt, AmberSecondary.copy(alpha = 0.85f), bgColor, textPaint)
                    callouts++
                }
            }
            else -> Unit
        }
    }
}

private fun DrawScope.drawPillLabel(
    text: String,
    center: Offset,
    fg: Color,
    bg: Color,
    textPaint: Paint
) {
    textPaint.color = fg.toArgb()
    textPaint.textSize = 20f
    textPaint.textAlign = Paint.Align.CENTER
    val w = textPaint.measureText(text) + 12f
    val h = 24f
    drawRoundRect(
        color = bg,
        topLeft = Offset(center.x - w / 2f, center.y - h / 2f),
        size = Size(w, h),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
    )
    drawContext.canvas.nativeCanvas.drawText(text, center.x, center.y + 7f, textPaint)
}

/**
 * Reusable live CAD vector blueprint thumbnail renderer for Diagrams & Files cards.
 */
@Composable
fun CadThumbnailCanvas(
    document: CadDocument,
    modifier: Modifier = Modifier,
    theme: CanvasTheme = CanvasTheme.BLUEPRINT_DARK
) {
    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
        }
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        val (bg, major, minor) = canvasColors(theme)
        drawRect(bg)
        // Subtle technical blueprint micro-grid
        val step = 28f
        var x = 0f
        while (x < size.width) {
            drawLine(minor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 0.8f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(minor, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.8f)
            y += step
        }
        drawLine(major, Offset(0f, size.height / 2f), Offset(size.width, size.height / 2f), 1f)
        drawLine(major, Offset(size.width / 2f, 0f), Offset(size.width / 2f, size.height), 1f)

        val bounds = CadGeometryEngine.computeBounds(document.entities) ?: return@Canvas
        val pad = 0.80f
        val zoomX = (size.width * pad) / bounds.width.toFloat()
        val zoomY = (size.height * pad) / bounds.height.toFloat()
        val zoom = minOf(zoomX, zoomY).coerceIn(0.2f, 20f)
        val center = CadPoint(bounds.centerX, bounds.centerY)

        document.entities.forEach { entity ->
            val layer = document.layerById(entity.layerId)
            if (layer.visible) {
                drawCadEntity(
                    entity = entity,
                    layer = layer,
                    centerWorld = center,
                    zoomPxPerUnit = zoom,
                    theme = theme,
                    isSelected = false,
                    textPaint = paint,
                    strokeMultiplier = 1.0f,
                    showTextLabels = false
                )
            }
        }
    }
}
