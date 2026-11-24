package dam2.mmo.rutapp.data

import dam2.mmo.rutapp.data.remote.OpenMeteoApi
import dam2.mmo.rutapp.data.remote.OpenMeteoResponse
import dam2.mmo.rutapp.data.remote.OrsApi
import dam2.mmo.rutapp.domain.GeoUtils
import dam2.mmo.rutapp.domain.WeatherRisk
import dam2.mmo.rutapp.model.HourlyWeather
import dam2.mmo.rutapp.model.TrackPoint
import dam2.mmo.rutapp.model.WeatherSample
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.ServerResponseException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** Errores "de negocio" que la UI sabe explicar al usuario (cada uno tiene su texto traducido). */
enum class RouteError {
    MISSING_API_KEY, INVALID_API_KEY, QUOTA_EXCEEDED,
    START_NOT_FOUND, DESTINATION_NOT_FOUND, ROUTE_NOT_FOUND,
    WEATHER_UNAVAILABLE, SERVER_ERROR, NETWORK, UNEXPECTED,
}

class RouteException(val error: RouteError, cause: Throwable? = null) : Exception(error.name, cause)

/**
 * Un extremo de la ruta: el texto que ve el usuario y, si lo eligió en el mapa, sus coordenadas.
 * Con coordenadas no hace falta geocodificar (y no hay riesgo de que el nombre lleve a otro sitio).
 */
data class PlaceQuery(val text: String, val point: TrackPoint? = null)

/** Resultado de planificar: lo que el ViewModel necesita para construir la RouteEntry. */
data class PlannedRoute(
    val startLabel: String,
    val destinationLabel: String,
    val track: List<TrackPoint>,
    val distanceKm: Double,
    val ascentM: Double,
    val descentM: Double,
    val durationMin: Double,
    val weather: List<WeatherSample>,
)

/**
 * Junta las dos APIs: texto inicio/destino -> coordenadas -> ruta a pie -> previsión en varios puntos.
 * El ViewModel solo llama a planRoute() y no sabe nada de HTTP ni de GeoJSON.
 */
class RouteRepository(private val ors: OrsApi, private val meteo: OpenMeteoApi) {

    suspend fun planRoute(
        start: PlaceQuery,
        destination: PlaceQuery,
        via: List<TrackPoint>,
        date: String,
    ): PlannedRoute {
        if (!ors.hasApiKey) throw RouteException(RouteError.MISSING_API_KEY)

        // 1) Resolver inicio y destino. Solo se geocodifican los que no traen coordenadas del mapa.
        //    En PARALELO (async): son independientes, así tarda la mitad.
        //    coroutineScope: si una falla, cancela la otra y propaga el error (concurrencia estructurada).
        val (startResolved, destResolved) = try {
            coroutineScope {
                val a = async { resolve(start) }
                val b = async { resolve(destination) }
                a.await() to b.await()
            }
        } catch (e: ClientRequestException) {
            throw orsError(e)
        } catch (e: ServerResponseException) {
            throw RouteException(RouteError.SERVER_ERROR, e)
        }
        startResolved ?: throw RouteException(RouteError.START_NOT_FOUND)
        destResolved ?: throw RouteException(RouteError.DESTINATION_NOT_FOUND)

        // 2) Ruta de senderismo inicio -> (puntos de paso del sendero elegido) -> destino. ORS usa [lon, lat].
        val coordinates = buildList {
            add(listOf(startResolved.second.lon, startResolved.second.lat))
            via.forEach { add(listOf(it.lon, it.lat)) }
            add(listOf(destResolved.second.lon, destResolved.second.lat))
        }
        val route = try {
            ors.hikingRoute(coordinates)
        } catch (e: ClientRequestException) {
            throw orsError(e)
        } catch (e: ServerResponseException) {
            throw RouteException(RouteError.SERVER_ERROR, e)
        } ?: throw RouteException(RouteError.ROUTE_NOT_FOUND)

        // GeoJSON [lon, lat, ele] -> TrackPoint(lat, lon, ele)
        val track = route.geometry.coordinates
            .filter { it.size >= 2 }
            .map { TrackPoint(lat = it[1], lon = it[0], ele = it.getOrNull(2)) }
        if (track.size < 2) throw RouteException(RouteError.ROUTE_NOT_FOUND)

        // 3) Puntos donde pediremos el tiempo y previsión en una sola petición
        val cum = GeoUtils.cumulativeKm(track)
        val indices = GeoUtils.sampleIndices(track, cum)
        val forecasts = try {
            meteo.forecast(indices.map { track[it] }, date)
        } catch (e: ClientRequestException) {
            // Open-Meteo responde 400 si la fecha está fuera de rango, por ejemplo
            throw RouteException(RouteError.WEATHER_UNAVAILABLE, e)
        } catch (e: ServerResponseException) {
            throw RouteException(RouteError.WEATHER_UNAVAILABLE, e)
        }
        val samples = indices.mapIndexed { i, trackIndex ->
            buildSample(track[trackIndex], cum[trackIndex], forecasts.getOrNull(i))
        }

        return PlannedRoute(
            startLabel = startResolved.first,
            destinationLabel = destResolved.first,
            track = track,
            distanceKm = route.properties.summary.distance / 1000.0,
            ascentM = route.properties.ascent ?: 0.0,
            descentM = route.properties.descent ?: 0.0,
            durationMin = route.properties.summary.duration / 60.0,
            weather = samples,
        )
    }

