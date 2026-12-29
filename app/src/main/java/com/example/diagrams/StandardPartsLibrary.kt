package com.example.diagrams

import com.example.cad.CadDocument
import com.example.cad.CadEntity
import com.example.cad.CadPoint
import com.example.cad.DefaultLayers
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class PartCategory(val label: String) {
    ALL("All"),
    GEARS("Gears"),
    BEARINGS("Bearings"),
    FASTENERS("Fasteners"),
    PROFILES("Profiles")
}

data class StandardPart(
    val id: String,
    val name: String,
    val spec: String,
    val category: PartCategory,
    val buildEntities: () -> List<CadEntity>
) {
    fun buildPreviewDocument(): CadDocument = CadDocument(
        name = name,
        entities = buildEntities(),
        layers = DefaultLayers.createAll()
    )
}

object StandardPartsLibrary {

    val all: List<StandardPart> = listOf(
        // ---- GEARS ----
        StandardPart("gear_12t_m3", "Spur Gear 12T", "Mod 3 · OD Ø42 · Bore Ø12", PartCategory.GEARS) {
            buildSpurGearEntities(teeth = 12, module = 3.0, boreRadius = 6.0, withKeyway = true)
        },
        StandardPart("gear_20t_m25", "Spur Gear 20T", "Mod 2.5 · OD Ø55 · Bore Ø14", PartCategory.GEARS) {
            buildSpurGearEntities(teeth = 20, module = 2.5, boreRadius = 7.0, withKeyway = true)
        },
        StandardPart("gear_24t_m2", "Spur Gear 24T", "Mod 2 · OD Ø52 · Hub Ø28", PartCategory.GEARS) {
            buildSpurGearEntities(teeth = 24, module = 2.0, boreRadius = 6.5, withKeyway = true, hubRadius = 14.0)
        },
        StandardPart("gear_ring_18t", "Internal Ring Gear", "18T · OD Ø66 · PCD Ø48", PartCategory.GEARS) {
            buildInternalRingGear(teeth = 18, rInner = 21.0, rRoot = 26.0, rOuter = 33.0)
        },

        // ---- BEARINGS ----
        StandardPart("brg_608", "Bearing 608-ZZ", "Ø8 ID × Ø22 OD × 7 balls", PartCategory.BEARINGS) {
            buildBallBearing(innerR = 4.0, outerR = 11.0, ballCount = 7)
        },
        StandardPart("brg_6204", "Bearing 6204-2RS", "Ø20 ID × Ø47 OD × 8 balls", PartCategory.BEARINGS) {
            buildBallBearing(innerR = 10.0, outerR = 23.5, ballCount = 8)
        },
        StandardPart("brg_6205", "Bearing 6205-2RS", "Ø25 ID × Ø52 OD × 9 balls", PartCategory.BEARINGS) {
            buildBallBearing(innerR = 12.5, outerR = 26.0, ballCount = 9)
        },
        StandardPart("brg_ucp204", "Pillow Block UCP204", "Ø20 shaft · 127×38 base", PartCategory.BEARINGS) {
            buildPillowBlock(boreR = 10.0, baseW = 64.0, baseH = 12.0, holeOffset = 24.0)
        },

        // ---- FASTENERS ----
        StandardPart("bolt_m8_hex_top", "Hex Bolt M8 (Top)", "ISO 4017 · AF 13mm", PartCategory.FASTENERS) {
            buildHexTopView(acrossFlats = 13.0, boreR = 4.0, washerR = 0.0)
        },
        StandardPart("bolt_m12_hex_top", "Hex Bolt M12 (Top)", "ISO 4017 · AF 19mm", PartCategory.FASTENERS) {
            buildHexTopView(acrossFlats = 19.0, boreR = 6.0, washerR = 0.0)
        },
        StandardPart("nut_m10_hex", "Hex Nut M10", "ISO 4032 · AF 17mm · Ø10", PartCategory.FASTENERS) {
            buildHexTopView(acrossFlats = 17.0, boreR = 5.0, washerR = 0.0, showThreadDash = true)
        },
        StandardPart("washer_m10", "Flat Washer M10", "ISO 7089 · Ø10.5 ID × Ø20 OD", PartCategory.FASTENERS) {
            buildWasher(innerR = 5.25, outerR = 10.0)
        },
        StandardPart("shcs_m8_side", "Socket Cap M8×30", "ISO 4762 · Side Elevation", PartCategory.FASTENERS) {
            buildSocketCapSide(headW = 13.0, headH = 8.0, shankD = 8.0, shankL = 30.0)
        },
        StandardPart("bolt_m10_side", "Hex Bolt M10×40", "ISO 4017 · Side Elevation", PartCategory.FASTENERS) {
            buildHexBoltSide(headW = 17.0, headH = 6.4, shankD = 10.0, shankL = 40.0)
        },

        // ---- STRUCTURAL PROFILES ----
        StandardPart("prof_ipe100", "I-Beam IPE 100", "H100 × W55 × t4.1/5.7", PartCategory.PROFILES) {
            buildIBeam(height = 100.0, width = 55.0, webT = 5.0, flangeT = 7.0)
        },
        StandardPart("prof_upn100", "C-Channel UPN 100", "H100 × W50 × t6/8.5", PartCategory.PROFILES) {
            buildCChannel(height = 100.0, width = 50.0, webT = 6.0, flangeT = 8.5)
        },
        StandardPart("prof_l50x50", "Angle L 50×50×6", "Equal Leg Steel Angle", PartCategory.PROFILES) {
            buildLAngle(legW = 50.0, legH = 50.0, thickness = 6.0)
        },
        StandardPart("prof_rhs60x40", "RHS Tube 60×40×4", "Rectangular Hollow Section", PartCategory.PROFILES) {
            buildHollowRect(width = 60.0, height = 40.0, wall = 4.0)
        },
        StandardPart("prof_shs50x50", "SHS Tube 50×50×4", "Square Hollow Section", PartCategory.PROFILES) {
            buildHollowRect(width = 50.0, height = 50.0, wall = 4.0)
        },
        StandardPart("prof_t60x60", "T-Section T 60×60×6", "Structural Tee Profile", PartCategory.PROFILES) {
            buildTSection(width = 60.0, height = 60.0, thickness = 6.0)
        }
    )

