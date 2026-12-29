package com.example

import com.example.cad.CadCommandParser
import com.example.cad.CadDocument
import com.example.cad.CadEntity
import com.example.cad.CadPoint
import com.example.cad.CommandResult
import com.example.cad.DefaultLayers
import com.example.cad.DxfCodec
import com.example.cnc.CncGenerators
import com.example.cnc.GCodeParser
import com.example.cnc.MoveType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CadAndCncEngineTest {

    @Test
    fun dxfExportAndParseRoundTrip() {
        val doc = CadDocument(
            name = "Test Flange",
            entities = listOf(
                CadEntity.Line(start = CadPoint(0.0, 0.0), end = CadPoint(100.0, 0.0)),
                CadEntity.Circle(center = CadPoint(50.0, 50.0), radius = 20.0),
                CadEntity.Rectangle(p1 = CadPoint(10.0, 10.0), p2 = CadPoint(40.0, 30.0)),
                CadEntity.TextLabel(position = CadPoint(5.0, 5.0), text = "PART-A")
            )
        )
        val dxf = DxfCodec.exportDxf(doc)
        assertTrue(dxf.contains("SECTION"))
        assertTrue(dxf.contains("CIRCLE"))
        assertTrue(dxf.contains("EOF"))

        val parsed = DxfCodec.parseDxf(dxf, "Parsed")
        // 1 line + 1 circle + 4 rect lines + 1 text = 7 entities
        assertEquals(7, parsed.entities.size)
        assertTrue(parsed.entities.any { it is CadEntity.Circle && it.radius == 20.0 })
    }

    @Test
    fun commandParserCreatesExactEntities() {
        val lineRes = CadCommandParser.parse("L 0,0 100,0", DefaultLayers.OUTLINE)
        assertTrue(lineRes is CommandResult.AddEntity)
        val line = (lineRes as CommandResult.AddEntity).entity as CadEntity.Line
        assertEquals(100.0, line.length, 0.01)

        val circleRes = CadCommandParser.parse("C 25,25 12.5", DefaultLayers.OUTLINE)
        assertTrue(circleRes is CommandResult.AddEntity)
        val circle = (circleRes as CommandResult.AddEntity).entity as CadEntity.Circle
        assertEquals(12.5, circle.radius, 0.01)
    }

    @Test
    fun cncGeneratorAndParserComputeValidToolpath() {
        val gcode = CncGenerators.generateBoltCircle(pcdDia = 60.0, holeCount = 6, depth = 8.0, peckDepth = 2.0)
        val parsed = GCodeParser.parse(gcode)
        assertTrue(parsed.segments.isNotEmpty())
        assertTrue(parsed.cutDistance > 0.0)
        assertTrue(parsed.rapidDistance > 0.0)
        assertTrue(parsed.segments.any { it.type == MoveType.LINEAR })
        assertTrue(parsed.warnings.isEmpty())
    }

    @Test
    fun feedsAndSpeedsCalculatorReturnsReasonableValues() {
        val res = CncGenerators.calculateFeedsAndSpeeds(
            toolDiaMm = 6.0,
            flutes = 3,
            surfaceSpeedMMin = 180.0,
            chipLoadMm = 0.06,
            depthOfCutMm = 2.0,
            widthOfCutMm = 3.0
        )
        assertTrue(res.rpm in 5000..15000)
        assertTrue(res.feedMmMin > 500)
        assertTrue(res.mrrCm3Min > 0.0)
    }

    @Test
    fun gcodeParserDetectsSyntaxErrorsAndWarnings() {
        val badProgram = """
            G21 G90
            G02 X20 Y20
            G01 X10 X20 F0
            G00 Z-5
            (unclosed comment
        """.trimIndent()
        val parsed = GCodeParser.parse(badProgram)
        assertTrue(parsed.errorCount >= 3)
        assertTrue(parsed.warningCount >= 1)
    }

    @Test
    fun advancedCadSnapsComputeIntersectionsAndPolarAngles() {
        val inter = com.example.cad.CadGeometryEngine.segmentIntersection(
            CadPoint(0.0, 0.0), CadPoint(100.0, 100.0),
            CadPoint(0.0, 100.0), CadPoint(100.0, 0.0)
        )
        assertEquals(50.0, inter!!.x, 0.01)
        assertEquals(50.0, inter.y, 0.01)

        val perp = com.example.cad.CadGeometryEngine.footOfPerpendicular(
            CadPoint(40.0, 30.0),
            CadPoint(0.0, 0.0), CadPoint(100.0, 0.0)
        )
        assertEquals(40.0, perp!!.x, 0.01)
        assertEquals(0.0, perp.y, 0.01)

        val (_, polarAngle) = com.example.cad.CadGeometryEngine.applyPolarTracking(
            anchor = CadPoint(0.0, 0.0),
            target = CadPoint(50.0, 52.0),
            stepDeg = 45.0,
            toleranceDeg = 6.0
        )
        assertEquals(45.0, polarAngle!!, 0.01)
    }

    @Test
    fun standardPartsLibraryAndScaleWorkCorrectly() {
        val parts = com.example.diagrams.StandardPartsLibrary.all
        assertTrue(parts.size >= 18)
        assertTrue(parts.any { it.category == com.example.diagrams.PartCategory.GEARS })
        assertTrue(parts.any { it.category == com.example.diagrams.PartCategory.BEARINGS })
        assertTrue(parts.any { it.category == com.example.diagrams.PartCategory.FASTENERS })
        assertTrue(parts.any { it.category == com.example.diagrams.PartCategory.PROFILES })

        val bearing = parts.first { it.id == "brg_6204" }
        val base = bearing.buildEntities()
        val baseBounds = com.example.cad.CadGeometryEngine.computeBounds(base)!!
        val scaled = com.example.cad.CadGeometryEngine.scaleAndPlace(base, scale = 2.0, rotationDeg = 0.0, targetCenter = CadPoint(100.0, 50.0))
        val scaledBounds = com.example.cad.CadGeometryEngine.computeBounds(scaled)!!
        assertEquals(baseBounds.width * 2.0, scaledBounds.width, 0.5)
        assertEquals(100.0, scaledBounds.centerX, 0.5)
        assertEquals(50.0, scaledBounds.centerY, 0.5)
    }

    @Test
    fun vectorExportModuleFiltersAndStylesSvgAndDxf() {
        val doc = CadDocument(
            name = "Export Test",
            entities = listOf(
                CadEntity.Line(start = CadPoint(0.0, 0.0), end = CadPoint(50.0, 0.0)),
                CadEntity.Dimension(p1 = CadPoint(0.0, 0.0), p2 = CadPoint(50.0, 0.0)),
                CadEntity.TextLabel(position = CadPoint(10.0, 10.0), text = "NOTE")
            )
        )
        val noDims = com.example.cad.VectorExportOptions(includeDimensions = false, includeTextLabels = false, svgLightBackground = true)
        val dxf = com.example.cad.VectorExportModule.buildDxf(doc, noDims)
        val svg = com.example.cad.VectorExportModule.buildSvg(doc, noDims)
        assertTrue(!dxf.contains("NOTE"))
        assertTrue(svg.contains("""fill="#FFFFFF""""))
    }
}
