package com.example.cnc

import com.example.cad.CadDocument
import com.example.cad.CadEntity
import com.example.cad.UnitSystem
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class CncMaterialPreset(
    val name: String,
    val surfaceSpeedMMin: Double,
    val chipLoadMmTooth: Double,
    val maxStepdownFactor: Double
)

object CncGenerators {
    private fun f(v: Double): String = String.format(Locale.US, "%.3f", v).trimEnd('0').trimEnd('.').ifEmpty { "0" }

    val materialPresets = listOf(
        CncMaterialPreset("Aluminum 6061", 180.0, 0.06, 0.50),
        CncMaterialPreset("Mild Steel 1018", 90.0, 0.04, 0.25),
        CncMaterialPreset("Stainless 304", 55.0, 0.03, 0.15),
        CncMaterialPreset("Brass C360", 140.0, 0.05, 0.40),
        CncMaterialPreset("Hardwood / MDF", 250.0, 0.08, 0.80),
        CncMaterialPreset("Acrylic / PMMA", 150.0, 0.05, 0.45)
    )

    data class FeedSpeedResult(
        val rpm: Int,
        val feedMmMin: Int,
        val plungeMmMin: Int,
        val mrrCm3Min: Double
    )

    fun calculateFeedsAndSpeeds(
        toolDiaMm: Double,
        flutes: Int,
        surfaceSpeedMMin: Double,
        chipLoadMm: Double,
        depthOfCutMm: Double,
        widthOfCutMm: Double
    ): FeedSpeedResult {
        val d = toolDiaMm.coerceAtLeast(0.5)
        val z = flutes.coerceAtLeast(1)
        val rpm = ((1000.0 * surfaceSpeedMMin) / (PI * d)).coerceIn(500.0, 30000.0)
        val feed = (rpm * z * chipLoadMm).coerceAtLeast(50.0)
        val plunge = feed * 0.35
        val mrr = (depthOfCutMm * widthOfCutMm * feed) / 1000.0
        return FeedSpeedResult(rpm.toInt(), feed.toInt(), plunge.toInt(), mrr)
    }

