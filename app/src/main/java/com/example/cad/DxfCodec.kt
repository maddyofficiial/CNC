package com.example.cad

import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object DxfCodec {

    private fun fmt(v: Double): String = String.format(Locale.US, "%.4f", v)

    /**
     * Exports a CadDocument to standard ASCII DXF (AutoCAD R12 AC1009) compatible with
     * AutoCAD, LibreCAD, QCAD, Fusion 360, LaserGRBL, and LightBurn.
     */
    fun exportDxf(doc: CadDocument): String = buildString {
        appendLine("0\nSECTION\n2\nHEADER")
        appendLine("9\n\$ACADVER\n1\nAC1009")
        appendLine("9\n\$INSUNITS\n70\n${if (doc.units == UnitSystem.MM) 4 else 1}")
        appendLine("0\nENDSEC")

        // Tables section (Layers + Linetypes)
        appendLine("0\nSECTION\n2\nTABLES")
        appendLine("0\nTABLE\n2\nLTYPE\n70\n3")
        appendLine("0\nLTYPE\n2\nCONTINUOUS\n70\n0\n3\nSolid line\n72\n65\n73\n0\n40\n0.0")
        appendLine("0\nLTYPE\n2\nDASHED\n70\n0\n3\nDashed\n72\n65\n73\n2\n40\n6.0\n49\n4.0\n49\n-2.0")
        appendLine("0\nLTYPE\n2\nCENTER\n70\n0\n3\nCenter\n72\n65\n73\n4\n40\n12.0\n49\n7.0\n49\n-1.5\n49\n2.0\n49\n-1.5")
        appendLine("0\nENDTAB")

        appendLine("0\nTABLE\n2\nLAYER\n70\n${doc.layers.size}")
        doc.layers.forEach { layer ->
            val ltype = when (layer.style) {
                LineStyle.SOLID -> "CONTINUOUS"
                LineStyle.DASHED -> "DASHED"
                LineStyle.CENTER -> "CENTER"
            }
            val aci = argbToAci(layer.colorArgb)
            appendLine("0\nLAYER\n2\n${layer.id}\n70\n0\n62\n${if (layer.visible) aci else -aci}\n6\n$ltype")
        }
        appendLine("0\nENDTAB")
        appendLine("0\nENDSEC")

        // Entities
        appendLine("0\nSECTION\n2\nENTITIES")
        doc.entities.forEach { e ->
            when (e) {
                is CadEntity.Line -> writeLine(this, e.layerId, e.start, e.end)
                is CadEntity.Rectangle -> {
                    val c = e.corners()
                    writeLine(this, e.layerId, c[0], c[1])
                    writeLine(this, e.layerId, c[1], c[2])
                    writeLine(this, e.layerId, c[2], c[3])
                    writeLine(this, e.layerId, c[3], c[0])
                }
                is CadEntity.Circle -> {
                    appendLine("0\nCIRCLE\n8\n${e.layerId}")
                    appendLine("10\n${fmt(e.center.x)}\n20\n${fmt(e.center.y)}\n30\n0.0")
                    appendLine("40\n${fmt(e.radius)}")
                }
                is CadEntity.Arc -> {
                    val start = if (e.sweepAngleDeg >= 0) e.startAngleDeg else e.startAngleDeg + e.sweepAngleDeg
                    val end = if (e.sweepAngleDeg >= 0) e.startAngleDeg + e.sweepAngleDeg else e.startAngleDeg
                    appendLine("0\nARC\n8\n${e.layerId}")
                    appendLine("10\n${fmt(e.center.x)}\n20\n${fmt(e.center.y)}\n30\n0.0")
                    appendLine("40\n${fmt(e.radius)}")
                    appendLine("50\n${fmt(CadGeometryEngine.normalizeAngleDeg(start))}")
                    appendLine("51\n${fmt(CadGeometryEngine.normalizeAngleDeg(end))}")
                }
                is CadEntity.Polyline -> {
                    if (e.points.size >= 2) {
                        appendLine("0\nPOLYLINE\n8\n${e.layerId}\n66\n1\n70\n${if (e.closed) 1 else 0}")
                        e.points.forEach { p ->
                            appendLine("0\nVERTEX\n8\n${e.layerId}\n10\n${fmt(p.x)}\n20\n${fmt(p.y)}\n30\n0.0")
                        }
                        appendLine("0\nSEQEND")
                    }
                }
                is CadEntity.Dimension -> {
                    val dx = e.p2.x - e.p1.x
                    val dy = e.p2.y - e.p1.y
                    val len = hypot(dx, dy).coerceAtLeast(1e-6)
                    val nx = -dy / len * e.offset
                    val ny = dx / len * e.offset
                    val d1 = CadPoint(e.p1.x + nx, e.p1.y + ny)
                    val d2 = CadPoint(e.p2.x + nx, e.p2.y + ny)
                    writeLine(this, e.layerId, e.p1, d1)
                    writeLine(this, e.layerId, e.p2, d2)
                    writeLine(this, e.layerId, d1, d2)
                    val mid = CadPoint((d1.x + d2.x) / 2.0, (d1.y + d2.y) / 2.0)
                    val label = e.labelOverride ?: CadGeometryEngine.formatCoord(e.distance)
                    appendLine("0\nTEXT\n8\n${e.layerId}")
                    appendLine("10\n${fmt(mid.x)}\n20\n${fmt(mid.y)}\n40\n3.5\n1\n$label")
                }
                is CadEntity.TextLabel -> {
                    appendLine("0\nTEXT\n8\n${e.layerId}")
                    appendLine("10\n${fmt(e.position.x)}\n20\n${fmt(e.position.y)}\n40\n${fmt(e.heightMm)}")
                    if (e.rotationDeg != 0.0) appendLine("50\n${fmt(e.rotationDeg)}")
                    appendLine("1\n${e.text.replace('\n', ' ')}")
                }
            }
        }
        appendLine("0\nENDSEC\n0\nEOF")
    }

    private fun writeLine(sb: StringBuilder, layer: String, a: CadPoint, b: CadPoint) {
        sb.appendLine("0\nLINE\n8\n$layer")
        sb.appendLine("10\n${fmt(a.x)}\n20\n${fmt(a.y)}\n30\n0.0")
        sb.appendLine("11\n${fmt(b.x)}\n21\n${fmt(b.y)}\n31\n0.0")
    }

    /**
     * Parses ASCII DXF content supporting LINE, CIRCLE, ARC, LWPOLYLINE, POLYLINE/VERTEX, TEXT/MTEXT,
     * and basic LAYER definitions.
     */
    fun parseDxf(dxfText: String, documentName: String = "Imported DXF"): CadDocument {
        val rawLines = dxfText.replace("\r\n", "\n").replace("\r", "\n").lines()
        val pairs = mutableListOf<Pair<Int, String>>()
        var idx = 0
        while (idx + 1 < rawLines.size) {
            val code = rawLines[idx].trim().toIntOrNull()
            val value = rawLines[idx + 1].trim()
            if (code != null) pairs.add(code to value)
            idx += 2
        }

        val layers = DefaultLayers.createAll().toMutableList()
        val layerIds = layers.map { it.id }.toMutableSet()
        val entities = mutableListOf<CadEntity>()

        var section = ""
        var i = 0
        while (i < pairs.size) {
            val (code, value) = pairs[i]
            if (code == 0 && value.equals("SECTION", true)) {
                if (i + 1 < pairs.size && pairs[i + 1].first == 2) {
                    section = pairs[i + 1].second.uppercase(Locale.US)
                    i += 2
                    continue
                }
            }
            if (code == 0 && value.equals("ENDSEC", true)) {
                section = ""
                i++
                continue
            }

            if (section == "ENTITIES" && code == 0) {
                val type = value.uppercase(Locale.US)
                i++
                val fields = mutableListOf<Pair<Int, String>>()
                while (i < pairs.size && pairs[i].first != 0) {
                    fields.add(pairs[i])
                    i++
                }
                val layerId = fields.firstOrNull { it.first == 8 }?.second?.takeIf { it.isNotBlank() } ?: "0"
                if (layerId !in layerIds) {
                    layerIds.add(layerId)
                    val color = aciToArgb(fields.firstOrNull { it.first == 62 }?.second?.toIntOrNull() ?: 7)
                    layers.add(CadLayer(layerId, layerId, color, 1.6f, LineStyle.SOLID))
                }
                when (type) {
                    "LINE" -> {
                        val x1 = fields.d(10)
                        val y1 = fields.d(20)
                        val x2 = fields.d(11)
                        val y2 = fields.d(21)
                        entities.add(CadEntity.Line(layerId = layerId, start = CadPoint(x1, y1), end = CadPoint(x2, y2)))
                    }
                    "CIRCLE" -> {
                        val cx = fields.d(10)
                        val cy = fields.d(20)
                        val r = fields.d(40).coerceAtLeast(0.05)
                        entities.add(CadEntity.Circle(layerId = layerId, center = CadPoint(cx, cy), radius = r))
                    }
                    "ARC" -> {
                        val cx = fields.d(10)
                        val cy = fields.d(20)
                        val r = fields.d(40).coerceAtLeast(0.05)
                        val start = fields.d(50)
                        val end = fields.d(51)
                        var sweep = end - start
                        while (sweep <= 0.0) sweep += 360.0
                        entities.add(CadEntity.Arc(layerId = layerId, center = CadPoint(cx, cy), radius = r, startAngleDeg = start, sweepAngleDeg = sweep))
                    }
                    "LWPOLYLINE" -> {
                        val pts = mutableListOf<CadPoint>()
                        var curX: Double? = null
                        for ((fc, fv) in fields) {
                            if (fc == 10) curX = fv.toDoubleOrNull()
                            else if (fc == 20 && curX != null) {
                                fv.toDoubleOrNull()?.let { pts.add(CadPoint(curX, it)) }
                                curX = null
                            }
                        }
                        val closed = (fields.firstOrNull { it.first == 70 }?.second?.toIntOrNull() ?: 0) and 1 != 0
                        if (pts.size >= 2) entities.add(CadEntity.Polyline(layerId = layerId, points = pts, closed = closed))
                    }
                    "POLYLINE" -> {
                        val closed = (fields.firstOrNull { it.first == 70 }?.second?.toIntOrNull() ?: 0) and 1 != 0
                        val pts = mutableListOf<CadPoint>()
                        while (i < pairs.size) {
                            if (pairs[i].first == 0 && pairs[i].second.equals("VERTEX", true)) {
                                i++
                                var vx = 0.0
                                var vy = 0.0
                                while (i < pairs.size && pairs[i].first != 0) {
                                    if (pairs[i].first == 10) vx = pairs[i].second.toDoubleOrNull() ?: vx
                                    if (pairs[i].first == 20) vy = pairs[i].second.toDoubleOrNull() ?: vy
                                    i++
                                }
                                pts.add(CadPoint(vx, vy))
                            } else if (pairs[i].first == 0 && pairs[i].second.equals("SEQEND", true)) {
                                i++
                                while (i < pairs.size && pairs[i].first != 0) i++
                                break
                            } else break
                        }
                        if (pts.size >= 2) entities.add(CadEntity.Polyline(layerId = layerId, points = pts, closed = closed))
                    }
                    "TEXT", "MTEXT" -> {
                        val x = fields.d(10)
                        val y = fields.d(20)
                        val h = fields.d(40).takeIf { it > 0.1 } ?: 5.0
                        val rot = fields.d(50)
                        val txt = fields.firstOrNull { it.first == 1 }?.second ?: ""
                        if (txt.isNotBlank()) {
                            entities.add(
                                CadEntity.TextLabel(
                                    layerId = layerId,
                                    position = CadPoint(x, y),
                                    text = txt.replace("\\P", " "),
                                    heightMm = h,
                                    rotationDeg = rot
                                )
                            )
                        }
                    }
                }
                continue
            }
            i++
        }

        return CadDocument(name = documentName, entities = entities, layers = layers)
    }

    /**
     * Exports a CadDocument to clean vector SVG for sharing, printing, or laser cutting.
     */
    fun exportSvg(doc: CadDocument): String {
        val bounds = CadGeometryEngine.computeBounds(doc.entities) ?: CadBounds(0.0, 0.0, 100.0, 100.0)
        val pad = maxOf(bounds.width, bounds.height) * 0.08
        val minX = bounds.minX - pad
        val minY = bounds.minY - pad
        val w = bounds.width + pad * 2
        val h = bounds.height + pad * 2
        val strokeScale = (maxOf(w, h) / 400.0).coerceAtLeast(0.3)

        fun sy(y: Double) = bounds.maxY + pad - (y - minY)
        fun hex(argb: Long) = String.format("#%06X", argb and 0xFFFFFF)

        return buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="${fmt(minX)} ${fmt(minY)} ${fmt(w)} ${fmt(h)}" width="1000" height="1000">""")
            appendLine("""  <rect x="${fmt(minX)}" y="${fmt(minY)}" width="${fmt(w)}" height="${fmt(h)}" fill="#0A0F14"/>""")
            doc.entities.forEach { e ->
                val layer = doc.layerById(e.layerId)
                if (!layer.visible) return@forEach
                val color = hex(layer.colorArgb)
                val sw = fmt(layer.lineWidthMm * strokeScale * 0.6)
                val dash = when (layer.style) {
                    LineStyle.DASHED -> """ stroke-dasharray="${fmt(strokeScale * 4)},${fmt(strokeScale * 2)}""""
                    LineStyle.CENTER -> """ stroke-dasharray="${fmt(strokeScale * 7)},${fmt(strokeScale * 2)},${fmt(strokeScale * 1.5)},${fmt(strokeScale * 2)}""""
                    LineStyle.SOLID -> ""
                }
                when (e) {
                    is CadEntity.Line -> appendLine("""  <line x1="${fmt(e.start.x)}" y1="${fmt(sy(e.start.y))}" x2="${fmt(e.end.x)}" y2="${fmt(sy(e.end.y))}" stroke="$color" stroke-width="$sw"$dash fill="none"/>""")
                    is CadEntity.Rectangle -> appendLine("""  <rect x="${fmt(e.minX)}" y="${fmt(sy(e.maxY))}" width="${fmt(e.width)}" height="${fmt(e.height)}" stroke="$color" stroke-width="$sw"$dash fill="none"/>""")
                    is CadEntity.Circle -> appendLine("""  <circle cx="${fmt(e.center.x)}" cy="${fmt(sy(e.center.y))}" r="${fmt(e.radius)}" stroke="$color" stroke-width="$sw"$dash fill="none"/>""")
                    is CadEntity.Arc -> {
                        val sp = e.startPoint
                        val ep = e.endPoint
                        val large = if (kotlin.math.abs(e.sweepAngleDeg) > 180.0) 1 else 0
                        val sweepFlag = if (e.sweepAngleDeg >= 0) 0 else 1
                        appendLine("""  <path d="M ${fmt(sp.x)} ${fmt(sy(sp.y))} A ${fmt(e.radius)} ${fmt(e.radius)} 0 $large $sweepFlag ${fmt(ep.x)} ${fmt(sy(ep.y))}" stroke="$color" stroke-width="$sw"$dash fill="none"/>""")
                    }
                    is CadEntity.Polyline -> if (e.points.size >= 2) {
                        val pts = e.points.joinToString(" ") { "${fmt(it.x)},${fmt(sy(it.y))}" }
                        val tag = if (e.closed) "polygon" else "polyline"
                        appendLine("""  <$tag points="$pts" stroke="$color" stroke-width="$sw"$dash fill="none"/>""")
                    }
                    is CadEntity.Dimension -> {
                        val dx = e.p2.x - e.p1.x
                        val dy = e.p2.y - e.p1.y
                        val len = hypot(dx, dy).coerceAtLeast(1e-6)
                        val nx = -dy / len * e.offset
                        val ny = dx / len * e.offset
                        val d1 = CadPoint(e.p1.x + nx, e.p1.y + ny)
                        val d2 = CadPoint(e.p2.x + nx, e.p2.y + ny)
                        val label = e.labelOverride ?: CadGeometryEngine.formatCoord(e.distance)
                        appendLine("""  <line x1="${fmt(e.p1.x)}" y1="${fmt(sy(e.p1.y))}" x2="${fmt(d1.x)}" y2="${fmt(sy(d1.y))}" stroke="$color" stroke-width="$sw" opacity="0.7"/>""")
                        appendLine("""  <line x1="${fmt(e.p2.x)}" y1="${fmt(sy(e.p2.y))}" x2="${fmt(d2.x)}" y2="${fmt(sy(d2.y))}" stroke="$color" stroke-width="$sw" opacity="0.7"/>""")
                        appendLine("""  <line x1="${fmt(d1.x)}" y1="${fmt(sy(d1.y))}" x2="${fmt(d2.x)}" y2="${fmt(sy(d2.y))}" stroke="$color" stroke-width="$sw"/>""")
                        appendLine("""  <text x="${fmt((d1.x + d2.x) / 2)}" y="${fmt(sy((d1.y + d2.y) / 2) - strokeScale)}" fill="$color" font-family="monospace" font-size="${fmt(strokeScale * 9)}" text-anchor="middle">$label</text>""")
                    }
                    is CadEntity.TextLabel -> appendLine("""  <text x="${fmt(e.position.x)}" y="${fmt(sy(e.position.y))}" fill="$color" font-family="monospace" font-size="${fmt(e.heightMm * 1.1)}">${e.text.replace("&", "&amp;").replace("<", "&lt;")}</text>""")
                }
            }
            appendLine("</svg>")
        }
    }

    private fun List<Pair<Int, String>>.d(code: Int): Double =
        firstOrNull { it.first == code }?.second?.toDoubleOrNull() ?: 0.0

    private fun argbToAci(argb: Long): Int = when (argb) {
        0xFFFB7185 -> 1 // Red
        0xFFF59E0B, 0xFFFDE68A -> 2 // Yellow
        0xFF34D399, 0xFFA3E635 -> 3 // Green
        0xFF38BDF8 -> 4 // Cyan
        0xFF60A5FA -> 5 // Blue
        0xFFA78BFA -> 6 // Magenta
        else -> 7 // White
    }

    private fun aciToArgb(aci: Int): Long = when (kotlin.math.abs(aci)) {
        1 -> 0xFFFB7185
        2 -> 0xFFF59E0B
        3 -> 0xFF34D399
        4 -> 0xFF38BDF8
        5 -> 0xFF60A5FA
        6 -> 0xFFA78BFA
        else -> 0xFFE6EDF3
    }
}
