package com.example.cnc

import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class Vec3(val x: Double, val y: Double, val z: Double)

enum class MoveType {
    RAPID,      // G00
    LINEAR,     // G01
    ARC_CW,     // G02
    ARC_CCW     // G03
}

enum class DiagnosticSeverity {
    ERROR,
    WARNING
}

data class CncDiagnostic(
    val lineNumber: Int,
    val message: String,
    val severity: DiagnosticSeverity = DiagnosticSeverity.WARNING
)

data class ToolpathSegment(
    val lineIndex: Int,
    val rawLine: String,
    val type: MoveType,
    val start: Vec3,
    val end: Vec3,
    val centerXY: Pair<Double, Double>? = null,
    val radius: Double = 0.0,
    val startAngleRad: Double = 0.0,
    val sweepAngleRad: Double = 0.0,
    val feedRate: Double = 0.0,
    val spindleRpm: Double = 0.0,
    val lengthMm: Double = 0.0
)

data class CncBounds(
    val minX: Double,
    val maxX: Double,
    val minY: Double,
    val maxY: Double,
    val minZ: Double,
    val maxZ: Double
) {
    val width: Double get() = (maxX - minX).coerceAtLeast(1.0)
    val height: Double get() = (maxY - minY).coerceAtLeast(1.0)
    val depth: Double get() = (maxZ - minZ).coerceAtLeast(1.0)
}

data class ParsedGCode(
    val segments: List<ToolpathSegment>,
    val bounds: CncBounds,
    val rapidDistance: Double,
    val cutDistance: Double,
    val estimatedMinutes: Double,
    val unitsMetric: Boolean,
    val lineCount: Int,
    val warnings: List<CncDiagnostic>
) {
    val errorCount: Int get() = warnings.count { it.severity == DiagnosticSeverity.ERROR }
    val warningCount: Int get() = warnings.count { it.severity == DiagnosticSeverity.WARNING }
    val diagnosticsByLine: Map<Int, CncDiagnostic>
        get() = warnings.groupBy { it.lineNumber }.mapValues { (_, list) ->
            list.firstOrNull { it.severity == DiagnosticSeverity.ERROR } ?: list.first()
        }
}

object GCodeParser {
    private val wordRegex = Regex("([A-Za-z])\\s*([+-]?(?:\\d+\\.?\\d*|\\.\\d+))")
    private val bareLetterRegex = Regex("(?<![A-Za-z0-9.])([A-Za-z])(?![A-Za-z0-9.+-])")
    private val parenComment = Regex("\\([^)]*\\)")
    private val validLetters = setOf('G', 'M', 'X', 'Y', 'Z', 'I', 'J', 'K', 'R', 'F', 'S', 'T', 'H', 'D', 'P', 'Q', 'N', 'O', 'E', 'L')

