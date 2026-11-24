package dam2.mmo.rutapp.domain

import dam2.mmo.rutapp.model.HourlyWeather
import dam2.mmo.rutapp.model.RiskLevel

/**
 * Reglas para convertir la previsión en un nivel de riesgo para senderismo/alpinismo.
 * Son umbrales orientativos (no oficiales): están todos aquí juntos para poder ajustarlos en un solo sitio.
 */
object WeatherRisk {

    /** "2026-11-24T13:00" -> "13:00". Con 2 dígitos, comparar "HH:mm" como texto ordena bien las horas. */
    fun hhmm(isoDateTime: String): String =
        if (isoDateTime.length >= 16) isoDateTime.substring(11, 16) else isoDateTime

    /**
     * Horas entre la salida y la puesta del sol (cuando de verdad se camina).
     * Si la API no da sunrise/sunset usamos 07:00-19:00; si el filtro queda vacío, devolvemos todas.
     */
    fun daylightHours(hours: List<HourlyWeather>, sunrise: String?, sunset: String?): List<HourlyWeather> {
        val from = sunrise?.let(::hhmm) ?: "07:00"
        val to = sunset?.let(::hhmm) ?: "19:00"
        return hours.filter { hhmm(it.time) in from..to }.ifEmpty { hours }
    }

    /** Hora que se enseña en el marcador del mapa: las 12:00 o, si no está, la del medio. */
    fun representative(hours: List<HourlyWeather>): HourlyWeather? =
        hours.firstOrNull { hhmm(it.time) == "12:00" } ?: hours.getOrNull(hours.size / 2)

    /**
     * Evalúa el PEOR momento del día (máximos de viento/lluvia, mínimos de temperatura...).
     * Por qué el peor y no la media: en montaña lo que te obliga a darte la vuelta es el pico de viento
     * o la tormenta de una hora, no el promedio.
     * @param elevation altitud del punto, para comparar con la isoterma 0 °C.
     */
    fun evaluate(hours: List<HourlyWeather>, elevation: Double?): RiskLevel {
        if (hours.isEmpty()) return RiskLevel.SIN_DATOS

        val maxGust = hours.mapNotNull { it.windGusts }.maxOrNull() ?: 0.0
        val maxWind = hours.mapNotNull { it.windSpeed }.maxOrNull() ?: 0.0
        val maxProb = hours.mapNotNull { it.precipitationProbability }.maxOrNull() ?: 0
        val maxPrecip = hours.mapNotNull { it.precipitation }.maxOrNull() ?: 0.0
        val maxSnow = hours.mapNotNull { it.snowfall }.maxOrNull() ?: 0.0
        val minTemp = hours.mapNotNull { it.temperature }.minOrNull()
        val maxTemp = hours.mapNotNull { it.temperature }.maxOrNull()
        val minVisibility = hours.mapNotNull { it.visibility }.minOrNull()
        val minFreezing = hours.mapNotNull { it.freezingLevel }.minOrNull()
        val maxUv = hours.mapNotNull { it.uvIndex }.maxOrNull() ?: 0.0
        val codes = hours.mapNotNull { it.weatherCode }.toSet()

        val high = maxGust >= 70 || maxWind >= 50 ||
            (maxProb >= 70 && maxPrecip >= 2.0) ||
            codes.any { it in 95..99 } ||                 // tormenta eléctrica: lo más peligroso en cresta
            (minTemp != null && minTemp <= -15) ||
            maxSnow >= 2.0
        if (high) return RiskLevel.ALTO

        val medium = maxGust >= 45 || maxWind >= 30 || maxProb >= 40 ||
            codes.any { it in 71..77 || it in 85..86 || it in setOf(56, 57, 66, 67) } || // nieve o lluvia helada
            (elevation != null && minFreezing != null && minFreezing < elevation + 300) || // posible hielo en el camino
            (minVisibility != null && minVisibility < 1000) ||   // niebla: riesgo de perderse
            (minTemp != null && minTemp <= -5) ||
            (maxTemp != null && maxTemp >= 32) ||
            maxUv >= 8
        return if (medium) RiskLevel.MEDIO else RiskLevel.BAJO
    }
}