    /** (etiqueta, coordenadas) de un extremo, o null si el geocodificador no lo encuentra. */
    private suspend fun resolve(place: PlaceQuery): Pair<String, TrackPoint>? {
        place.point?.let { return place.text to it }
        val feature = ors.geocode(place.text) ?: return null
        val c = feature.geometry.coordinates
        if (c.size < 2) return null
        return (feature.properties.label ?: place.text) to TrackPoint(lat = c[1], lon = c[0])
    }

    /**
     * Nombre del lugar en unas coordenadas (pulsación larga). Devuelve null si no hay clave o falla:
     * no es grave, la Vista mostrará las coordenadas como nombre.
     */
    suspend fun reverseGeocode(point: TrackPoint): String? {
        if (!ors.hasApiKey) return null
        return try {
            ors.reverseGeocode(point.lat, point.lon)?.properties?.let { it.name ?: it.label }
        } catch (e: ClientRequestException) {
            null
        } catch (e: ServerResponseException) {
            null
        } catch (e: java.io.IOException) {
            null
        }
    }

    /** Traduce el código HTTP de OpenRouteService a un error comprensible. */
    private fun orsError(e: ClientRequestException): RouteException = RouteException(
        when (e.response.status.value) {
            401, 403 -> RouteError.INVALID_API_KEY
            429 -> RouteError.QUOTA_EXCEEDED          // límite diario del plan gratuito
            else -> RouteError.ROUTE_NOT_FOUND        // 400/404: puntos sin sendero cercano o ruta demasiado larga
        },
        e,
    )

    /** Convierte las listas paralelas de Open-Meteo en una lista de HourlyWeather y calcula el riesgo. */
    private fun buildSample(point: TrackPoint, km: Double, forecast: OpenMeteoResponse?): WeatherSample {
        val h = forecast?.hourly
        val hours = h?.time?.mapIndexed { i, time ->
            HourlyWeather(
                time = time,
                temperature = h.temperature.getOrNull(i),
                precipitation = h.precipitation.getOrNull(i),
                precipitationProbability = h.precipitationProbability.getOrNull(i),
                weatherCode = h.weatherCode.getOrNull(i),
                windSpeed = h.windSpeed.getOrNull(i),
                windGusts = h.windGusts.getOrNull(i),
                freezingLevel = h.freezingLevel.getOrNull(i),
                snowfall = h.snowfall.getOrNull(i),
                visibility = h.visibility.getOrNull(i),
                cloudCover = h.cloudCover.getOrNull(i),
                uvIndex = h.uvIndex.getOrNull(i),
            )
        } ?: emptyList()
        val sunrise = forecast?.daily?.sunrise?.firstOrNull()
        val sunset = forecast?.daily?.sunset?.firstOrNull()
        val daylight = WeatherRisk.daylightHours(hours, sunrise, sunset)
        return WeatherSample(
            point = point,
            distanceKm = km,
            hourly = hours,
            sunrise = sunrise,
            sunset = sunset,
            risk = WeatherRisk.evaluate(daylight, point.ele),
        )
    }
}