    fun parse(gcode: String): ParsedGCode {
        val lines = gcode.replace("\r\n", "\n").replace("\r", "\n").lines()
        val segments = mutableListOf<ToolpathSegment>()
        val diagnostics = mutableListOf<CncDiagnostic>()

        var x = 0.0
        var y = 0.0
        var z = 5.0
        var absoluteMode = true
        var metric = true
        var currentMotion = MoveType.RAPID
        var feedRate = 600.0
        var spindleRpm = 0.0
        var rapidDist = 0.0
        var cutDist = 0.0
        var totalSeconds = 0.0
        var hasProgramEnd = false

        var minX = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY
        var minZ = Double.POSITIVE_INFINITY
        var maxZ = Double.NEGATIVE_INFINITY

        fun include(v: Vec3) {
            minX = minOf(minX, v.x); maxX = maxOf(maxX, v.x)
            minY = minOf(minY, v.y); maxY = maxOf(maxY, v.y)
            minZ = minOf(minZ, v.z); maxZ = maxOf(maxZ, v.z)
        }

        lines.forEachIndexed { idx, raw ->
            val lineNum = idx + 1
            val openCount = raw.count { it == '(' }
            val closeCount = raw.count { it == ')' }
            if (openCount != closeCount) {
                diagnostics.add(CncDiagnostic(lineNum, "Unclosed comment parenthesis", DiagnosticSeverity.ERROR))
            }
            val codeOnly = raw.replace(parenComment, "").substringBefore(';').trim()
            if (codeOnly.isEmpty() || codeOnly.startsWith("%") ||
                (codeOnly.startsWith("O", true) && codeOnly.drop(1).all { it.isDigit() })
            ) {
                return@forEachIndexed
            }

            // Detect bare letters with missing numeric value (e.g., "G X10" or "Z")
            if (bareLetterRegex.containsMatchIn(codeOnly)) {
                val bare = bareLetterRegex.find(codeOnly)?.groupValues?.get(1)?.uppercase(Locale.US) ?: "?"
                diagnostics.add(CncDiagnostic(lineNum, "Missing numeric value after '$bare'", DiagnosticSeverity.ERROR))
            }

            val words = wordRegex.findAll(codeOnly)
                .map { it.groupValues[1].uppercase(Locale.US)[0] to (it.groupValues[2].toDoubleOrNull() ?: 0.0) }
                .toList()
            if (words.isEmpty()) {
                diagnostics.add(CncDiagnostic(lineNum, "Invalid G-code syntax: '$codeOnly'", DiagnosticSeverity.ERROR))
                return@forEachIndexed
            }

            // Check unknown letters & duplicate axis words
            val seenAxes = mutableSetOf<Char>()
            var hasMotionWord = false
            var arcWordInLine = false
            var targetX = x
            var targetY = y
            var targetZ = z
            var hasCoord = false
            var iOff: Double? = null
            var jOff: Double? = null
            var rVal: Double? = null

            for ((letter, value) in words) {
                if (letter !in validLetters) {
                    diagnostics.add(CncDiagnostic(lineNum, "Unsupported command letter '$letter'", DiagnosticSeverity.ERROR))
                    continue
                }
                if (letter in setOf('X', 'Y', 'Z', 'F', 'S') && !seenAxes.add(letter)) {
                    diagnostics.add(CncDiagnostic(lineNum, "Duplicate '$letter' address in block", DiagnosticSeverity.ERROR))
                }
                when (letter) {
                    'G' -> when (value.toInt()) {
                        0 -> { currentMotion = MoveType.RAPID; hasMotionWord = true }
                        1 -> { currentMotion = MoveType.LINEAR; hasMotionWord = true }
                        2 -> { currentMotion = MoveType.ARC_CW; hasMotionWord = true; arcWordInLine = true }
                        3 -> { currentMotion = MoveType.ARC_CCW; hasMotionWord = true; arcWordInLine = true }
                        17, 18, 19, 40, 41, 42, 43, 49, 53, 54, 55, 80, 81, 82, 83, 94, 98, 99, 4 -> Unit
                        20 -> metric = false
                        21 -> metric = true
                        90 -> absoluteMode = true
                        91 -> absoluteMode = false
                        28 -> {
                            targetX = 0.0; targetY = 0.0; targetZ = maxOf(z, 10.0)
                            currentMotion = MoveType.RAPID
                            hasCoord = true
                        }
                        else -> if (value.toInt() !in 0..99) {
                            diagnostics.add(CncDiagnostic(lineNum, "Unknown G-code G${value.toInt()}", DiagnosticSeverity.ERROR))
                        }
                    }
                    'M' -> {
                        val m = value.toInt()
                        if (m == 30 || m == 2) hasProgramEnd = true
                        if (m == 5) spindleRpm = 0.0
                        if (m !in listOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 30)) {
                            diagnostics.add(CncDiagnostic(lineNum, "Uncommon M-code M$m", DiagnosticSeverity.WARNING))
                        }
                    }
                    'F' -> {
                        if (value <= 0.0) {
                            diagnostics.add(CncDiagnostic(lineNum, "Feed rate must be > 0", DiagnosticSeverity.ERROR))
                        } else {
                            feedRate = value
                        }
                    }
                    'S' -> {
                        if (value < 0.0) {
                            diagnostics.add(CncDiagnostic(lineNum, "Spindle RPM cannot be negative", DiagnosticSeverity.ERROR))
                        } else {
                            spindleRpm = value
                        }
                    }
                    'X' -> { targetX = if (absoluteMode) value else x + value; hasCoord = true }
                    'Y' -> { targetY = if (absoluteMode) value else y + value; hasCoord = true }
                    'Z' -> { targetZ = if (absoluteMode) value else z + value; hasCoord = true }
                    'I' -> iOff = value
                    'J' -> jOff = value
                    'R' -> rVal = value
                }
            }

            if (arcWordInLine && iOff == null && jOff == null && rVal == null) {
                diagnostics.add(CncDiagnostic(lineNum, "Arc G02/G03 requires I/J or R parameter", DiagnosticSeverity.ERROR))
            }

            if (hasCoord || (hasMotionWord && (currentMotion == MoveType.ARC_CW || currentMotion == MoveType.ARC_CCW))) {
                val start = Vec3(x, y, z)
                val end = Vec3(targetX, targetY, targetZ)

                if (currentMotion == MoveType.RAPID && end.z < 0.0 && end.z < start.z) {
                    diagnostics.add(CncDiagnostic(lineNum, "Rapid plunge below Z0 (${fmt(end.z)})", DiagnosticSeverity.WARNING))
                }

                if ((currentMotion == MoveType.ARC_CW || currentMotion == MoveType.ARC_CCW) &&
                    (iOff != null || jOff != null || rVal != null)
                ) {
                    val cx: Double
                    val cy: Double
                    val radius: Double
                    if (iOff != null || jOff != null) {
                        cx = start.x + (iOff ?: 0.0)
                        cy = start.y + (jOff ?: 0.0)
                        radius = hypot(start.x - cx, start.y - cy)
                    } else {
                        val rAbs = abs(rVal ?: 1.0).coerceAtLeast(0.01)
                        val chord = hypot(end.x - start.x, end.y - start.y)
                        val mx = (start.x + end.x) / 2.0
                        val my = (start.y + end.y) / 2.0
                        val h = sqrt((rAbs * rAbs - (chord * chord) / 4.0).coerceAtLeast(0.0))
                        val dx = (end.x - start.x) / chord.coerceAtLeast(1e-6)
                        val dy = (end.y - start.y) / chord.coerceAtLeast(1e-6)
                        val sign = if ((currentMotion == MoveType.ARC_CCW) xor ((rVal ?: 0.0) < 0)) 1.0 else -1.0
                        cx = mx - dy * h * sign
                        cy = my + dx * h * sign
                        radius = rAbs
                    }

                    val aStart = atan2(start.y - cy, start.x - cx)
                    val aEnd = atan2(end.y - cy, end.x - cx)
                    var sweep = aEnd - aStart
                    if (currentMotion == MoveType.ARC_CW) {
                        while (sweep >= 0.0) sweep -= 2.0 * PI
                        if (abs(sweep) < 1e-4 && hypot(end.x - start.x, end.y - start.y) < 1e-3) {
                            sweep = -2.0 * PI
                        }
                    } else {
                        while (sweep <= 0.0) sweep += 2.0 * PI
                        if (abs(sweep) < 1e-4 && hypot(end.x - start.x, end.y - start.y) < 1e-3) {
                            sweep = 2.0 * PI
                        }
                    }

                    val arcLen = hypot(abs(sweep) * radius, end.z - start.z)
                    if (arcLen > 1e-6) {
                        segments.add(
                            ToolpathSegment(
                                lineIndex = idx,
                                rawLine = raw.trim(),
                                type = currentMotion,
                                start = start,
                                end = end,
                                centerXY = cx to cy,
                                radius = radius,
                                startAngleRad = aStart,
                                sweepAngleRad = sweep,
                                feedRate = feedRate,
                                spindleRpm = spindleRpm,
                                lengthMm = arcLen
                            )
                        )
                        for (s in 0..16) {
                            val t = s / 16.0
                            val ang = aStart + sweep * t
                            include(Vec3(cx + radius * cos(ang), cy + radius * sin(ang), start.z + (end.z - start.z) * t))
                        }
                        cutDist += arcLen
                        totalSeconds += (arcLen / feedRate.coerceAtLeast(1.0)) * 60.0
                    }
                } else {
                    val len = sqrt(
                        (end.x - start.x) * (end.x - start.x) +
                            (end.y - start.y) * (end.y - start.y) +
                            (end.z - start.z) * (end.z - start.z)
                    )
                    if (len > 1e-6) {
                        segments.add(
                            ToolpathSegment(
                                lineIndex = idx,
                                rawLine = raw.trim(),
                                type = currentMotion,
                                start = start,
                                end = end,
                                feedRate = feedRate,
                                spindleRpm = spindleRpm,
                                lengthMm = len
                            )
                        )
                        include(start); include(end)
                        if (currentMotion == MoveType.RAPID) {
                            rapidDist += len
                            val rapidSpeed = if (metric) 3500.0 else 140.0
                            totalSeconds += (len / rapidSpeed) * 60.0
                        } else {
                            cutDist += len
                            totalSeconds += (len / feedRate.coerceAtLeast(1.0)) * 60.0
                        }
                    }
                }
                x = targetX
                y = targetY
                z = targetZ
            }
        }

