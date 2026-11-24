package dam2.mmo.rutapp.domain

import dam2.mmo.rutapp.model.TrackPoint
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.tan
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Cálculos geográficos puros (sin Android) -> se pueden probar con tests JVM normales (GeoUtilsTest).
 */
object GeoUtils {
    private const val EARTH_RADIUS_KM = 6371.0

    /** Mitad del ancho del mundo en Web Mercator (EPSG:3857), en metros. */
    private const val MERCATOR_HALF_WORLD = 20037508.34

    /*
     * Conversión grados <-> Web Mercator (metros). La usan Waymarked Trails y casi todos los mapas web.
     * x crece hacia el este (lineal con la longitud); y crece hacia el norte pero NO es lineal con la latitud.
     */
    fun lonToMercatorX(lon: Double) = lon * MERCATOR_HALF_WORLD / 180.0

    fun latToMercatorY(lat: Double) = ln(tan((90.0 + lat) * PI / 360.0)) / (PI / 180.0) * MERCATOR_HALF_WORLD / 180.0

    fun mercatorXToLon(x: Double) = x / MERCATOR_HALF_WORLD * 180.0

    fun mercatorYToLat(y: Double) = 180.0 / PI * (2 * atan(exp(y / MERCATOR_HALF_WORLD * PI)) - PI / 2)

    /** Por debajo de esta distancia no merece la pena pedir tiempo en puntos intermedios. */
    private const val MIN_KM_FOR_INTERMEDIATE = 2.0

    /** Distancia "en línea recta sobre la esfera" (fórmula de haversine) entre dos puntos, en km. */
    fun haversineKm(a: TrackPoint, b: TrackPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(sqrt(h))
    }

    /**
     * Km acumulados en cada punto del track (out[0] = 0, out[last] = longitud total).
     * DoubleArray en vez de List<Double> porque un track puede tener miles de puntos (evita boxing).
     */
    fun cumulativeKm(track: List<TrackPoint>): DoubleArray {
        val out = DoubleArray(track.size)
        for (i in 1 until track.size) out[i] = out[i - 1] + haversineKm(track[i - 1], track[i])
        return out
    }

    /**
     * Elige en qué puntos del track pedir la previsión (índices ordenados):
     *  - siempre inicio y destino,
     *  - el punto más alto (clave en alpinismo: es donde más frío y viento hará),
     *  - y puntos repartidos a distancias iguales hasta llegar a maxSamples.
     * Por qué no todos los puntos: Open-Meteo acepta varias coordenadas por petición, pero
     * cientos de puntos harían la URL enorme y el mapa ilegible.
     */
    fun sampleIndices(track: List<TrackPoint>, cum: DoubleArray, maxSamples: Int = 8): List<Int> {
        if (track.isEmpty()) return emptyList()
        if (track.size == 1) return listOf(0)
        val last = track.lastIndex
        // sortedSetOf: evita duplicados (p. ej. si el punto más alto es el destino) y deja los índices ordenados
        val result = sortedSetOf(0, last)
        val highest = track.indices.maxByOrNull { track[it].ele ?: Double.NEGATIVE_INFINITY }
        if (highest != null && track[highest].ele != null) result += highest

        val total = cum[last]
        val intermediate = if (total < MIN_KM_FOR_INTERMEDIATE) 0 else (maxSamples - result.size).coerceAtLeast(0)
        for (k in 1..intermediate) {
            val target = total * k / (intermediate + 1)
            val idx = cum.indexOfFirst { it >= target }
            if (idx >= 0) result += idx
        }
        return result.toList()
    }
}