    /**
     * Converts all visible 2D CAD geometry directly into runnable CNC milling/laser G-code.
     */
    fun generateFromCad(
        doc: CadDocument,
        safeZ: Double = 5.0,
        totalDepth: Double = 3.0,
        passDepth: Double = 1.5,
        feedRate: Double = 600.0,
        plungeRate: Double = 220.0,
        spindleRpm: Int = 14000
    ): String {
        val passes = ((totalDepth / passDepth.coerceAtLeast(0.2)).toInt() + if (totalDepth % passDepth > 0.01) 1 else 0).coerceAtLeast(1)
        val unitCode = if (doc.units == UnitSystem.MM) "G21" else "G20"
        return buildString {
            appendLine("(DraftForge CAD-to-CNC Export)")
            appendLine("(Drawing: ${doc.name})")
            appendLine("$unitCode ; ${if (doc.units == UnitSystem.MM) "Metric mm" else "Inches"}")
            appendLine("G90 G17 G40 G49")
            appendLine("G00 Z${f(safeZ)}")
            appendLine("M03 S$spindleRpm")
            appendLine()

            val visible = doc.entities.filter { doc.layerById(it.layerId).visible }
            if (visible.isEmpty()) {
                appendLine("(No visible CAD geometry found)")
            }

            for (p in 1..passes) {
                val zCut = -minOf(passDepth * p, totalDepth)
                appendLine("(--- Pass $p of $passes | Z=${f(zCut)} ---)")
                visible.forEachIndexed { idx, e ->
                    when (e) {
                        is CadEntity.Line -> {
                            appendLine("G00 X${f(e.start.x)} Y${f(e.start.y)}")
                            appendLine("G01 Z${f(zCut)} F${f(plungeRate)}")
                            appendLine("G01 X${f(e.end.x)} Y${f(e.end.y)} F${f(feedRate)}")
                            appendLine("G00 Z${f(safeZ)}")
                        }
                        is CadEntity.Rectangle -> {
                            val c = e.corners()
                            appendLine("(Rect #${idx + 1})")
                            appendLine("G00 X${f(c[0].x)} Y${f(c[0].y)}")
                            appendLine("G01 Z${f(zCut)} F${f(plungeRate)}")
                            appendLine("G01 X${f(c[1].x)} Y${f(c[1].y)} F${f(feedRate)}")
                            appendLine("G01 X${f(c[2].x)} Y${f(c[2].y)}")
                            appendLine("G01 X${f(c[3].x)} Y${f(c[3].y)}")
                            appendLine("G01 X${f(c[0].x)} Y${f(c[0].y)}")
                            appendLine("G00 Z${f(safeZ)}")
                        }
                        is CadEntity.Circle -> {
                            val sx = e.center.x + e.radius
                            val sy = e.center.y
                            appendLine("(Circle #${idx + 1} D=${f(e.radius * 2)})")
                            appendLine("G00 X${f(sx)} Y${f(sy)}")
                            appendLine("G01 Z${f(zCut)} F${f(plungeRate)}")
                            appendLine("G02 X${f(sx)} Y${f(sy)} I${f(-e.radius)} J0 F${f(feedRate)}")
                            appendLine("G00 Z${f(safeZ)}")
                        }
                        is CadEntity.Arc -> {
                            val sp = e.startPoint
                            val ep = e.endPoint
                            val iOff = e.center.x - sp.x
                            val jOff = e.center.y - sp.y
                            val gArc = if (e.sweepAngleDeg >= 0) "G03" else "G02"
                            appendLine("G00 X${f(sp.x)} Y${f(sp.y)}")
                            appendLine("G01 Z${f(zCut)} F${f(plungeRate)}")
                            appendLine("$gArc X${f(ep.x)} Y${f(ep.y)} I${f(iOff)} J${f(jOff)} F${f(feedRate)}")
                            appendLine("G00 Z${f(safeZ)}")
                        }
                        is CadEntity.Polyline -> {
                            if (e.points.size >= 2) {
                                appendLine("G00 X${f(e.points.first().x)} Y${f(e.points.first().y)}")
                                appendLine("G01 Z${f(zCut)} F${f(plungeRate)}")
                                e.points.drop(1).forEach { pt ->
                                    appendLine("G01 X${f(pt.x)} Y${f(pt.y)} F${f(feedRate)}")
                                }
                                if (e.closed) {
                                    appendLine("G01 X${f(e.points.first().x)} Y${f(e.points.first().y)}")
                                }
                                appendLine("G00 Z${f(safeZ)}")
                            }
                        }
                        is CadEntity.Dimension, is CadEntity.TextLabel -> Unit
                    }
                }
            }

            appendLine()
            appendLine("M05")
            appendLine("G00 Z${f(safeZ + 10.0)}")
            appendLine("G00 X0 Y0")
            appendLine("M30")
        }
    }

