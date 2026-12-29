package com.example.cad

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.sin

object CadGeometryEngine {

    fun computeBounds(entities: List<CadEntity>): CadBounds? {
        if (entities.isEmpty()) return null
        var minX = Double.POSITIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY

        fun include(p: CadPoint) {
            if (p.x.isFinite() && p.y.isFinite()) {
                minX = minOf(minX, p.x)
                minY = minOf(minY, p.y)
                maxX = maxOf(maxX, p.x)
                maxY = maxOf(maxY, p.y)
            }
        }

        entities.forEach { e ->
            when (e) {
                is CadEntity.Line -> {
                    include(e.start); include(e.end)
                }
                is CadEntity.Rectangle -> {
                    include(e.p1); include(e.p2)
                }
                is CadEntity.Circle -> {
                    include(CadPoint(e.center.x - e.radius, e.center.y - e.radius))
                    include(CadPoint(e.center.x + e.radius, e.center.y + e.radius))
                }
                is CadEntity.Arc -> {
                    include(e.startPoint); include(e.endPoint)
                    // Check cardinal angles inside sweep
                    val steps = 16
                    for (i in 0..steps) {
                        val ang = (e.startAngleDeg + e.sweepAngleDeg * i / steps) * PI / 180.0
                        include(CadPoint(e.center.x + e.radius * cos(ang), e.center.y + e.radius * sin(ang)))
                    }
                }
                is CadEntity.Polyline -> e.points.forEach(::include)
                is CadEntity.Dimension -> {
                    include(e.p1); include(e.p2)
                    val dx = e.p2.x - e.p1.x
                    val dy = e.p2.y - e.p1.y
                    val len = hypot(dx, dy).coerceAtLeast(1e-6)
                    val nx = -dy / len * e.offset
                    val ny = dx / len * e.offset
                    include(CadPoint(e.p1.x + nx, e.p1.y + ny))
                    include(CadPoint(e.p2.x + nx, e.p2.y + ny))
                }
                is CadEntity.TextLabel -> {
                    val estW = e.text.length * e.heightMm * 0.6
                    include(e.position)
                    include(CadPoint(e.position.x + estW, e.position.y + e.heightMm))
                }
            }
        }

        if (!minX.isFinite() || !maxX.isFinite()) return null
        return CadBounds(minX, minY, maxX, maxY)
    }