    private fun buildSpurGearEntities(
        teeth: Int,
        module: Double,
        boreRadius: Double,
        withKeyway: Boolean,
        hubRadius: Double? = null
    ): List<CadEntity> {
        val e = mutableListOf<CadEntity>()
        val rPitch = (teeth * module) / 2.0
        val rTip = rPitch + module
        val rRoot = (rPitch - 1.25 * module).coerceAtLeast(boreRadius + 3.0)
        val pts = mutableListOf<CadPoint>()
        val step = (2.0 * PI) / teeth
        for (i in 0 until teeth) {
            val base = i * step
            pts.add(CadPoint(rRoot * cos(base + step * 0.06), rRoot * sin(base + step * 0.06)))
            pts.add(CadPoint(rTip * cos(base + step * 0.24), rTip * sin(base + step * 0.24)))
            pts.add(CadPoint(rTip * cos(base + step * 0.46), rTip * sin(base + step * 0.46)))
            pts.add(CadPoint(rRoot * cos(base + step * 0.64), rRoot * sin(base + step * 0.64)))
        }
        e.add(CadEntity.Polyline(layerId = DefaultLayers.OUTLINE, points = pts, closed = true))
        e.add(CadEntity.Circle(layerId = DefaultLayers.CENTER, center = CadPoint(0.0, 0.0), radius = rPitch))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = boreRadius))
        hubRadius?.let {
            e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = it))
        }
        if (withKeyway) {
            val kw = (boreRadius * 0.35).coerceAtLeast(1.8)
            e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(-kw, boreRadius * 0.85), p2 = CadPoint(kw, boreRadius + kw * 1.1)))
        }
        val cLen = rTip + 5.0
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-cLen, 0.0), end = CadPoint(cLen, 0.0)))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -cLen), end = CadPoint(0.0, cLen)))
        return e
    }

    private fun buildInternalRingGear(teeth: Int, rInner: Double, rRoot: Double, rOuter: Double): List<CadEntity> {
        val e = mutableListOf<CadEntity>()
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = rOuter))
        val pts = mutableListOf<CadPoint>()
        val step = (2.0 * PI) / teeth
        for (i in 0 until teeth) {
            val base = i * step
            pts.add(CadPoint(rRoot * cos(base + step * 0.05), rRoot * sin(base + step * 0.05)))
            pts.add(CadPoint(rInner * cos(base + step * 0.22), rInner * sin(base + step * 0.22)))
            pts.add(CadPoint(rInner * cos(base + step * 0.45), rInner * sin(base + step * 0.45)))
            pts.add(CadPoint(rRoot * cos(base + step * 0.62), rRoot * sin(base + step * 0.62)))
        }
        e.add(CadEntity.Polyline(layerId = DefaultLayers.OUTLINE, points = pts, closed = true))
        e.add(CadEntity.Circle(layerId = DefaultLayers.CENTER, center = CadPoint(0.0, 0.0), radius = (rInner + rRoot) / 2.0))
        val cLen = rOuter + 5.0
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-cLen, 0.0), end = CadPoint(cLen, 0.0)))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -cLen), end = CadPoint(0.0, cLen)))
        return e
    }

    private fun buildBallBearing(innerR: Double, outerR: Double, ballCount: Int): List<CadEntity> {
        val e = mutableListOf<CadEntity>()
        val thickness = (outerR - innerR) * 0.24
        val innerRaceOuter = innerR + thickness
        val outerRaceInner = outerR - thickness
        val pcd = (innerRaceOuter + outerRaceInner) / 2.0
        val ballR = (outerRaceInner - innerRaceOuter) / 2.0 * 0.92

        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = outerR))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = outerRaceInner))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = innerRaceOuter))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = innerR))
        e.add(CadEntity.Circle(layerId = DefaultLayers.CENTER, center = CadPoint(0.0, 0.0), radius = pcd))

        for (i in 0 until ballCount) {
            val a = i * (2.0 * PI) / ballCount
            e.add(CadEntity.Circle(layerId = DefaultLayers.TOOLPATH, center = CadPoint(pcd * cos(a), pcd * sin(a)), radius = ballR))
        }
        val cLen = outerR + 5.0
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-cLen, 0.0), end = CadPoint(cLen, 0.0)))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -cLen), end = CadPoint(0.0, cLen)))
        return e
    }

    private fun buildPillowBlock(boreR: Double, baseW: Double, baseH: Double, holeOffset: Double): List<CadEntity> {
        val e = mutableListOf<CadEntity>()
        val halfW = baseW / 2.0
        val cy = baseH + boreR + 6.0
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(-halfW, 0.0), p2 = CadPoint(halfW, baseH)))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, cy), radius = boreR))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, cy), radius = boreR + 7.5))
        e.add(CadEntity.Line(layerId = DefaultLayers.OUTLINE, start = CadPoint(-boreR - 7.5, cy), end = CadPoint(-halfW + 6.0, baseH)))
        e.add(CadEntity.Line(layerId = DefaultLayers.OUTLINE, start = CadPoint(boreR + 7.5, cy), end = CadPoint(halfW - 6.0, baseH)))
        e.add(CadEntity.Line(layerId = DefaultLayers.HIDDEN, start = CadPoint(-holeOffset, 0.0), end = CadPoint(-holeOffset, baseH)))
        e.add(CadEntity.Line(layerId = DefaultLayers.HIDDEN, start = CadPoint(holeOffset, 0.0), end = CadPoint(holeOffset, baseH)))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-boreR - 14.0, cy), end = CadPoint(boreR + 14.0, cy)))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -4.0), end = CadPoint(0.0, cy + boreR + 12.0)))
        return e
    }

    private fun buildHexTopView(acrossFlats: Double, boreR: Double, washerR: Double, showThreadDash: Boolean = false): List<CadEntity> {
        val e = mutableListOf<CadEntity>()
        val rCorner = acrossFlats / cos(PI / 6.0) / 2.0
        val pts = (0..5).map { i ->
            val a = i * PI / 3.0
            CadPoint(rCorner * cos(a), rCorner * sin(a))
        }
        e.add(CadEntity.Polyline(layerId = DefaultLayers.OUTLINE, points = pts, closed = true))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = acrossFlats / 2.0))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = boreR))
        if (showThreadDash) {
            e.add(CadEntity.Circle(layerId = DefaultLayers.HIDDEN, center = CadPoint(0.0, 0.0), radius = boreR * 1.18))
        }
        if (washerR > 0.0) {
            e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = washerR))
        }
        val cLen = rCorner + 4.0
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-cLen, 0.0), end = CadPoint(cLen, 0.0)))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -cLen), end = CadPoint(0.0, cLen)))
        return e
    }

    private fun buildWasher(innerR: Double, outerR: Double): List<CadEntity> = listOf(
        CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = outerR),
        CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = innerR),
        CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-(outerR + 4.0), 0.0), end = CadPoint(outerR + 4.0, 0.0)),
        CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -(outerR + 4.0)), end = CadPoint(0.0, outerR + 4.0))
    )

    private fun buildSocketCapSide(headW: Double, headH: Double, shankD: Double, shankL: Double): List<CadEntity> {
        val e = mutableListOf<CadEntity>()
        val hr = headW / 2.0
        val sr = shankD / 2.0
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(-hr, shankL), p2 = CadPoint(hr, shankL + headH)))
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(-sr, 0.0), p2 = CadPoint(sr, shankL)))
        // Internal hex socket depth dashed
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.HIDDEN, p1 = CadPoint(-sr * 0.72, shankL + headH * 0.42), p2 = CadPoint(sr * 0.72, shankL + headH)))
        // Thread runout lines
        e.add(CadEntity.Line(layerId = DefaultLayers.HIDDEN, start = CadPoint(-sr * 0.85, 0.0), end = CadPoint(-sr * 0.85, shankL * 0.72)))
        e.add(CadEntity.Line(layerId = DefaultLayers.HIDDEN, start = CadPoint(sr * 0.85, 0.0), end = CadPoint(sr * 0.85, shankL * 0.72)))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -4.0), end = CadPoint(0.0, shankL + headH + 4.0)))
        return e
    }

    private fun buildHexBoltSide(headW: Double, headH: Double, shankD: Double, shankL: Double): List<CadEntity> {
        val e = mutableListOf<CadEntity>()
        val hr = headW / 2.0
        val sr = shankD / 2.0
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(-hr, shankL), p2 = CadPoint(hr, shankL + headH)))
        e.add(CadEntity.Line(layerId = DefaultLayers.OUTLINE, start = CadPoint(-hr * 0.5, shankL), end = CadPoint(-hr * 0.5, shankL + headH)))
        e.add(CadEntity.Line(layerId = DefaultLayers.OUTLINE, start = CadPoint(hr * 0.5, shankL), end = CadPoint(hr * 0.5, shankL + headH)))
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(-sr, 0.0), p2 = CadPoint(sr, shankL)))
        e.add(CadEntity.Line(layerId = DefaultLayers.HIDDEN, start = CadPoint(-sr * 0.84, 0.0), end = CadPoint(-sr * 0.84, shankL * 0.65)))
        e.add(CadEntity.Line(layerId = DefaultLayers.HIDDEN, start = CadPoint(sr * 0.84, 0.0), end = CadPoint(sr * 0.84, shankL * 0.65)))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -4.0), end = CadPoint(0.0, shankL + headH + 4.0)))
        return e
    }

    private fun buildIBeam(height: Double, width: Double, webT: Double, flangeT: Double): List<CadEntity> {
        val hw = width / 2.0
        val hh = height / 2.0
        val hwt = webT / 2.0
        val pts = listOf(
            CadPoint(-hw, -hh), CadPoint(hw, -hh),
            CadPoint(hw, -hh + flangeT), CadPoint(hwt, -hh + flangeT),
            CadPoint(hwt, hh - flangeT), CadPoint(hw, hh - flangeT),
            CadPoint(hw, hh), CadPoint(-hw, hh),
            CadPoint(-hw, hh - flangeT), CadPoint(-hwt, hh - flangeT),
            CadPoint(-hwt, -hh + flangeT), CadPoint(-hw, -hh + flangeT)
        )
        return listOf(
            CadEntity.Polyline(layerId = DefaultLayers.OUTLINE, points = pts, closed = true),
            CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-(hw + 8.0), 0.0), end = CadPoint(hw + 8.0, 0.0)),
            CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -(hh + 8.0)), end = CadPoint(0.0, hh + 8.0))
        )
    }

    private fun buildCChannel(height: Double, width: Double, webT: Double, flangeT: Double): List<CadEntity> {
        val hh = height / 2.0
        val hw = width / 2.0
        val pts = listOf(
            CadPoint(-hw, -hh), CadPoint(hw, -hh),
            CadPoint(hw, -hh + flangeT), CadPoint(-hw + webT, -hh + flangeT),
            CadPoint(-hw + webT, hh - flangeT), CadPoint(hw, hh - flangeT),
            CadPoint(hw, hh), CadPoint(-hw, hh)
        )
        return listOf(
            CadEntity.Polyline(layerId = DefaultLayers.OUTLINE, points = pts, closed = true),
            CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-(hw + 6.0), 0.0), end = CadPoint(hw + 6.0, 0.0))
        )
    }

    private fun buildLAngle(legW: Double, legH: Double, thickness: Double): List<CadEntity> {
        val pts = listOf(
            CadPoint(0.0, 0.0), CadPoint(legW, 0.0),
            CadPoint(legW, thickness), CadPoint(thickness, thickness),
            CadPoint(thickness, legH), CadPoint(0.0, legH)
        )
        return listOf(CadEntity.Polyline(layerId = DefaultLayers.OUTLINE, points = pts, closed = true))
    }

    private fun buildHollowRect(width: Double, height: Double, wall: Double): List<CadEntity> {
        val hw = width / 2.0
        val hh = height / 2.0
        return listOf(
            CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(-hw, -hh), p2 = CadPoint(hw, hh)),
            CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(-hw + wall, -hh + wall), p2 = CadPoint(hw - wall, hh - wall)),
            CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-(hw + 6.0), 0.0), end = CadPoint(hw + 6.0, 0.0)),
            CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -(hh + 6.0)), end = CadPoint(0.0, hh + 6.0))
        )
    }

    private fun buildTSection(width: Double, height: Double, thickness: Double): List<CadEntity> {
        val hw = width / 2.0
        val ht = thickness / 2.0
        val pts = listOf(
            CadPoint(-ht, 0.0), CadPoint(ht, 0.0),
            CadPoint(ht, height - thickness), CadPoint(hw, height - thickness),
            CadPoint(hw, height), CadPoint(-hw, height),
            CadPoint(-hw, height - thickness), CadPoint(-ht, height - thickness)
        )
        return listOf(
            CadEntity.Polyline(layerId = DefaultLayers.OUTLINE, points = pts, closed = true),
            CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -5.0), end = CadPoint(0.0, height + 5.0))
        )
    }
}
