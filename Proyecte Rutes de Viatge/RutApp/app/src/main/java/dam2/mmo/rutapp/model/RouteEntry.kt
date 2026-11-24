package dam2.mmo.rutapp.model

import kotlinx.serialization.Serializable

/*
 * MODELO (la "M" de MVVM): datos inmutables, sin nada de Android ni de Compose.
 * Todas las clases son @Serializable porque el histórico se guarda como JSON en filesDir
 * (diari_viatges.json) y se vuelve a leer al abrir la app.
 */

/** Tipo de actividad. Se guarda en el JSON por su nombre (SENDERISMO / ALPINISMO). */
@Serializable
enum class RouteType { SENDERISMO, ALPINISMO }

/** Dificultad que pide el enunciado (Fàcil, Moderada, Exigent). El texto traducido lo pone la UI. */
@Serializable
enum class Difficulty { FACIL, MODERADA, EXIGENTE }

/**
 * Nivel de riesgo meteorológico de un tramo. Lo calcula WeatherRisk y la UI lo pinta
 * (verde / ámbar / rojo) en la línea de la ruta y en los marcadores.
 */
@Serializable
enum class RiskLevel { BAJO, MEDIO, ALTO, SIN_DATOS }

/**
 * Punto del track. Se llama TrackPoint y no GeoPoint para no chocar con org.osmdroid.util.GeoPoint.
 * ele = altitud en metros (la da OpenRouteService con elevation=true); puede faltar.
 */
@Serializable
data class TrackPoint(val lat: Double, val lon: Double, val ele: Double? = null)

/** Una hora de previsión de Open-Meteo. Todo nullable porque la API puede devolver null en cualquier hora. */
@Serializable
data class HourlyWeather(
    val time: String,                    // "2026-11-24T13:00" en hora local del punto (timezone=auto)
    val temperature: Double? = null,     // °C a 2 m
    val precipitation: Double? = null,   // mm en esa hora
    val precipitationProbability: Int? = null, // %
    val weatherCode: Int? = null,        // código WMO (0 despejado, 61 lluvia, 95 tormenta...)
    val windSpeed: Double? = null,       // km/h a 10 m
    val windGusts: Double? = null,       // km/h (rachas)
    val freezingLevel: Double? = null,   // m: altitud de la isoterma 0 °C
    val snowfall: Double? = null,        // cm en esa hora
    val visibility: Double? = null,      // m
    val cloudCover: Int? = null,         // %
    val uvIndex: Double? = null,
)

/**
 * Previsión en un punto concreto de la ruta (inicio, intermedios, punto más alto, destino).
 * distanceKm = km recorridos desde el inicio: sirve para colorear cada tramo con el punto más cercano.
 */
@Serializable
data class WeatherSample(
    val point: TrackPoint,
    val distanceKm: Double,
    val hourly: List<HourlyWeather> = emptyList(),
    val sunrise: String? = null,
    val sunset: String? = null,
    val risk: RiskLevel = RiskLevel.SIN_DATOS,
)

/**
 * Una ruta del diario (la RouteEntry del enunciado, ampliada para montaña).
 * Guardamos también el track y la previsión del momento: así, al abrirla desde el histórico,
 * el mapa se ve sin volver a llamar a las APIs (y se conserva "qué tiempo se esperaba").
 */
@Serializable
data class RouteEntry(
    val id: String,
    val createdAt: Long,
    val routeName: String,
    val startPoint: String,          // lo que escribió el usuario ("Núria")
    val startLabel: String,          // lo que encontró el geocodificador ("Vall de Núria, Queralbs, España")
    val destination: String,
    val destinationLabel: String,
    val routeType: RouteType,
    val difficulty: Difficulty,
    val estimatedBudget: Double,
    val date: String,                // ISO "yyyy-MM-dd" (el enunciado pide String)
    val isSolo: Boolean,
    val notes: String,
    val track: List<TrackPoint> = emptyList(),
    val distanceKm: Double = 0.0,
    val ascentM: Double = 0.0,
    val descentM: Double = 0.0,
    val durationMin: Double = 0.0,
    val weather: List<WeatherSample> = emptyList(),
)