    fun findSnapPoint(
        rawWorld: CadPoint,
        entities: List<CadEntity>,
        layers: List<CadLayer>,
        gridSpacing: Double,
        snapToleranceWorld: Double,
        enableObjectSnap: Boolean,
        enableGridSnap: Boolean,
        snapSettings: SnapSettings = SnapSettings(),
        anchorPoint: CadPoint? = null
    ): SnapResult? {
        if (enableObjectSnap) {
            val visibleIds = layers.filter { it.visible }.map { it.id }.toSet()
            var bestDist = snapToleranceWorld
            var bestSnap: SnapResult? = null

            fun consider(p: CadPoint, type: SnapType) {
                val d = rawWorld.distanceTo(p)
                if (d < bestDist) {
                    bestDist = d
                    bestSnap = SnapResult(p, type)
                }
            }

            // Collect line segments for intersection & perpendicular snapping
            val segments = mutableListOf<Pair<CadPoint, CadPoint>>()

            entities.forEach { e ->
                if (e.layerId !in visibleIds) return@forEach
                when (e) {
                    is CadEntity.Line -> {
                        if (snapSettings.endpoint) {
                            consider(e.start, SnapType.ENDPOINT)
                            consider(e.end, SnapType.ENDPOINT)
                        }
                        if (snapSettings.midpoint) {
                            consider(CadPoint((e.start.x + e.end.x) / 2.0, (e.start.y + e.end.y) / 2.0), SnapType.MIDPOINT)
                        }
                        segments.add(e.start to e.end)
                    }
                    is CadEntity.Rectangle -> {
                        val c = e.corners()
                        if (snapSettings.endpoint) c.forEach { consider(it, SnapType.ENDPOINT) }
                        for (i in c.indices) {
                            val a = c[i]
                            val b = c[(i + 1) % c.size]
                            if (snapSettings.midpoint) {
                                consider(CadPoint((a.x + b.x) / 2.0, (a.y + b.y) / 2.0), SnapType.MIDPOINT)
                            }
                            segments.add(a to b)
                        }
                        if (snapSettings.center) {
                            consider(CadPoint((e.minX + e.maxX) / 2.0, (e.minY + e.maxY) / 2.0), SnapType.CENTER)
                        }
                    }
                    is CadEntity.Circle -> {
                        if (snapSettings.center) consider(e.center, SnapType.CENTER)
                        if (snapSettings.quadrant) {
                            consider(CadPoint(e.center.x + e.radius, e.center.y), SnapType.QUADRANT)
                            consider(CadPoint(e.center.x - e.radius, e.center.y), SnapType.QUADRANT)
                            consider(CadPoint(e.center.x, e.center.y + e.radius), SnapType.QUADRANT)
                            consider(CadPoint(e.center.x, e.center.y - e.radius), SnapType.QUADRANT)
                        }
                    }
                    is CadEntity.Arc -> {
                        if (snapSettings.center) consider(e.center, SnapType.CENTER)
                        if (snapSettings.endpoint) {
                            consider(e.startPoint, SnapType.ENDPOINT)
                            consider(e.endPoint, SnapType.ENDPOINT)
                        }
                    }
                    is CadEntity.Polyline -> {
                        if (snapSettings.endpoint) e.points.forEach { consider(it, SnapType.ENDPOINT) }
                        val count = if (e.closed) e.points.size else e.points.size - 1
                        for (i in 0 until count.coerceAtLeast(0)) {
                            val a = e.points[i]
                            val b = e.points[(i + 1) % e.points.size]
                            if (snapSettings.midpoint) {
                                consider(CadPoint((a.x + b.x) / 2.0, (a.y + b.y) / 2.0), SnapType.MIDPOINT)
                            }
                            segments.add(a to b)
                        }
                    }
                    is CadEntity.Dimension -> {
                        if (snapSettings.endpoint) {
                            consider(e.p1, SnapType.ENDPOINT)
                            consider(e.p2, SnapType.ENDPOINT)
                        }
                    }
                    is CadEntity.TextLabel -> if (snapSettings.endpoint) consider(e.position, SnapType.ENDPOINT)
                }
            }

            // Geometric line-line intersections
            if (snapSettings.intersection && segments.size in 2..60) {
                for (i in 0 until segments.size) {
                    val (a1, a2) = segments[i]
                    for (j in i + 1 until segments.size) {
                        val (b1, b2) = segments[j]
                        segmentIntersection(a1, a2, b1, b2)?.let { consider(it, SnapType.INTERSECTION) }
                    }
                }
            }

            // Perpendicular foot from active anchor onto nearby segment
            if (snapSettings.perpendicular && anchorPoint != null) {
                segments.forEach { (a, b) ->
                    footOfPerpendicular(anchorPoint, a, b)?.let { consider(it, SnapType.PERPENDICULAR) }
                }
            }

            if (bestSnap != null) return bestSnap
        }

        if (enableGridSnap && gridSpacing > 0.0) {
            val gx = round(rawWorld.x / gridSpacing) * gridSpacing
            val gy = round(rawWorld.y / gridSpacing) * gridSpacing
            return SnapResult(CadPoint(gx, gy), SnapType.GRID)
        }
        return null
    }

    fun segmentIntersection(a1: CadPoint, a2: CadPoint, b1: CadPoint, b2: CadPoint): CadPoint? {
        val dax = a2.x - a1.x
        val day = a2.y - a1.y
        val dbx = b2.x - b1.x
        val dby = b2.y - b1.y
        val denom = dax * dby - day * dbx
        if (abs(denom) < 1e-9) return null
        val t = ((b1.x - a1.x) * dby - (b1.y - a1.y) * dbx) / denom
        val u = ((b1.x - a1.x) * day - (b1.y - a1.y) * dax) / denom
        if (t in 0.001..0.999 && u in 0.001..0.999) {
            return CadPoint(a1.x + t * dax, a1.y + t * day)
        }
        return null
    }

