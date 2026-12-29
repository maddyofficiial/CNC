package com.example.cad

import java.util.Locale

sealed class CommandResult {
    data class AddEntity(val entity: CadEntity, val message: String) : CommandResult()
    data class SetGrid(val spacing: Double) : CommandResult()
    data class SwitchTool(val tool: CadTool) : CommandResult()
    data object ZoomExtents : CommandResult()
    data object Undo : CommandResult()
    data object Redo : CommandResult()
    data object ClearAll : CommandResult()
    data class Info(val message: String) : CommandResult()
    data class Error(val message: String) : CommandResult()
}

/**
 * AutoCAD-style command line parser.
 * Examples:
 *  L 0,0 100,0         -> Line from (0,0) to (100,0)
 *  R 0,0 80,50         -> Rectangle
 *  C 40,25 15          -> Circle at (40,25) radius 15
 *  A 50,50 20 0 180    -> Arc center (50,50) R=20 start=0 sweep=180
 *  DIM 0,0 80,0        -> Dimension line
 *  T 10,10 FLANGE      -> Text annotation
 *  GRID 5              -> Set grid spacing to 5
 *  Z                   -> Zoom extents
 */
object CadCommandParser {
    fun parse(rawInput: String, activeLayerId: String): CommandResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return CommandResult.Error("Enter a command (e.g. L 0,0 100,0 or HELP)")
        val tokens = trimmed.split(Regex("\\s+"))
        val cmd = tokens[0].uppercase(Locale.US)

        return when (cmd) {
            "L", "LINE" -> {
                val p1 = tokens.getOrNull(1)?.let(::parsePoint)
                val p2 = tokens.getOrNull(2)?.let(::parsePoint)
                if (p1 != null && p2 != null) {
                    val e = CadEntity.Line(layerId = activeLayerId, start = p1, end = p2)
                    CommandResult.AddEntity(e, "Line created (L=${CadGeometryEngine.formatCoord(e.length)})")
                } else if (tokens.size == 1) {
                    CommandResult.SwitchTool(CadTool.LINE)
                } else CommandResult.Error("Usage: L x1,y1 x2,y2")
            }
            "R", "REC", "RECT", "RECTANGLE" -> {
                val p1 = tokens.getOrNull(1)?.let(::parsePoint)
                val p2 = tokens.getOrNull(2)?.let(::parsePoint)
                if (p1 != null && p2 != null) {
                    val e = CadEntity.Rectangle(layerId = activeLayerId, p1 = p1, p2 = p2)
                    CommandResult.AddEntity(e, "Rect ${CadGeometryEngine.formatCoord(e.width)}×${CadGeometryEngine.formatCoord(e.height)}")
                } else if (tokens.size == 1) {
                    CommandResult.SwitchTool(CadTool.RECT)
                } else CommandResult.Error("Usage: R x1,y1 x2,y2")
            }
            "C", "CIR", "CIRCLE" -> {
                val center = tokens.getOrNull(1)?.let(::parsePoint)
                val radius = tokens.getOrNull(2)?.toDoubleOrNull()
                if (center != null && radius != null && radius > 0) {
                    val e = CadEntity.Circle(layerId = activeLayerId, center = center, radius = radius)
                    CommandResult.AddEntity(e, "Circle Ø${CadGeometryEngine.formatCoord(radius * 2)}")
                } else if (tokens.size == 1) {
                    CommandResult.SwitchTool(CadTool.CIRCLE)
                } else CommandResult.Error("Usage: C cx,cy radius")
            }
            "A", "ARC" -> {
                val center = tokens.getOrNull(1)?.let(::parsePoint)
                val radius = tokens.getOrNull(2)?.toDoubleOrNull()
                val start = tokens.getOrNull(3)?.toDoubleOrNull() ?: 0.0
                val sweep = tokens.getOrNull(4)?.toDoubleOrNull() ?: 180.0
                if (center != null && radius != null && radius > 0) {
                    val e = CadEntity.Arc(layerId = activeLayerId, center = center, radius = radius, startAngleDeg = start, sweepAngleDeg = sweep)
                    CommandResult.AddEntity(e, "Arc R=${CadGeometryEngine.formatCoord(radius)} sweep=${sweep}°")
                } else if (tokens.size == 1) {
                    CommandResult.SwitchTool(CadTool.ARC)
                } else CommandResult.Error("Usage: A cx,cy r start sweep")
            }
            "DIM", "DLI" -> {
                val p1 = tokens.getOrNull(1)?.let(::parsePoint)
                val p2 = tokens.getOrNull(2)?.let(::parsePoint)
                val offset = tokens.getOrNull(3)?.toDoubleOrNull() ?: 10.0
                if (p1 != null && p2 != null) {
                    val e = CadEntity.Dimension(layerId = DefaultLayers.DIMENSIONS, p1 = p1, p2 = p2, offset = offset)
                    CommandResult.AddEntity(e, "Dim ${CadGeometryEngine.formatCoord(e.distance)}")
                } else if (tokens.size == 1) {
                    CommandResult.SwitchTool(CadTool.DIM)
                } else CommandResult.Error("Usage: DIM x1,y1 x2,y2 [offset]")
            }
            "T", "TEXT" -> {
                val pt = tokens.getOrNull(1)?.let(::parsePoint)
                val text = if (tokens.size >= 3) tokens.drop(2).joinToString(" ") else ""
                if (pt != null && text.isNotBlank()) {
                    val e = CadEntity.TextLabel(layerId = DefaultLayers.TEXT, position = pt, text = text)
                    CommandResult.AddEntity(e, "Text \"$text\" placed")
                } else if (tokens.size == 1) {
                    CommandResult.SwitchTool(CadTool.TEXT)
                } else CommandResult.Error("Usage: T x,y Label text")
            }
            "P", "PL", "POLY" -> CommandResult.SwitchTool(CadTool.POLY)
            "M", "MEAS", "DIST" -> CommandResult.SwitchTool(CadTool.MEASURE)
            "E", "ERASE" -> CommandResult.SwitchTool(CadTool.ERASE)
            "Z", "ZOOM" -> CommandResult.ZoomExtents
            "U", "UNDO" -> CommandResult.Undo
            "REDO" -> CommandResult.Redo
            "CLEAR" -> CommandResult.ClearAll
            "GRID" -> {
                val spacing = tokens.getOrNull(1)?.toDoubleOrNull()
                if (spacing != null && spacing in 0.5..100.0) CommandResult.SetGrid(spacing)
                else CommandResult.Error("Usage: GRID 1..100")
            }
            "HELP", "?" -> CommandResult.Info("Commands: L x1,y1 x2,y2 | R x1,y1 x2,y2 | C cx,cy r | A cx,cy r s sw | DIM x1,y1 x2,y2 | T x,y txt | GRID 5 | Z | U | CLEAR")
            else -> CommandResult.Error("Unknown '$cmd'. Type HELP for syntax.")
        }
    }

    private fun parsePoint(token: String): CadPoint? {
        val parts = token.split(',')
        if (parts.size != 2) return null
        val x = parts[0].toDoubleOrNull() ?: return null
        val y = parts[1].toDoubleOrNull() ?: return null
        return CadPoint(x, y)
    }
}
