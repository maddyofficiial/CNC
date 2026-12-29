package com.example.cad

import androidx.compose.ui.graphics.Color
import java.util.UUID
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class CadPoint(val x: Double, val y: Double) {
    fun distanceTo(other: CadPoint): Double = hypot(other.x - x, other.y - y)
    operator fun plus(other: CadPoint) = CadPoint(x + other.x, y + other.y)
    operator fun minus(other: CadPoint) = CadPoint(x - other.x, y - other.y)
}

enum class LineStyle(val label: String) {
    SOLID("Solid"),
    DASHED("Dashed"),
    CENTER("Center")
}

enum class UnitSystem(val suffix: String, val gCode: String) {
    MM("mm", "G21"),
    INCH("in", "G20")
}

enum class CanvasTheme(val label: String) {
    BLUEPRINT_DARK("Dark"),
    PAPER_LIGHT("Paper"),
    MIDNIGHT_BLUE("Blueprint")
}

data class CadLayer(
    val id: String,
    val name: String,
    val colorArgb: Long,
    val lineWidthMm: Float = 1.6f,
    val style: LineStyle = LineStyle.SOLID,
    val visible: Boolean = true,
    val locked: Boolean = false
) {
    val color: Color get() = Color(colorArgb)
}

object DefaultLayers {
    const val OUTLINE = "0"
    const val DIMENSIONS = "DIM"
    const val CENTER = "CL"
    const val HIDDEN = "HID"
    const val TEXT = "TEXT"
    const val TOOLPATH = "TOOL"
    const val ELECTRICAL = "ELEC"

    fun createAll(): List<CadLayer> = listOf(
        CadLayer(OUTLINE, "0 - Outline", 0xFFE6EDF3, 2.0f, LineStyle.SOLID),
        CadLayer(DIMENSIONS, "DIM - Dimensions", 0xFF34D399, 1.3f, LineStyle.SOLID),
        CadLayer(CENTER, "CL - Centerlines", 0xFFFB7185, 1.2f, LineStyle.CENTER),
        CadLayer(HIDDEN, "HID - Hidden", 0xFFA78BFA, 1.3f, LineStyle.DASHED),
        CadLayer(TEXT, "TEXT - Annotations", 0xFFFDE68A, 1.4f, LineStyle.SOLID),
        CadLayer(TOOLPATH, "TOOL - CNC Path", 0xFF38BDF8, 1.8f, LineStyle.DASHED),
        CadLayer(ELECTRICAL, "ELEC - Schematic", 0xFFF59E0B, 1.8f, LineStyle.SOLID)
    )
}

sealed class CadEntity {
    abstract val id: String
    abstract val layerId: String

    data class Line(
        override val id: String = newId(),
        override val layerId: String = DefaultLayers.OUTLINE,
        val start: CadPoint,
        val end: CadPoint
    ) : CadEntity() {
        val length: Double get() = start.distanceTo(end)
    }

    data class Rectangle(
        override val id: String = newId(),
        override val layerId: String = DefaultLayers.OUTLINE,
        val p1: CadPoint,
        val p2: CadPoint
    ) : CadEntity() {
        val minX: Double get() = minOf(p1.x, p2.x)
        val maxX: Double get() = maxOf(p1.x, p2.x)
        val minY: Double get() = minOf(p1.y, p2.y)
        val maxY: Double get() = maxOf(p1.y, p2.y)
        val width: Double get() = maxX - minX
        val height: Double get() = maxY - minY
        fun corners(): List<CadPoint> = listOf(
            CadPoint(minX, minY),
            CadPoint(maxX, minY),
            CadPoint(maxX, maxY),
            CadPoint(minX, maxY)
        )
    }

    data class Circle(
        override val id: String = newId(),
        override val layerId: String = DefaultLayers.OUTLINE,
        val center: CadPoint,
        val radius: Double
    ) : CadEntity()