    fun footOfPerpendicular(point: CadPoint, a: CadPoint, b: CadPoint): CadPoint? {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-9) return null
        val t = ((point.x - a.x) * dx + (point.y - a.y) * dy) / lenSq
        if (t in 0.0..1.0) return CadPoint(a.x + t * dx, a.y + t * dy)
        return null
    }

    fun applyPolarTracking(anchor: CadPoint, target: CadPoint, stepDeg: Double = 45.0, toleranceDeg: Double = 6.0): Pair<CadPoint, Double?> {
        val dist = anchor.distanceTo(target)
        if (dist < 1e-4) return target to null
        val angle = normalizeAngleDeg(atan2(target.y - anchor.y, target.x - anchor.x) * 180.0 / PI)
        val nearest = round(angle / stepDeg) * stepDeg
        val diff = abs(angle - nearest)
        val wrappedDiff = minOf(diff, 360.0 - diff)
        return if (wrappedDiff <= toleranceDeg) {
            val rad = nearest * PI / 180.0
            CadPoint(anchor.x + dist * cos(rad), anchor.y + dist * sin(rad)) to normalizeAngleDeg(nearest)
        } else {
            target to null
        }
    }

    fun applyOrtho(anchor: CadPoint, target: CadPoint): CadPoint {
        val dx = abs(target.x - anchor.x)
        val dy = abs(target.y - anchor.y)
        return if (dx >= dy) CadPoint(target.x, anchor.y) else CadPoint(anchor.x, target.y)
    }

    fun distancePointToSegment(p: CadPoint, a: CadPoint, b: CadPoint): Double {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-12) return p.distanceTo(a)
        val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0.0, 1.0)
        return hypot(p.x - (a.x + t * dx), p.y - (a.y + t * dy))
    }

    fun hitTest(
        worldPoint: CadPoint,
        entities: List<CadEntity>,
        layers: List<CadLayer>,
        toleranceWorld: Double
    ): CadEntity? {
        val unlockedVisible = layers.filter { it.visible && !it.locked }.map { it.id }.toSet()
        for (entity in entities.asReversed()) {
            if (entity.layerId !in unlockedVisible) continue
            val d = distanceToEntity(worldPoint, entity)
            if (d <= toleranceWorld) return entity
        }
        return null
    }

    fun distanceToEntity(p: CadPoint, e: CadEntity): Double = when (e) {
        is CadEntity.Line -> distancePointToSegment(p, e.start, e.end)
        is CadEntity.Rectangle -> {
            val c = e.corners()
            (0..3).minOf { distancePointToSegment(p, c[it], c[(it + 1) % 4]) }
        }
        is CadEntity.Circle -> abs(p.distanceTo(e.center) - e.radius)
        is CadEntity.Arc -> {
            val ang = normalizeAngleDeg(atan2(p.y - e.center.y, p.x - e.center.x) * 180.0 / PI)
            val start = normalizeAngleDeg(e.startAngleDeg)
            val inside = if (e.sweepAngleDeg >= 0) {
                normalizeAngleDeg(ang - start) <= e.sweepAngleDeg + 5.0
            } else {
                normalizeAngleDeg(start - ang) <= abs(e.sweepAngleDeg) + 5.0
            }
            if (inside) abs(p.distanceTo(e.center) - e.radius)
            else minOf(p.distanceTo(e.startPoint), p.distanceTo(e.endPoint))
        }
        is CadEntity.Polyline -> {
            if (e.points.size < 2) e.points.firstOrNull()?.distanceTo(p) ?: Double.MAX_VALUE
            else {
                val count = if (e.closed) e.points.size else e.points.size - 1
                (0 until count).minOf {
                    distancePointToSegment(p, e.points[it], e.points[(it + 1) % e.points.size])
                }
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
            minOf(
                distancePointToSegment(p, d1, d2),
                distancePointToSegment(p, e.p1, d1),
                distancePointToSegment(p, e.p2, d2)
            )
        }
        is CadEntity.TextLabel -> {
            val w = e.text.length * e.heightMm * 0.65
            val minX = e.position.x
            val maxX = e.position.x + w
            val minY = e.position.y - e.heightMm * 0.3
            val maxY = e.position.y + e.heightMm * 1.2
            val cx = p.x.coerceIn(minX, maxX)
            val cy = p.y.coerceIn(minY, maxY)
            hypot(p.x - cx, p.y - cy)
        }
    }

    fun translate(entity: CadEntity, dx: Double, dy: Double): CadEntity {
        fun shift(p: CadPoint) = CadPoint(p.x + dx, p.y + dy)
        return when (entity) {
            is CadEntity.Line -> entity.copy(start = shift(entity.start), end = shift(entity.end))
            is CadEntity.Rectangle -> entity.copy(p1 = shift(entity.p1), p2 = shift(entity.p2))
            is CadEntity.Circle -> entity.copy(center = shift(entity.center))
            is CadEntity.Arc -> entity.copy(center = shift(entity.center))
            is CadEntity.Polyline -> entity.copy(points = entity.points.map(::shift))
            is CadEntity.Dimension -> entity.copy(p1 = shift(entity.p1), p2 = shift(entity.p2))
            is CadEntity.TextLabel -> entity.copy(position = shift(entity.position))
        }
    }

    fun rotate90(entity: CadEntity): CadEntity {
        val c = entityCenter(entity)
        fun rot(p: CadPoint) = CadPoint(c.x - (p.y - c.y), c.y + (p.x - c.x))
        return when (entity) {
            is CadEntity.Line -> entity.copy(start = rot(entity.start), end = rot(entity.end))
            is CadEntity.Rectangle -> entity.copy(p1 = rot(entity.p1), p2 = rot(entity.p2))
            is CadEntity.Circle -> entity
            is CadEntity.Arc -> entity.copy(startAngleDeg = normalizeAngleDeg(entity.startAngleDeg + 90.0))
            is CadEntity.Polyline -> entity.copy(points = entity.points.map(::rot))
            is CadEntity.Dimension -> entity.copy(p1 = rot(entity.p1), p2 = rot(entity.p2))
            is CadEntity.TextLabel -> entity.copy(rotationDeg = normalizeAngleDeg(entity.rotationDeg + 90.0))
        }
    }

    fun mirrorX(entity: CadEntity): CadEntity {
        val c = entityCenter(entity)
        fun mir(p: CadPoint) = CadPoint(2 * c.x - p.x, p.y)
        return when (entity) {
            is CadEntity.Line -> entity.copy(start = mir(entity.start), end = mir(entity.end))
            is CadEntity.Rectangle -> entity.copy(p1 = mir(entity.p1), p2 = mir(entity.p2))
            is CadEntity.Circle -> entity
            is CadEntity.Arc -> entity.copy(
                startAngleDeg = normalizeAngleDeg(180.0 - entity.startAngleDeg),
                sweepAngleDeg = -entity.sweepAngleDeg
            )
            is CadEntity.Polyline -> entity.copy(points = entity.points.map(::mir))
            is CadEntity.Dimension -> entity.copy(p1 = mir(entity.p1), p2 = mir(entity.p2), offset = -entity.offset)
            is CadEntity.TextLabel -> entity
        }
    }

    fun duplicate(entity: CadEntity, offsetMm: Double = 10.0): CadEntity {
        val shifted = translate(entity, offsetMm, offsetMm)
        val id = CadEntity.newId()
        return when (shifted) {
            is CadEntity.Line -> shifted.copy(id = id)
            is CadEntity.Rectangle -> shifted.copy(id = id)
            is CadEntity.Circle -> shifted.copy(id = id)
            is CadEntity.Arc -> shifted.copy(id = id)
            is CadEntity.Polyline -> shifted.copy(id = id)
            is CadEntity.Dimension -> shifted.copy(id = id)
            is CadEntity.TextLabel -> shifted.copy(id = id)
        }
    }

    /**
     * Scales, rotates, and translates a group of CAD entities around their collective center
     * with fresh unique entity IDs for clean insertion into any active drawing.
     */
    fun scaleAndPlace(
        entities: List<CadEntity>,
        scale: Double,
        rotationDeg: Double,
        targetCenter: CadPoint
    ): List<CadEntity> {
        if (entities.isEmpty()) return emptyList()
        val s = scale.coerceIn(0.1, 20.0)
        val rad = rotationDeg * PI / 180.0
        val cosA = cos(rad)
        val sinA = sin(rad)
        val bounds = computeBounds(entities)
        val cx = bounds?.centerX ?: 0.0
        val cy = bounds?.centerY ?: 0.0

        fun xf(p: CadPoint): CadPoint {
            val sx = (p.x - cx) * s
            val sy = (p.y - cy) * s
            val rx = sx * cosA - sy * sinA
            val ry = sx * sinA + sy * cosA
            return CadPoint(targetCenter.x + rx, targetCenter.y + ry)
        }

        return entities.map { e ->
            val id = CadEntity.newId()
            when (e) {
                is CadEntity.Line -> e.copy(id = id, start = xf(e.start), end = xf(e.end))
                is CadEntity.Rectangle -> {
                    val c = e.corners().map(::xf)
                    if (abs(rotationDeg % 90.0) < 0.01 && abs(rotationDeg % 180.0) < 0.01) {
                        e.copy(id = id, p1 = c[0], p2 = c[2])
                    } else {
                        CadEntity.Polyline(id = id, layerId = e.layerId, points = c, closed = true)
                    }
                }
                is CadEntity.Circle -> e.copy(id = id, center = xf(e.center), radius = (e.radius * s).coerceAtLeast(0.1))
                is CadEntity.Arc -> e.copy(
                    id = id,
                    center = xf(e.center),
                    radius = (e.radius * s).coerceAtLeast(0.1),
                    startAngleDeg = normalizeAngleDeg(e.startAngleDeg + rotationDeg)
                )
                is CadEntity.Polyline -> e.copy(id = id, points = e.points.map(::xf))
                is CadEntity.Dimension -> e.copy(id = id, p1 = xf(e.p1), p2 = xf(e.p2), offset = e.offset * s)
                is CadEntity.TextLabel -> e.copy(
                    id = id,
                    position = xf(e.position),
                    heightMm = (e.heightMm * s).coerceAtLeast(1.0),
                    rotationDeg = normalizeAngleDeg(e.rotationDeg + rotationDeg)
                )
            }
        }
    }

    fun entityCenter(e: CadEntity): CadPoint = when (e) {
        is CadEntity.Line -> CadPoint((e.start.x + e.end.x) / 2.0, (e.start.y + e.end.y) / 2.0)
        is CadEntity.Rectangle -> CadPoint((e.p1.x + e.p2.x) / 2.0, (e.p1.y + e.p2.y) / 2.0)
        is CadEntity.Circle -> e.center
        is CadEntity.Arc -> e.center
        is CadEntity.Polyline -> {
            if (e.points.isEmpty()) CadPoint(0.0, 0.0)
            else CadPoint(e.points.map { it.x }.average(), e.points.map { it.y }.average())
        }
        is CadEntity.Dimension -> CadPoint((e.p1.x + e.p2.x) / 2.0, (e.p1.y + e.p2.y) / 2.0)
        is CadEntity.TextLabel -> e.position
    }

    fun measure(p1: CadPoint, p2: CadPoint): MeasurementReadout {
        val dx = p2.x - p1.x
        val dy = p2.y - p1.y
        val dist = hypot(dx, dy)
        val ang = normalizeAngleDeg(atan2(dy, dx) * 180.0 / PI)
        return MeasurementReadout(p1, p2, dist, dx, dy, ang)
    }

    fun normalizeAngleDeg(deg: Double): Double {
        var a = deg % 360.0
        if (a < 0) a += 360.0
        return a
    }

    fun formatCoord(v: Double): String = String.format(java.util.Locale.US, "%.2f", v)

    fun entitySummary(e: CadEntity, units: UnitSystem): String {
        val u = units.suffix
        return when (e) {
            is CadEntity.Line -> "Line  L=${formatCoord(e.length)} $u"
            is CadEntity.Rectangle -> "Rect  ${formatCoord(e.width)} × ${formatCoord(e.height)} $u"
            is CadEntity.Circle -> "Circle  Ø${formatCoord(e.radius * 2)} (R=${formatCoord(e.radius)}) $u"
            is CadEntity.Arc -> "Arc  R=${formatCoord(e.radius)} $u  ${formatCoord(e.sweepAngleDeg)}°"
            is CadEntity.Polyline -> "Polyline  ${e.points.size} pts (${if (e.closed) "Closed" else "Open"})"
            is CadEntity.Dimension -> "Dimension  ${e.labelOverride ?: "${formatCoord(e.distance)} $u"}"
            is CadEntity.TextLabel -> "Text  \"${e.text}\""
        }
    }
}
