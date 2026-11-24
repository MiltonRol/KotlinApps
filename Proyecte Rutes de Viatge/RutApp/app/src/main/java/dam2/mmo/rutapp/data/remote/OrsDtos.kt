package dam2.mmo.rutapp.data.remote

import kotlinx.serialization.Serializable

/*
 * DTOs (Data Transfer Objects) de OpenRouteService: copian SOLO la parte del JSON que usamos.
 * Se mantienen separados del modelo (RouteEntry) para que un cambio en la API no toque la app entera.
 * Ojo: en GeoJSON las coordenadas van como [longitud, latitud, (altitud)], al revés de lo habitual.
 */

// --- Geocode: GET /geocode/search ---
@Serializable
data class GeocodeResponse(val features: List<GeocodeFeature> = emptyList())

@Serializable
data class GeocodeFeature(
    val geometry: PointGeometry,
    val properties: GeocodeProperties = GeocodeProperties(),
)

@Serializable
data class PointGeometry(val coordinates: List<Double>)

@Serializable
data class GeocodeProperties(
    val label: String? = null,   // nombre largo: "Puigmal, Queralbs, GI, España"
    val name: String? = null,    // nombre corto: "Puigmal"
)

// --- Directions: POST /v2/directions/foot-hiking/geojson ---
@Serializable
data class DirectionsRequest(
    val coordinates: List<List<Double>>,   // [[lon, lat], [lon, lat]]
    val elevation: Boolean = true,         // pide la altitud de cada punto (3ª coordenada) + ascent/descent
    val instructions: Boolean = false,     // no necesitamos el "gire a la izquierda": respuesta más pequeña
)

@Serializable
data class DirectionsResponse(val features: List<DirectionsFeature> = emptyList())

@Serializable
data class DirectionsFeature(
    val geometry: LineGeometry,
    val properties: DirectionsProperties = DirectionsProperties(),
)

@Serializable
data class LineGeometry(val coordinates: List<List<Double>>)

@Serializable
data class DirectionsProperties(
    val summary: RouteSummaryDto = RouteSummaryDto(),
    val ascent: Double? = null,
    val descent: Double? = null,
)

@Serializable
data class RouteSummaryDto(
    val distance: Double = 0.0,   // metros
    val duration: Double = 0.0,   // segundos
)
