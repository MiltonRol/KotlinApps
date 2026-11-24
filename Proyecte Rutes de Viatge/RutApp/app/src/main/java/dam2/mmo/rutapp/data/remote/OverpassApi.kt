package dam2.mmo.rutapp.data.remote

import dam2.mmo.rutapp.model.MapViewport
import dam2.mmo.rutapp.model.Poi
import dam2.mmo.rutapp.model.PoiType
import dam2.mmo.rutapp.model.TrackPoint
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.forms.submitForm
import io.ktor.http.parameters
import kotlinx.serialization.Serializable
import java.io.IOException
import java.util.Locale

/**
 * Overpass API: consultas sobre los datos de OpenStreetMap (cimas, refugios, inicios de sendero).
 *
 * OJO: los servidores públicos van muy cargados (devuelven 502/504 o 429 a menudo) y piden un uso moderado.
 * Por eso: varios servidores de respaldo, una sola consulta por zona (caché en ExploreRepository)
 * y solo con el mapa bastante acercado (ExploreViewModel).
 */
class OverpassApi(private val client: HttpClient) {

    suspend fun mountainPois(box: MapViewport): List<Poi> {
        val bbox = listOf(box.south, box.west, box.north, box.east).joinToString(",") { String.format(Locale.US, "%.5f", it) }
        // QL de Overpass: unión ( ... ) de cimas con nombre, refugios (nodo o edificio) e inicios de sendero.
        // "out center" da un punto central también para los refugios dibujados como polígono (way).
        val query = """
            [out:json][timeout:20];
            (
              node["natural"="peak"]["name"]($bbox);
              node["tourism"~"^(alpine_hut|wilderness_hut)$"]($bbox);
              way["tourism"~"^(alpine_hut|wilderness_hut)$"]($bbox);
              node["highway"="trailhead"]($bbox);
            );
            out center $MAX_RESULTS;
        """.trimIndent()

        var lastError: Exception? = null
        for (endpoint in ENDPOINTS) {
            try {
                // Overpass recibe la consulta en un formulario POST (campo "data"), no en JSON
                val response: OverpassResponse = client.submitForm(
                    url = endpoint,
                    formParameters = parameters { append("data", query) },
                ).body()
                return response.elements.mapNotNull(::toPoi)
            } catch (e: ServerResponseException) {   // 502/504: servidor saturado -> probamos el siguiente
                lastError = e
            } catch (e: ClientRequestException) {    // 429: demasiadas peticiones -> siguiente
                lastError = e
            } catch (e: IOException) {               // timeout o servidor inaccesible -> siguiente
                lastError = e
            }
        }
        throw lastError ?: IOException("Overpass no disponible")
    }

    private fun toPoi(e: OverpassElement): Poi? {
        val lat = e.lat ?: e.center?.lat ?: return null
        val lon = e.lon ?: e.center?.lon ?: return null
        val type = when {
            e.tags["natural"] == "peak" -> PoiType.CIMA
            e.tags["highway"] == "trailhead" -> PoiType.INICIO_SENDERO
            else -> PoiType.REFUGIO
        }
        // ele en OSM es texto libre: "2913", "2913 m", "2913.5"... nos quedamos con el número inicial
        val ele = e.tags["ele"]?.trim()?.takeWhile { it.isDigit() || it == '.' }?.toDoubleOrNull()
        // id único aunque un nodo y un way tengan el mismo número: los ways se pasan a negativo
        val id = if (e.type == "way") -e.id else e.id
        return Poi(id, type, e.tags["name"], TrackPoint(lat, lon, ele), ele)
    }

    private companion object {
        const val MAX_RESULTS = 250
        val ENDPOINTS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.private.coffee/api/interpreter",
            "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
        )
    }
}

@Serializable
data class OverpassResponse(val elements: List<OverpassElement> = emptyList())

@Serializable
data class OverpassElement(
    val type: String,
    val id: Long,
    val lat: Double? = null,
    val lon: Double? = null,
    val center: OverpassLatLon? = null,
    val tags: Map<String, String> = emptyMap(),
)

@Serializable
data class OverpassLatLon(val lat: Double, val lon: Double)