    fun generateRectPocket(
        width: Double,
        height: Double,
        totalDepth: Double,
        stepDown: Double,
        toolDia: Double,
        stepOverPct: Double = 55.0,
        feedRate: Double = 800.0,
        rpm: Int = 16000
    ): String {
        val toolR = toolDia / 2.0
        val step = (toolDia * (stepOverPct / 100.0)).coerceAtLeast(0.5)
        val halfW = (width / 2.0 - toolR).coerceAtLeast(0.5)
        val halfH = (height / 2.0 - toolR).coerceAtLeast(0.5)
        val passes = ((totalDepth / stepDown.coerceAtLeast(0.2)).toInt() + if (totalDepth % stepDown > 0.01) 1 else 0).coerceAtLeast(1)

        return buildString {
            appendLine("(Rectangular Pocket ${f(width)}x${f(height)}mm Depth ${f(totalDepth)}mm)")
            appendLine("(Tool: ${f(toolDia)}mm Endmill)")
            appendLine("G21 G90 G17")
            appendLine("G00 Z10")
            appendLine("M03 S$rpm")
            for (p in 1..passes) {
                val z = -minOf(p * stepDown, totalDepth)
                appendLine("(Pass $p Z=${f(z)})")
                appendLine("G00 X0 Y0")
                appendLine("G01 Z${f(z)} F${f(feedRate * 0.35)}")
                var cur = step
                while (cur < maxOf(halfW, halfH)) {
                    val x = minOf(cur, halfW)
                    val y = minOf(cur, halfH)
                    appendLine("G01 X${f(x)} Y${f(-y)} F${f(feedRate)}")
                    appendLine("G01 X${f(x)} Y${f(y)}")
                    appendLine("G01 X${f(-x)} Y${f(y)}")
                    appendLine("G01 X${f(-x)} Y${f(-y)}")
                    appendLine("G01 X${f(x)} Y${f(-y)}")
                    cur += step
                }
                appendLine("G01 X${f(halfW)} Y${f(-halfH)} F${f(feedRate)}")
                appendLine("G01 X${f(halfW)} Y${f(halfH)}")
                appendLine("G01 X${f(-halfW)} Y${f(halfH)}")
                appendLine("G01 X${f(-halfW)} Y${f(-halfH)}")
                appendLine("G01 X${f(halfW)} Y${f(-halfH)}")
                appendLine("G00 Z5")
            }
            appendLine("M05")
            appendLine("G00 Z15")
            appendLine("G00 X0 Y0")
            appendLine("M30")
        }
    }

    fun generateBoltCircle(
        pcdDia: Double,
        holeCount: Int,
        depth: Double,
        peckDepth: Double = 2.0,
        startAngleDeg: Double = 0.0,
        feedRate: Double = 300.0,
        rpm: Int = 6000
    ): String {
        val r = pcdDia / 2.0
        val count = holeCount.coerceIn(2, 36)
        return buildString {
            appendLine("(Bolt Circle / PCD Drilling)")
            appendLine("(PCD: Ø${f(pcdDia)}mm | Holes: $count | Depth: ${f(depth)}mm)")
            appendLine("G21 G90 G17")
            appendLine("G00 Z10")
            appendLine("M03 S$rpm")
            for (i in 0 until count) {
                val ang = (startAngleDeg + (360.0 / count) * i) * PI / 180.0
                val hx = r * cos(ang)
                val hy = r * sin(ang)
                appendLine("(Hole ${i + 1} @ ${f(startAngleDeg + 360.0 / count * i)} deg)")
                appendLine("G00 X${f(hx)} Y${f(hy)}")
                appendLine("G00 Z2")
                var curZ = -peckDepth
                while (curZ > -depth) {
                    appendLine("G01 Z${f(curZ)} F${f(feedRate)}")
                    appendLine("G00 Z2")
                    curZ -= peckDepth
                }
                appendLine("G01 Z${f(-depth)} F${f(feedRate)}")
                appendLine("G00 Z10")
            }
            appendLine("M05")
            appendLine("G00 X0 Y0")
            appendLine("M30")
        }
    }

    fun generateFacing(
        stockWidth: Double,
        stockHeight: Double,
        depth: Double,
        toolDia: Double,
        feedRate: Double = 1000.0,
        rpm: Int = 14000
    ): String {
        val step = (toolDia * 0.7).coerceAtLeast(1.0)
        val leadIn = toolDia * 0.6
        return buildString {
            appendLine("(Zigzag Facing ${f(stockWidth)}x${f(stockHeight)}mm)")
            appendLine("G21 G90 G17")
            appendLine("G00 Z10")
            appendLine("M03 S$rpm")
            appendLine("G00 X${f(-leadIn)} Y0")
            appendLine("G01 Z${f(-depth)} F${f(feedRate * 0.4)}")
            var y = 0.0
            var forward = true
            while (y <= stockHeight + 0.01) {
                val clampedY = minOf(y, stockHeight)
                val targetX = if (forward) stockWidth + leadIn else -leadIn
                appendLine("G01 X${f(targetX)} Y${f(clampedY)} F${f(feedRate)}")
                forward = !forward
                y += step
                if (y <= stockHeight + 0.01) {
                    appendLine("G01 Y${f(minOf(y, stockHeight))}")
                }
            }
            appendLine("G00 Z15")
            appendLine("M05")
            appendLine("G00 X0 Y0")
            appendLine("M30")
        }
    }