    data class Arc(
        override val id: String = newId(),
        override val layerId: String = DefaultLayers.OUTLINE,
        val center: CadPoint,
        val radius: Double,
        val startAngleDeg: Double,
        val sweepAngleDeg: Double
    ) : CadEntity() {
        val startPoint: CadPoint
            get() {
                val rad = startAngleDeg * PI / 180.0
                return CadPoint(center.x + radius * cos(rad), center.y + radius * sin(rad))
            }
        val endPoint: CadPoint
            get() {
                val rad = (startAngleDeg + sweepAngleDeg) * PI / 180.0
                return CadPoint(center.x + radius * cos(rad), center.y + radius * sin(rad))
            }
    }

    data class Polyline(
        override val id: String = newId(),
        override val layerId: String = DefaultLayers.OUTLINE,
        val points: List<CadPoint>,
        val closed: Boolean = false
    ) : CadEntity()

    data class Dimension(
        override val id: String = newId(),
        override val layerId: String = DefaultLayers.DIMENSIONS,
        val p1: CadPoint,
        val p2: CadPoint,
        val offset: Double = 10.0,
        val labelOverride: String? = null
    ) : CadEntity() {
        val distance: Double get() = p1.distanceTo(p2)
    }

    data class TextLabel(
        override val id: String = newId(),
        override val layerId: String = DefaultLayers.TEXT,
        val position: CadPoint,
        val text: String,
        val heightMm: Double = 5.0,
        val rotationDeg: Double = 0.0
    ) : CadEntity()

    companion object {
        fun newId(): String = UUID.randomUUID().toString().take(8)
    }
}

enum class CadTool(val shortName: String, val hint: String) {
    SELECT("Select", "Tap to select, drag to move"),
    PAN("Pan", "Drag to pan, pinch to zoom"),
    LINE("Line", "Tap start & end points"),
    RECT("Rect", "Tap two opposite corners"),
    CIRCLE("Circle", "Tap center, then radius point"),
    ARC("Arc", "Tap center, start & end angle"),
    POLY("Poly", "Tap vertices, press Done to finish"),
    DIM("Dim", "Tap two points to dimension"),
    TEXT("Text", "Tap position to place label"),
    MEASURE("Measure", "Tap two points to inspect distance"),
    ERASE("Erase", "Tap any entity to remove")
}

enum class SnapType(val label: String) {
    ENDPOINT("END"),
    MIDPOINT("MID"),
    CENTER("CEN"),
    QUADRANT("QUAD"),
    INTERSECTION("INT"),
    PERPENDICULAR("PERP"),
    GRID("GRID")
}

data class SnapSettings(
    val endpoint: Boolean = true,
    val midpoint: Boolean = true,
    val center: Boolean = true,
    val quadrant: Boolean = true,
    val intersection: Boolean = true,
    val perpendicular: Boolean = true,
    val polarTracking: Boolean = true,
    val polarStepDeg: Double = 45.0
)

data class SnapResult(
    val point: CadPoint,
    val type: SnapType
)

data class CadBounds(
    val minX: Double,
    val minY: Double,
    val maxX: Double,
    val maxY: Double
) {
    val width: Double get() = (maxX - minX).coerceAtLeast(1.0)
    val height: Double get() = (maxY - minY).coerceAtLeast(1.0)
    val centerX: Double get() = (minX + maxX) / 2.0
    val centerY: Double get() = (minY + maxY) / 2.0
}

data class CadDocument(
    val name: String = "Untitled Drawing",
    val entities: List<CadEntity> = emptyList(),
    val layers: List<CadLayer> = DefaultLayers.createAll(),
    val units: UnitSystem = UnitSystem.MM,
    val gridSpacing: Double = 10.0
) {
    fun layerById(id: String): CadLayer =
        layers.firstOrNull { it.id == id } ?: layers.firstOrNull() ?: DefaultLayers.createAll().first()
}

data class MeasurementReadout(
    val p1: CadPoint,
    val p2: CadPoint,
    val distance: Double,
    val deltaX: Double,
    val deltaY: Double,
    val angleDeg: Double
)
