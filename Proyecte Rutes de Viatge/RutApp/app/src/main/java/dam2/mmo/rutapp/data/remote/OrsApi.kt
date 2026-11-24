package dam2.mmo.rutapp.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType

/**
 * Acceso a OpenRouteService (https://openrouteservice.org), datos de OpenStreetMap para toda Europa.
 * Solo sabe hacer peticiones HTTP; decidir qué hacer con los errores es cosa de RouteRepository.
 */
class OrsApi(private val client: HttpClient, private val apiKey: String) {

    val hasApiKey: Boolean get() = apiKey.isNotBlank()

    /**
     * Texto -> coordenadas ("Refugi de Colomina" -> lon/lat). Devuelve el mejor resultado o null.
     * boundary.rect limita la búsqueda a Europa: evita que "Benasque" acabe en otro continente.
     */
    suspend fun geocode(text: String): GeocodeFeature? {
        val response: GeocodeResponse = client.get("$BASE_URL/geocode/search") {
            parameter("api_key", apiKey)       // en el geocodificador la clave va en la URL
            parameter("text", text)
            parameter("size", 1)
            parameter("boundary.rect.min_lon", -25.0)
            parameter("boundary.rect.min_lat", 34.0)
            parameter("boundary.rect.max_lon", 45.0)
            parameter("boundary.rect.max_lat", 72.0)
        }.body()
        return response.features.firstOrNull()
    }

    /**
     * Coordenadas -> nombre del lugar (para la pulsación larga en el mapa). null si no encuentra nada.
     */
    suspend fun reverseGeocode(lat: Double, lon: Double): GeocodeFeature? {
        val response: GeocodeResponse = client.get("$BASE_URL/geocode/reverse") {
            parameter("api_key", apiKey)
            parameter("point.lat", lat)
            parameter("point.lon", lon)
            parameter("size", 1)
        }.body()
        return response.features.firstOrNull()
    }

    /**
     * Ruta a pie por senderos (perfil foot-hiking) pasando por los puntos [lon, lat] en orden
     * (inicio, puntos de paso opcionales, destino).
     * Pedimos /geojson para recibir la geometría como lista de coordenadas (y no como polilínea codificada).
     */
    suspend fun hikingRoute(coordinates: List<List<Double>>): DirectionsFeature? {
        val response: DirectionsResponse = client.post("$BASE_URL/v2/directions/foot-hiking/geojson") {
            header(HttpHeaders.Authorization, apiKey)   // en directions la clave va en la cabecera
            contentType(ContentType.Application.Json)
            setBody(DirectionsRequest(coordinates = coordinates))
        }.body()
        return response.features.firstOrNull()
    }

    private companion object {
        const val BASE_URL = "https://api.openrouteservice.org"
    }
}
