package com.example.cad

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

data class SerializedPoint(val x: Double, val y: Double)

data class SerializedLayer(
    val id: String,
    val name: String,
    val colorArgb: Long,
    val lineWidthMm: Float,
    val style: String,
    val visible: Boolean,
    val locked: Boolean
)

data class SerializedEntity(
    val type: String,
    val id: String,
    val layerId: String,
    val x1: Double = 0.0,
    val y1: Double = 0.0,
    val x2: Double = 0.0,
    val y2: Double = 0.0,
    val radius: Double = 0.0,
    val startAngle: Double = 0.0,
    val sweepAngle: Double = 0.0,
    val points: List<SerializedPoint> = emptyList(),
    val closed: Boolean = false,
    val offset: Double = 10.0,
    val text: String = "",
    val textHeight: Double = 5.0,
    val rotation: Double = 0.0,
    val labelOverride: String? = null
)

data class SerializedDocument(
    val name: String,
    val units: String = "MM",
    val gridSpacing: Double = 10.0,
    val layers: List<SerializedLayer> = emptyList(),
    val entities: List<SerializedEntity> = emptyList()
)

object CadSerializer {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(SerializedDocument::class.java)

    fun toJson(doc: CadDocument): String {
        val dto = SerializedDocument(
            name = doc.name,
            units = doc.units.name,
            gridSpacing = doc.gridSpacing,
            layers = doc.layers.map {
                SerializedLayer(
                    id = it.id,
                    name = it.name,
                    colorArgb = it.colorArgb,
                    lineWidthMm = it.lineWidthMm,
                    style = it.style.name,
                    visible = it.visible,
                    locked = it.locked
                )
            },
            entities = doc.entities.map { e ->
                when (e) {
                    is CadEntity.Line -> SerializedEntity(
                        "LINE", e.id, e.layerId, e.start.x, e.start.y, e.end.x, e.end.y
                    )
                    is CadEntity.Rectangle -> SerializedEntity(
                        "RECT", e.id, e.layerId, e.p1.x, e.p1.y, e.p2.x, e.p2.y
                    )
                    is CadEntity.Circle -> SerializedEntity(
                        "CIRCLE", e.id, e.layerId, e.center.x, e.center.y, radius = e.radius
                    )
                    is CadEntity.Arc -> SerializedEntity(
                        "ARC", e.id, e.layerId, e.center.x, e.center.y,
                        radius = e.radius, startAngle = e.startAngleDeg, sweepAngle = e.sweepAngleDeg
                    )
                    is CadEntity.Polyline -> SerializedEntity(
                        "POLY", e.id, e.layerId,
                        points = e.points.map { SerializedPoint(it.x, it.y) },
                        closed = e.closed
                    )
                    is CadEntity.Dimension -> SerializedEntity(
                        "DIM", e.id, e.layerId, e.p1.x, e.p1.y, e.p2.x, e.p2.y,
                        offset = e.offset, labelOverride = e.labelOverride
                    )
                    is CadEntity.TextLabel -> SerializedEntity(
                        "TEXT", e.id, e.layerId, e.position.x, e.position.y,
                        text = e.text, textHeight = e.heightMm, rotation = e.rotationDeg
                    )
                }
            }
        )
        return adapter.toJson(dto)
    }

    fun fromJson(json: String, fallbackName: String = "Untitled Drawing"): CadDocument {
        return try {
            val dto = adapter.fromJson(json) ?: return CadDocument(name = fallbackName)
            val units = runCatching { UnitSystem.valueOf(dto.units) }.getOrDefault(UnitSystem.MM)
            val layers = if (dto.layers.isEmpty()) DefaultLayers.createAll() else dto.layers.map {
                CadLayer(
                    id = it.id,
                    name = it.name,
                    colorArgb = it.colorArgb,
                    lineWidthMm = it.lineWidthMm,
                    style = runCatching { LineStyle.valueOf(it.style) }.getOrDefault(LineStyle.SOLID),
                    visible = it.visible,
                    locked = it.locked
                )
            }
            val entities = dto.entities.mapNotNull { s ->
                when (s.type) {
                    "LINE" -> CadEntity.Line(s.id, s.layerId, CadPoint(s.x1, s.y1), CadPoint(s.x2, s.y2))
                    "RECT" -> CadEntity.Rectangle(s.id, s.layerId, CadPoint(s.x1, s.y1), CadPoint(s.x2, s.y2))
                    "CIRCLE" -> CadEntity.Circle(s.id, s.layerId, CadPoint(s.x1, s.y1), s.radius.coerceAtLeast(0.05))
                    "ARC" -> CadEntity.Arc(
                        s.id, s.layerId, CadPoint(s.x1, s.y1),
                        s.radius.coerceAtLeast(0.05), s.startAngle, s.sweepAngle
                    )
                    "POLY" -> CadEntity.Polyline(
                        s.id, s.layerId, s.points.map { CadPoint(it.x, it.y) }, s.closed
                    )
                    "DIM" -> CadEntity.Dimension(
                        s.id, s.layerId, CadPoint(s.x1, s.y1), CadPoint(s.x2, s.y2),
                        s.offset, s.labelOverride
                    )
                    "TEXT" -> CadEntity.TextLabel(
                        s.id, s.layerId, CadPoint(s.x1, s.y1), s.text, s.textHeight, s.rotation
                    )
                    else -> null
                }
            }
            CadDocument(
                name = dto.name.ifBlank { fallbackName },
                entities = entities,
                layers = layers,
                units = units,
                gridSpacing = dto.gridSpacing.coerceAtLeast(0.5)
            )
        } catch (_: Exception) {
            CadDocument(name = fallbackName)
        }
    }
}
