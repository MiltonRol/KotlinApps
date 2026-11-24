package dam2.mmo.rutapp.data.remote

import dam2.mmo.rutapp.model.TrackPoint
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Acceso a Open-Meteo (https://open-meteo.com): previsión gratuita sin clave (licencia CC BY 4.0,
 * por eso la citamos en el mapa).
 */
class OpenMeteoApi(private val client: HttpClient, private val json: Json) {

    /**
     * Previsión por horas de UN día para varios puntos en UNA sola petición
     * (latitude=a,b,c&longitude=x,y,z). Devuelve una respuesta por punto, en el mismo orden.
     */
    suspend fun forecast(points: List<TrackPoint>, date: String): List<OpenMeteoResponse> {
        val element: JsonElement = client.get(BASE_URL) {
            parameter("latitude", points.joinToString(",") { fmt(it.lat) })
            parameter("longitude", points.joinToString(",") { fmt(it.lon) })
            // Pasamos la altitud real del sendero: Open-Meteo corrige la temperatura con ella.
            // Sin esto usaría la altitud media de su celda (en un valle o una cima puede haber 1000 m de error).
            if (points.all { it.ele != null }) {
                parameter("elevation", points.joinToString(",") { it.ele!!.roundToInt().toString() })
            }
            parameter("hourly", HOURLY_VARIABLES)
            parameter("daily", "sunrise,sunset")
            parameter("timezone", "auto")       // horas en la hora local del punto, no en UTC
            parameter("start_date", date)
            parameter("end_date", date)
        }.body()

        // Trampa de la API: con varios puntos devuelve un ARRAY JSON, con uno solo un OBJETO.
        // Leemos primero como JsonElement genérico y decidimos.
        return if (element is JsonArray) {
            element.map { json.decodeFromJsonElement(OpenMeteoResponse.serializer(), it) }
        } else {
            listOf(json.decodeFromJsonElement(OpenMeteoResponse.serializer(), element))
        }
    }

    /** Locale.US: con el locale del móvil (es/ca) saldría "41,5" y la coma rompería la lista de coordenadas. */
    private fun fmt(value: Double) = String.format(Locale.US, "%.5f", value)

    private companion object {
        const val BASE_URL = "https://api.open-meteo.com/v1/forecast"
        const val HOURLY_VARIABLES =
            "temperature_2m,precipitation,precipitation_probability,weather_code," +
                "wind_speed_10m,wind_gusts_10m,freezing_level_height,snowfall," +
                "visibility,cloud_cover,uv_index"
    }
}

/* --- DTOs de Open-Meteo. Las listas son paralelas: hourly.temperature[i] corresponde a hourly.time[i]. --- */

@Serializable
data class OpenMeteoResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val elevation: Double? = null,
    val hourly: OpenMeteoHourly? = null,
    val daily: OpenMeteoDaily? = null,
)

@Serializable
data class OpenMeteoHourly(
    val time: List<String> = emptyList(),
    // @SerialName: el nombre del JSON (snake_case) no coincide con el de Kotlin (camelCase)
    @SerialName("temperature_2m") val temperature: List<Double?> = emptyList(),
    val precipitation: List<Double?> = emptyList(),
    @SerialName("precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int?> = emptyList(),
    @SerialName("wind_speed_10m") val windSpeed: List<Double?> = emptyList(),
    @SerialName("wind_gusts_10m") val windGusts: List<Double?> = emptyList(),
    @SerialName("freezing_level_height") val freezingLevel: List<Double?> = emptyList(),
    val snowfall: List<Double?> = emptyList(),
    val visibility: List<Double?> = emptyList(),
    @SerialName("cloud_cover") val cloudCover: List<Int?> = emptyList(),
    @SerialName("uv_index") val uvIndex: List<Double?> = emptyList(),
)

@Serializable
data class OpenMeteoDaily(
    val sunrise: List<String> = emptyList(),
    val sunset: List<String> = emptyList(),
)
