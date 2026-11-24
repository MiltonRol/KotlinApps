package dam2.mmo.rutapp.data.remote

import dam2.mmo.rutapp.domain.GeoUtils
import dam2.mmo.rutapp.model.HikingTrail
import dam2.mmo.rutapp.model.MapViewport
import dam2.mmo.rutapp.model.TrackPoint
import dam2.mmo.rutapp.model.TrailGroup
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.util.Locale

/**
 * Waymarked Trails (https://hiking.waymarkedtrails.org): senderos marcados de OSM (GR, PR, SL, E-xx...).
 * Ventaja frente a Overpass: rápido, respuestas pequeñas y servidor pensado para esto.
 * Trampa: su API trabaja en coordenadas Web Mercator (metros, EPSG:3857), no en grados.
 */
class WaymarkedTrailsApi(private val client: HttpClient) {

    /** Senderos que pasan por la zona visible (solo nombre/ref/grupo, sin trazado). */
    suspend fun trailsIn(box: MapViewport, limit: Int = 30): List<HikingTrail> {
        val bbox = listOf(
            GeoUtils.lonToMercatorX(box.west), GeoUtils.latToMercatorY(box.south),
            GeoUtils.lonToMercatorX(box.east), GeoUtils.latToMercatorY(box.north),
        ).joinToString(",") { String.format(Locale.US, "%.0f", it) }

        val response: WmtListResponse = client.get("$BASE_URL/list/by_area") {
            parameter("bbox", bbox)
            parameter("limit", limit)
        }.body()

        return response.results.map {
            HikingTrail(
                id = it.id,
                type = it.type,
                name = it.name ?: it.ref ?: "#${it.id}",
                ref = it.ref,
                group = runCatching { TrailGroup.valueOf(it.group ?: "") }.getOrDefault(TrailGroup.OTRO),
                itinerary = it.itinerary,
            )
        }
    }

    /**
     * Trazado del sendero: lista de líneas en grados (lat/lon).
     * El detalle devuelve un árbol (route -> main -> ways -> geometry LineString) en Mercator;
     * lo recorremos en orden y nos quedamos con cada LineString.
     */
    suspend fun trailLines(trail: HikingTrail): List<List<TrackPoint>> {
        val details: JsonElement = client.get("$BASE_URL/details/${trail.type}/${trail.id}").body()
        val route = (details as? JsonObject)?.get("route") ?: return emptyList()
        val lines = mutableListOf<List<TrackPoint>>()
        collectLineStrings(route, lines)
        return lines
    }

    /** Recorrido en profundidad del JSON buscando objetos {"type":"LineString","coordinates":[[x,y],...]}. */
    private fun collectLineStrings(element: JsonElement, out: MutableList<List<TrackPoint>>) {
        when (element) {
            is JsonObject -> {
                val isLine = (element["type"] as? JsonPrimitive)?.contentOrNull == "LineString"
                val coords = element["coordinates"] as? JsonArray
                if (isLine && coords != null) {
                    out += coords.mapNotNull { pair ->
                        val xy = pair as? JsonArray ?: return@mapNotNull null
                        val x = (xy.getOrNull(0) as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
                        val y = (xy.getOrNull(1) as? JsonPrimitive)?.doubleOrNull ?: return@mapNotNull null
                        TrackPoint(GeoUtils.mercatorYToLat(y), GeoUtils.mercatorXToLon(x))
                    }
                } else {
                    // "appendices" son tramos alternativos/accesos: no forman parte del recorrido principal
                    element.filterKeys { it != "appendices" }.values.forEach { collectLineStrings(it, out) }
                }
            }
            is JsonArray -> element.forEach { collectLineStrings(it, out) }
            else -> Unit
        }
    }

    companion object {
        private const val BASE_URL = "https://hiking.waymarkedtrails.org/api/v1"

        /** Capa de teselas transparente con los senderos dibujados (se superpone al mapa topográfico). */
        const val TILE_URL = "https://tile.waymarkedtrails.org/hiking/"
    }
}

@Serializable
data class WmtListResponse(val results: List<WmtRoute> = emptyList())

@Serializable
data class WmtRoute(
    val type: String = "relation",
    val id: Long,
    val name: String? = null,
    val ref: String? = null,
    val group: String? = null,
    val itinerary: List<String> = emptyList(),
)
