package dam2.mmo.rutapp.data.export

import dam2.mmo.rutapp.model.RouteEntry
import java.util.Locale

/**
 * Genera un GPX 1.1: el formato estándar de tracks que abren Wikiloc, Komoot, OsmAnd, Garmin...
 * Así "compartir la ruta con otras apps" sirve de verdad para seguirla, no solo para leerla.
 */
object GpxBuilder {

    fun build(entry: RouteEntry): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<gpx version="1.1" creator="RutApp" xmlns="http://www.topografix.com/GPX/1/1">""")
        appendLine("  <metadata><name>${escape(entry.routeName)}</name><time>${entry.date}T00:00:00Z</time></metadata>")
        appendLine("  <trk>")
        appendLine("    <name>${escape(entry.routeName)}</name>")
        appendLine("    <desc>${escape(entry.startLabel)} → ${escape(entry.destinationLabel)}</desc>")
        appendLine("    <trkseg>")
        entry.track.forEach { p ->
            append("""      <trkpt lat="${fmt(p.lat, 6)}" lon="${fmt(p.lon, 6)}">""")
            p.ele?.let { append("<ele>${fmt(it, 1)}</ele>") }
            appendLine("</trkpt>")
        }
        appendLine("    </trkseg>")
        appendLine("  </trk>")
        appendLine("</gpx>")
    }

    /** Nombre de fichero seguro: sin espacios ni caracteres que algunos sistemas no aceptan. */
    fun fileName(entry: RouteEntry, extension: String): String {
        val base = entry.routeName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_')
        return "${base.ifEmpty { "ruta" }}_${entry.date}.$extension"
    }

    /** Un "&" o "<" en el nombre de la ruta rompería el XML si no se escapa. */
    private fun escape(text: String) = text
        .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    // Locale.US para que el separador decimal sea siempre el punto (GPX lo exige)
    private fun fmt(value: Double, decimals: Int) = String.format(Locale.US, "%.${decimals}f", value)
}