    fun generateCircularContour(
        diameter: Double,
        depth: Double,
        stepDown: Double,
        toolDia: Double,
        feedRate: Double = 700.0,
        rpm: Int = 15000
    ): String {
        val r = (diameter / 2.0 + toolDia / 2.0).coerceAtLeast(1.0)
        val passes = ((depth / stepDown.coerceAtLeast(0.2)).toInt() + if (depth % stepDown > 0.01) 1 else 0).coerceAtLeast(1)
        return buildString {
            appendLine("(Circular Outside Profile Ø${f(diameter)}mm)")
            appendLine("(Tool Dia: ${f(toolDia)}mm | Offset R=${f(r)}mm)")
            appendLine("G21 G90 G17")
            appendLine("G00 Z10")
            appendLine("M03 S$rpm")
            appendLine("G00 X${f(r)} Y0")
            for (p in 1..passes) {
                val z = -minOf(p * stepDown, depth)
                appendLine("G01 Z${f(z)} F${f(feedRate * 0.35)}")
                appendLine("G03 X${f(r)} Y0 I${f(-r)} J0 F${f(feedRate)}")
            }
            appendLine("G00 Z15")
            appendLine("M05")
            appendLine("G00 X0 Y0")
            appendLine("M30")
        }
    }

    fun generateSlot(
        length: Double,
        width: Double,
        depth: Double,
        stepDown: Double,
        toolDia: Double,
        feedRate: Double = 650.0,
        rpm: Int = 16000
    ): String {
        val halfLen = (length / 2.0 - toolDia / 2.0).coerceAtLeast(1.0)
        val slotR = ((width - toolDia) / 2.0).coerceAtLeast(0.0)
        val passes = ((depth / stepDown.coerceAtLeast(0.2)).toInt() + if (depth % stepDown > 0.01) 1 else 0).coerceAtLeast(1)
        return buildString {
            appendLine("(Keyway Slot ${f(length)}x${f(width)}mm Depth ${f(depth)}mm)")
            appendLine("G21 G90 G17")
            appendLine("G00 Z10")
            appendLine("M03 S$rpm")
            for (p in 1..passes) {
                val z = -minOf(p * stepDown, depth)
                appendLine("(Pass $p Z=${f(z)})")
                if (slotR < 0.2) {
                    appendLine("G00 X${f(-halfLen)} Y0")
                    appendLine("G01 Z${f(z)} F${f(feedRate * 0.35)}")
                    appendLine("G01 X${f(halfLen)} Y0 F${f(feedRate)}")
                } else {
                    appendLine("G00 X${f(-halfLen)} Y${f(-slotR)}")
                    appendLine("G01 Z${f(z)} F${f(feedRate * 0.35)}")
                    appendLine("G01 X${f(halfLen)} Y${f(-slotR)} F${f(feedRate)}")
                    appendLine("G03 X${f(halfLen)} Y${f(slotR)} I0 J${f(slotR)}")
                    appendLine("G01 X${f(-halfLen)} Y${f(slotR)}")
                    appendLine("G03 X${f(-halfLen)} Y${f(-slotR)} I0 J${f(-slotR)}")
                }
                appendLine("G00 Z5")
            }
            appendLine("M05")
            appendLine("G00 Z15")
            appendLine("G00 X0 Y0")
            appendLine("M30")
        }
    }
}