        if (!hasProgramEnd && segments.isNotEmpty()) {
            diagnostics.add(CncDiagnostic(lines.size, "Missing program end (M30 or M02)", DiagnosticSeverity.WARNING))
        }

        val bounds = if (minX.isFinite()) {
            CncBounds(minX, maxX, minY, maxY, minZ, maxZ)
        } else {
            CncBounds(0.0, 100.0, 0.0, 100.0, -5.0, 10.0)
        }

        return ParsedGCode(
            segments = segments,
            bounds = bounds,
            rapidDistance = rapidDist,
            cutDistance = cutDist,
            estimatedMinutes = totalSeconds / 60.0,
            unitsMetric = metric,
            lineCount = lines.size,
            warnings = diagnostics
        )
    }

    fun pointAlongSegment(seg: ToolpathSegment, fraction: Double): Vec3 {
        val t = fraction.coerceIn(0.0, 1.0)
        val center = seg.centerXY
        return if ((seg.type == MoveType.ARC_CW || seg.type == MoveType.ARC_CCW) && center != null) {
            val ang = seg.startAngleRad + seg.sweepAngleRad * t
            Vec3(
                x = center.first + seg.radius * cos(ang),
                y = center.second + seg.radius * sin(ang),
                z = seg.start.z + (seg.end.z - seg.start.z) * t
            )
        } else {
            Vec3(
                x = seg.start.x + (seg.end.x - seg.start.x) * t,
                y = seg.start.y + (seg.end.y - seg.start.y) * t,
                z = seg.start.z + (seg.end.z - seg.start.z) * t
            )
        }
    }

    fun fmt(v: Double): String = String.format(Locale.US, "%.2f", v)

    fun angleDiffCosCheck(a: Double): Double = acos(a.coerceIn(-1.0, 1.0))
}
