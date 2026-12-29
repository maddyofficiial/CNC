package com.example.diagrams

import com.example.cad.CadDocument
import com.example.cad.CadEntity
import com.example.cad.CadPoint
import com.example.cad.DefaultLayers
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class DiagramCategory(val label: String) {
    ALL("All"),
    MECHANICAL("Mechanical"),
    CNC("CNC"),
    ELECTRICAL("Electrical"),
    FLUID("Fluid"),
    FLOOR_PLAN("Floor Plan")
}

data class DiagramTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: DiagramCategory,
    val supportsCnc: Boolean,
    val buildDocument: () -> CadDocument
)

object DiagramTemplates {

    val all: List<DiagramTemplate> = listOf(
        DiagramTemplate(
            id = "ansi_flange",
            title = "ISO Mounting Flange",
            subtitle = "Ø120 OD, Ø88 PCD 6-bolt, Ø42 bore + centerlines & dims",
            category = DiagramCategory.MECHANICAL,
            supportsCnc = true,
            buildDocument = ::buildMountingFlange
        ),
        DiagramTemplate(
            id = "spur_gear",
            title = "CNC Spur Gear Profile",
            subtitle = "20-tooth profile, Ø20 keyed hub bore & pitch circle",
            category = DiagramCategory.CNC,
            supportsCnc = true,
            buildDocument = ::buildSpurGear
        ),
        DiagramTemplate(
            id = "l_bracket",
            title = "Gusset L-Bracket",
            subtitle = "110×80 slotted mounting plate with bend line & hole callouts",
            category = DiagramCategory.MECHANICAL,
            supportsCnc = true,
            buildDocument = ::buildBracketPlate
        ),
        DiagramTemplate(
            id = "cnc_router_bed",
            title = "3-Axis CNC Router Bed",
            subtitle = "600×400 T-slot table, spindle travel envelope & origin datum",
            category = DiagramCategory.CNC,
            supportsCnc = true,
            buildDocument = ::buildCncBed
        ),
        DiagramTemplate(
            id = "motor_starter",
            title = "3-Phase Motor Starter",
            subtitle = "IEC schematic: MCB, contactor K1, overload relay, start/stop",
            category = DiagramCategory.ELECTRICAL,
            supportsCnc = false,
            buildDocument = ::buildMotorStarterSchematic
        ),
        DiagramTemplate(
            id = "hydraulic_circuit",
            title = "Hydraulic Cylinder Circuit",
            subtitle = "Pump, relief valve, 4/3 DCV, double-acting actuator",
            category = DiagramCategory.FLUID,
            supportsCnc = false,
            buildDocument = ::buildHydraulicCircuit
        ),
        DiagramTemplate(
            id = "workshop_floorplan",
            title = "Machine Shop Floor Plan",
            subtitle = "CNC bay, workbench, electrical cabinet, door swing & dims",
            category = DiagramCategory.FLOOR_PLAN,
            supportsCnc = false,
            buildDocument = ::buildWorkshopFloorPlan
        ),
        DiagramTemplate(
            id = "weld_joint",
            title = "Fillet Weld T-Joint",
            subtitle = "Cross-section detail, bevel prep, weld beads & callout notes",
            category = DiagramCategory.MECHANICAL,
            supportsCnc = false,
            buildDocument = ::buildWeldJointDetail
        )
    )

