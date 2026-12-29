package com.example.cad

data class VectorExportOptions(
    val includeDimensions: Boolean = true,
    val includeTextLabels: Boolean = true,
    val includeHiddenAndCenter: Boolean = true,
    val svgLightBackground: Boolean = false
)

object VectorExportModule {

    fun filterDocument(doc: CadDocument, options: VectorExportOptions): CadDocument {
        val filteredEntities = doc.entities.filter { e ->
            when {
                e is CadEntity.Dimension && !options.includeDimensions -> false
                e is CadEntity.TextLabel && !options.includeTextLabels -> false
                !options.includeHiddenAndCenter &&
                    (e.layerId == DefaultLayers.HIDDEN || e.layerId == DefaultLayers.CENTER) -> false
                else -> true
            }
        }
        return doc.copy(entities = filteredEntities)
    }

    fun buildDxf(doc: CadDocument, options: VectorExportOptions = VectorExportOptions()): String =
        DxfCodec.exportDxf(filterDocument(doc, options))

    fun buildSvg(doc: CadDocument, options: VectorExportOptions = VectorExportOptions()): String {
        val raw = DxfCodec.exportSvg(filterDocument(doc, options))
        return if (options.svgLightBackground) {
            raw.replace("""fill="#0A0F14"""", """fill="#FFFFFF"""")
                .replace("""stroke="#E6EDF3"""", """stroke="#0F172A"""")
                .replace("""fill="#FDE68A"""", """fill="#92400E"""")
        } else {
            raw
        }
    }

    fun formatByteSize(text: String): String {
        val bytes = text.toByteArray(Charsets.UTF_8).size
        return when {
            bytes < 1024 -> "$bytes B"
            else -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
        }
    }
}