    private fun buildMountingFlange(): CadDocument {
        val e = mutableListOf<CadEntity>()
        val od = 60.0
        val pcd = 44.0
        val bore = 21.0
        val hub = 30.0
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = od))
        e.add(CadEntity.Circle(layerId = DefaultLayers.HIDDEN, center = CadPoint(0.0, 0.0), radius = hub))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = bore))
        e.add(CadEntity.Circle(layerId = DefaultLayers.CENTER, center = CadPoint(0.0, 0.0), radius = pcd))
        // Cross centerlines
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-72.0, 0.0), end = CadPoint(72.0, 0.0)))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -72.0), end = CadPoint(0.0, 72.0)))
        // 6 bolt holes on PCD
        for (i in 0 until 6) {
            val a = i * 60.0 * PI / 180.0
            val hx = pcd * cos(a)
            val hy = pcd * sin(a)
            e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(hx, hy), radius = 5.5))
            e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(hx - 9.0, hy), end = CadPoint(hx + 9.0, hy)))
            e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(hx, hy - 9.0), end = CadPoint(hx, hy + 9.0)))
        }
        e.add(CadEntity.Dimension(p1 = CadPoint(-60.0, -60.0), p2 = CadPoint(60.0, -60.0), offset = -18.0, labelOverride = "Ø120.0"))
        e.add(CadEntity.Dimension(p1 = CadPoint(-44.0, 60.0), p2 = CadPoint(44.0, 60.0), offset = 15.0, labelOverride = "PCD Ø88.0"))
        e.add(CadEntity.TextLabel(position = CadPoint(-58.0, 82.0), text = "6x Ø11 THRU EQUALLY SPACED", heightMm = 4.2))
        e.add(CadEntity.TextLabel(position = CadPoint(-58.0, -88.0), text = "MAT: AL-6061-T6  |  SCALE 1:1", heightMm = 4.0))
        return CadDocument("ISO Mounting Flange", e, DefaultLayers.createAll())
    }

    private fun buildSpurGear(): CadDocument {
        val e = mutableListOf<CadEntity>()
        val teeth = 18
        val rRoot = 34.0
        val rPitch = 39.0
        val rTip = 44.0
        val pts = mutableListOf<CadPoint>()
        for (i in 0 until teeth) {
            val base = (i.toDouble() / teeth) * 2.0 * PI
            val step = (2.0 * PI) / teeth
            val angles = listOf(
                base + step * 0.05 to rRoot,
                base + step * 0.22 to rTip,
                base + step * 0.48 to rTip,
                base + step * 0.65 to rRoot
            )
            angles.forEach { (a, r) -> pts.add(CadPoint(r * cos(a), r * sin(a))) }
        }
        e.add(CadEntity.Polyline(layerId = DefaultLayers.OUTLINE, points = pts, closed = true))
        e.add(CadEntity.Circle(layerId = DefaultLayers.CENTER, center = CadPoint(0.0, 0.0), radius = rPitch))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = 12.0))
        // Keyway notch
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(-3.0, 10.5), p2 = CadPoint(3.0, 15.0)))
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(0.0, 0.0), radius = 24.0))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(-54.0, 0.0), end = CadPoint(54.0, 0.0)))
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, -54.0), end = CadPoint(0.0, 54.0)))
        e.add(CadEntity.Dimension(p1 = CadPoint(-44.0, -48.0), p2 = CadPoint(44.0, -48.0), offset = -12.0, labelOverride = "OD Ø88"))
        e.add(CadEntity.TextLabel(position = CadPoint(-42.0, 52.0), text = "Z=18T  MOD=4.3  KW 6x3", heightMm = 4.2))
        return CadDocument("CNC Spur Gear 18T", e, DefaultLayers.createAll())
    }

    private fun buildBracketPlate(): CadDocument {
        val e = mutableListOf<CadEntity>()
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(0.0, 0.0), p2 = CadPoint(110.0, 80.0)))
        // Bend line
        e.add(CadEntity.Line(layerId = DefaultLayers.HIDDEN, start = CadPoint(0.0, 38.0), end = CadPoint(110.0, 38.0)))
        // Corner holes
        listOf(
            CadPoint(16.0, 16.0), CadPoint(94.0, 16.0),
            CadPoint(16.0, 64.0), CadPoint(94.0, 64.0)
        ).forEach {
            e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = it, radius = 5.0))
            e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(it.x - 8.0, it.y), end = CadPoint(it.x + 8.0, it.y)))
            e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(it.x, it.y - 8.0), end = CadPoint(it.x, it.y + 8.0)))
        }
        // Center slot
        e.add(CadEntity.Line(layerId = DefaultLayers.OUTLINE, start = CadPoint(40.0, 22.0), end = CadPoint(70.0, 22.0)))
        e.add(CadEntity.Line(layerId = DefaultLayers.OUTLINE, start = CadPoint(40.0, 10.0), end = CadPoint(70.0, 10.0)))
        e.add(CadEntity.Arc(layerId = DefaultLayers.OUTLINE, center = CadPoint(40.0, 16.0), radius = 6.0, startAngleDeg = 90.0, sweepAngleDeg = 180.0))
        e.add(CadEntity.Arc(layerId = DefaultLayers.OUTLINE, center = CadPoint(70.0, 16.0), radius = 6.0, startAngleDeg = -90.0, sweepAngleDeg = 180.0))
        // Upper window cutout
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.TOOLPATH, p1 = CadPoint(36.0, 50.0), p2 = CadPoint(74.0, 70.0)))
        e.add(CadEntity.Dimension(p1 = CadPoint(0.0, 0.0), p2 = CadPoint(110.0, 0.0), offset = -14.0))
        e.add(CadEntity.Dimension(p1 = CadPoint(110.0, 0.0), p2 = CadPoint(110.0, 80.0), offset = 16.0))
        e.add(CadEntity.TextLabel(position = CadPoint(4.0, 41.0), text = "BEND 90° UP (R=3)", heightMm = 3.5))
        return CadDocument("Gusset L-Bracket", e, DefaultLayers.createAll())
    }

    private fun buildCncBed(): CadDocument {
        val e = mutableListOf<CadEntity>()
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(0.0, 0.0), p2 = CadPoint(300.0, 200.0)))
        // Work envelope dashed
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.TOOLPATH, p1 = CadPoint(20.0, 20.0), p2 = CadPoint(280.0, 180.0)))
        // T-slots horizontal
        for (y in listOf(40.0, 70.0, 100.0, 130.0, 160.0)) {
            e.add(CadEntity.Line(layerId = DefaultLayers.HIDDEN, start = CadPoint(0.0, y), end = CadPoint(300.0, y)))
        }
        // Origin datum
        e.add(CadEntity.Circle(layerId = DefaultLayers.CENTER, center = CadPoint(20.0, 20.0), radius = 6.0))
        e.add(CadEntity.TextLabel(position = CadPoint(28.0, 23.0), text = "G54 HOME (0,0)", heightMm = 6.0))
        e.add(CadEntity.Dimension(p1 = CadPoint(0.0, 0.0), p2 = CadPoint(300.0, 0.0), offset = -24.0, labelOverride = "600.0 (2:1)"))
        e.add(CadEntity.Dimension(p1 = CadPoint(300.0, 0.0), p2 = CadPoint(300.0, 200.0), offset = 26.0, labelOverride = "400.0"))
        e.add(CadEntity.TextLabel(position = CadPoint(90.0, 108.0), text = "CNC T-SLOT WORK TABLE", heightMm = 7.5))
        return CadDocument("3-Axis CNC Router Bed", e, DefaultLayers.createAll(), gridSpacing = 20.0)
    }

    private fun buildMotorStarterSchematic(): CadDocument {
        val e = mutableListOf<CadEntity>()
        val elec = DefaultLayers.ELECTRICAL
        // Bus lines L1, L2, L3
        e.add(CadEntity.Line(layerId = DefaultLayers.CENTER, start = CadPoint(0.0, 120.0), end = CadPoint(120.0, 120.0)))
        e.add(CadEntity.TextLabel(position = CadPoint(-16.0, 118.0), text = "L1/L2/L3", heightMm = 4.0))
        // 3 vertical phase lines
        listOf(25.0, 45.0, 65.0).forEach { x ->
            e.add(CadEntity.Line(layerId = elec, start = CadPoint(x, 120.0), end = CadPoint(x, 95.0)))
            // Breaker contact
            e.add(CadEntity.Line(layerId = elec, start = CadPoint(x - 4.0, 82.0), end = CadPoint(x, 95.0)))
            e.add(CadEntity.Line(layerId = elec, start = CadPoint(x, 82.0), end = CadPoint(x, 62.0)))
            // Contactor K1
            e.add(CadEntity.Line(layerId = elec, start = CadPoint(x - 4.0, 50.0), end = CadPoint(x, 62.0)))
            e.add(CadEntity.Line(layerId = elec, start = CadPoint(x, 50.0), end = CadPoint(x, 30.0)))
        }
        // Overload relay box
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(17.0, 32.0), p2 = CadPoint(73.0, 44.0)))
        e.add(CadEntity.TextLabel(position = CadPoint(78.0, 36.0), text = "OLR F1", heightMm = 4.0))
        e.add(CadEntity.TextLabel(position = CadPoint(78.0, 86.0), text = "MCB Q1", heightMm = 4.0))
        e.add(CadEntity.TextLabel(position = CadPoint(78.0, 54.0), text = "KM1", heightMm = 4.0))
        // 3-phase motor symbol
        e.add(CadEntity.Circle(layerId = DefaultLayers.OUTLINE, center = CadPoint(45.0, 14.0), radius = 16.0))
        e.add(CadEntity.TextLabel(position = CadPoint(36.0, 11.0), text = "M 3~", heightMm = 6.0))
        e.add(CadEntity.Line(layerId = elec, start = CadPoint(25.0, 30.0), end = CadPoint(34.0, 26.0)))
        e.add(CadEntity.Line(layerId = elec, start = CadPoint(65.0, 30.0), end = CadPoint(56.0, 26.0)))
        // Control coil branch
        e.add(CadEntity.Rectangle(layerId = elec, p1 = CadPoint(108.0, 50.0), p2 = CadPoint(122.0, 62.0)))
        e.add(CadEntity.Line(layerId = elec, start = CadPoint(115.0, 120.0), end = CadPoint(115.0, 62.0)))
        e.add(CadEntity.Line(layerId = elec, start = CadPoint(115.0, 50.0), end = CadPoint(115.0, 14.0)))
        e.add(CadEntity.TextLabel(position = CadPoint(110.0, 54.0), text = "K1", heightMm = 3.8))
        e.add(CadEntity.TextLabel(position = CadPoint(105.0, 7.0), text = "NEUTRAL", heightMm = 3.4))
        e.add(CadEntity.TextLabel(position = CadPoint(12.0, 134.0), text = "DOL 3-PHASE MOTOR STARTER", heightMm = 5.0))
        return CadDocument("3-Phase Motor Starter", e, DefaultLayers.createAll())
    }

    private fun buildHydraulicCircuit(): CadDocument {
        val e = mutableListOf<CadEntity>()
        val fl = DefaultLayers.TOOLPATH
        // Tank symbol
        e.add(CadEntity.Polyline(layerId = DefaultLayers.OUTLINE, points = listOf(CadPoint(10.0, 20.0), CadPoint(10.0, 5.0), CadPoint(34.0, 5.0), CadPoint(34.0, 20.0)), closed = false))
        // Pump circle
        e.add(CadEntity.Circle(layerId = fl, center = CadPoint(45.0, 25.0), radius = 10.0))
        e.add(CadEntity.TextLabel(position = CadPoint(41.0, 23.0), text = "P", heightMm = 5.0))
        e.add(CadEntity.Line(layerId = fl, start = CadPoint(22.0, 12.0), end = CadPoint(35.0, 25.0)))
        e.add(CadEntity.Line(layerId = fl, start = CadPoint(45.0, 35.0), end = CadPoint(45.0, 55.0)))
        // 4/3 Way DCV valve block
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(30.0, 55.0), p2 = CadPoint(90.0, 75.0)))
        e.add(CadEntity.Line(layerId = DefaultLayers.OUTLINE, start = CadPoint(50.0, 55.0), end = CadPoint(50.0, 75.0)))
        e.add(CadEntity.Line(layerId = DefaultLayers.OUTLINE, start = CadPoint(70.0, 55.0), end = CadPoint(70.0, 75.0)))
        e.add(CadEntity.TextLabel(position = CadPoint(35.0, 62.0), text = "A|B", heightMm = 4.0))
        e.add(CadEntity.TextLabel(position = CadPoint(55.0, 62.0), text = "DCV", heightMm = 4.0))
        e.add(CadEntity.TextLabel(position = CadPoint(75.0, 62.0), text = "P|T", heightMm = 4.0))
        // Cylinder lines
        e.add(CadEntity.Line(layerId = fl, start = CadPoint(42.0, 75.0), end = CadPoint(42.0, 100.0)))
        e.add(CadEntity.Line(layerId = fl, start = CadPoint(78.0, 75.0), end = CadPoint(78.0, 100.0)))
        // Double acting cylinder
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(32.0, 100.0), p2 = CadPoint(92.0, 122.0)))
        e.add(CadEntity.Line(layerId = DefaultLayers.OUTLINE, start = CadPoint(60.0, 100.0), end = CadPoint(60.0, 122.0)))
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(60.0, 108.0), p2 = CadPoint(126.0, 114.0)))
        e.add(CadEntity.TextLabel(position = CadPoint(18.0, 134.0), text = "HYDRAULIC ACTUATOR CIRCUIT", heightMm = 5.0))
        e.add(CadEntity.TextLabel(position = CadPoint(96.0, 62.0), text = "4/3 SOL", heightMm = 3.8))
        return CadDocument("Hydraulic Circuit", e, DefaultLayers.createAll())
    }

    private fun buildWorkshopFloorPlan(): CadDocument {
        val e = mutableListOf<CadEntity>()
        // Outer walls
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(0.0, 0.0), p2 = CadPoint(180.0, 120.0)))
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(4.0, 4.0), p2 = CadPoint(176.0, 116.0)))
        // CNC Mill bay
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.TOOLPATH, p1 = CadPoint(16.0, 56.0), p2 = CadPoint(78.0, 104.0)))
        e.add(CadEntity.TextLabel(position = CadPoint(26.0, 78.0), text = "CNC MILL", heightMm = 5.5))
        // Workbench
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(100.0, 86.0), p2 = CadPoint(164.0, 108.0)))
        e.add(CadEntity.TextLabel(position = CadPoint(108.0, 95.0), text = "WORKBENCH", heightMm = 4.8))
        // Electrical panel
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.ELECTRICAL, p1 = CadPoint(162.0, 26.0), p2 = CadPoint(175.0, 66.0)))
        e.add(CadEntity.TextLabel(position = CadPoint(132.0, 44.0), text = "PANEL", heightMm = 4.0))
        // Door swing arc
        e.add(CadEntity.Line(layerId = DefaultLayers.OUTLINE, start = CadPoint(68.0, 4.0), end = CadPoint(68.0, 26.0)))
        e.add(CadEntity.Arc(layerId = DefaultLayers.HIDDEN, center = CadPoint(68.0, 4.0), radius = 22.0, startAngleDeg = 0.0, sweepAngleDeg = 90.0))
        e.add(CadEntity.Dimension(p1 = CadPoint(0.0, 0.0), p2 = CadPoint(180.0, 0.0), offset = -14.0, labelOverride = "9000 mm"))
        e.add(CadEntity.Dimension(p1 = CadPoint(180.0, 0.0), p2 = CadPoint(180.0, 120.0), offset = 16.0, labelOverride = "6000 mm"))
        e.add(CadEntity.TextLabel(position = CadPoint(68.0, 126.0), text = "WORKSHOP BAY A1", heightMm = 5.5))
        return CadDocument("Workshop Floor Plan", e, DefaultLayers.createAll(), gridSpacing = 10.0)
    }

    private fun buildWeldJointDetail(): CadDocument {
        val e = mutableListOf<CadEntity>()
        // Base plate
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(0.0, 0.0), p2 = CadPoint(120.0, 16.0)))
        // Vertical web plate
        e.add(CadEntity.Rectangle(layerId = DefaultLayers.OUTLINE, p1 = CadPoint(52.0, 16.0), p2 = CadPoint(68.0, 82.0)))
        // Weld fillet triangles left & right
        e.add(CadEntity.Polyline(layerId = DefaultLayers.ELECTRICAL, points = listOf(CadPoint(52.0, 16.0), CadPoint(38.0, 16.0), CadPoint(52.0, 30.0)), closed = true))
        e.add(CadEntity.Polyline(layerId = DefaultLayers.ELECTRICAL, points = listOf(CadPoint(68.0, 16.0), CadPoint(82.0, 16.0), CadPoint(68.0, 30.0)), closed = true))
        // Callout arrow & leader
        e.add(CadEntity.Polyline(layerId = DefaultLayers.DIMENSIONS, points = listOf(CadPoint(76.0, 22.0), CadPoint(94.0, 48.0), CadPoint(128.0, 48.0)), closed = false))
        e.add(CadEntity.TextLabel(position = CadPoint(94.0, 52.0), text = "6mm FILLET BOTH", heightMm = 4.0))
        e.add(CadEntity.Dimension(p1 = CadPoint(0.0, 0.0), p2 = CadPoint(0.0, 16.0), offset = -12.0, labelOverride = "16"))
        e.add(CadEntity.Dimension(p1 = CadPoint(52.0, 82.0), p2 = CadPoint(68.0, 82.0), offset = 10.0, labelOverride = "16"))
        e.add(CadEntity.TextLabel(position = CadPoint(10.0, 92.0), text = "AWS T-JOINT FILLET WELD", heightMm = 5.0))
        return CadDocument("Fillet Weld T-Joint", e, DefaultLayers.createAll())
    }

    val sampleGCodePocket: String = """
        (DraftForge Sample CNC Program)
        (Operation: Pocket + Bolt Pattern + Chamfer)
        G21 G90 G17
        G00 Z12
        M03 S16000
        (Outer Pocket Pass 1)
        G00 X-35 Y-22
        G01 Z-2.0 F260
        G01 X35 Y-22 F850
        G01 X35 Y22
        G01 X-35 Y22
        G01 X-35 Y-22
        (Inner Pocket Pass 2)
        G00 X-20 Y-12
        G01 Z-4.0 F260
        G01 X20 Y-12 F850
        G01 X20 Y12
        G01 X-20 Y12
        G01 X-20 Y-12
        G00 Z6
        (Center Bore Circular Interpolation)
        G00 X12 Y0
        G01 Z-5.0 F220
        G03 X12 Y0 I-12 J0 F650
        G00 Z8
        (4 Corner Mounting Holes)
        G00 X-28 Y-16
        G01 Z-6.0 F220
        G00 Z6
        G00 X28 Y-16
        G01 Z-6.0 F220
        G00 Z6
        G00 X28 Y16
        G01 Z-6.0 F220
        G00 Z6
        G00 X-28 Y16
        G01 Z-6.0 F220
        G00 Z15
        M05
        G00 X0 Y0
        M30
    """.trimIndent()

    val sampleGCodeBoltFlange: String = """
        (DraftForge Sample - Circular Flange PCD)
        G21 G90 G17
        G00 Z10
        M03 S12000
        (Outer Contour Ø80)
        G00 X40 Y0
        G01 Z-2.5 F240
        G02 X40 Y0 I-40 J0 F700
        G01 Z-5.0 F240
        G02 X40 Y0 I-40 J0 F700
        G00 Z8
        (6x Bolt Holes on PCD Ø56)
        G00 X28.0 Y0.0
        G01 Z-6.0 F200
        G00 Z6
        G00 X14.0 Y24.25
        G01 Z-6.0 F200
        G00 Z6
        G00 X-14.0 Y24.25
        G01 Z-6.0 F200
        G00 Z6
        G00 X-28.0 Y0.0
        G01 Z-6.0 F200
        G00 Z6
        G00 X-14.0 Y-24.25
        G01 Z-6.0 F200
        G00 Z6
        G00 X14.0 Y-24.25
        G01 Z-6.0 F200
        G00 Z12
        M05
        G00 X0 Y0
        M30
    """.trimIndent()
}
