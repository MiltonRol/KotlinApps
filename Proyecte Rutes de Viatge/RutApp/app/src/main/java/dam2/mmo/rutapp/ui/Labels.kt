package dam2.mmo.rutapp.ui

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import dam2.mmo.rutapp.R
import dam2.mmo.rutapp.data.RouteError
import dam2.mmo.rutapp.model.DarkMode
import dam2.mmo.rutapp.model.Difficulty
import dam2.mmo.rutapp.model.PoiType
import dam2.mmo.rutapp.model.TrailGroup
import dam2.mmo.rutapp.model.RiskLevel
import dam2.mmo.rutapp.model.RouteType
import dam2.mmo.rutapp.model.ThemeFamily

/*
 * Traducción de enums del modelo a textos (strings.xml) y colores.
 * Está en la capa UI a propósito: el modelo no debe conocer R ni Compose.
 */

@StringRes
fun Difficulty.labelRes(): Int = when (this) {
    Difficulty.FACIL -> R.string.difficulty_easy
    Difficulty.MODERADA -> R.string.difficulty_moderate
    Difficulty.EXIGENTE -> R.string.difficulty_hard
}

/** Color de la "insignia" de dificultad en la postal. */
fun Difficulty.badgeColor(): Color = when (this) {
    Difficulty.FACIL -> Color(0xFF2E7D32)
    Difficulty.MODERADA -> Color(0xFFEF8F00)
    Difficulty.EXIGENTE -> Color(0xFFC62828)
}

@StringRes
fun RouteType.labelRes(): Int = when (this) {
    RouteType.SENDERISMO -> R.string.route_type_hiking
    RouteType.ALPINISMO -> R.string.route_type_alpinism
}

@StringRes
fun RiskLevel.labelRes(): Int = when (this) {
    RiskLevel.BAJO -> R.string.risk_low
    RiskLevel.MEDIO -> R.string.risk_medium
    RiskLevel.ALTO -> R.string.risk_high
    RiskLevel.SIN_DATOS -> R.string.risk_unknown
}

/**
 * Colores de riesgo FIJOS (no dependen del tema): en un mapa topográfico lleno de verdes y marrones
 * hacen falta colores muy reconocibles, como un semáforo.
 */
fun RiskLevel.color(): Color = when (this) {
    RiskLevel.BAJO -> Color(0xFF2E7D32)
    RiskLevel.MEDIO -> Color(0xFFF9A825)
    RiskLevel.ALTO -> Color(0xFFC62828)
    RiskLevel.SIN_DATOS -> Color(0xFF757575)
}

@StringRes
fun PoiType.labelRes(): Int = when (this) {
    PoiType.CIMA -> R.string.poi_peak
    PoiType.REFUGIO -> R.string.poi_hut
    PoiType.INICIO_SENDERO -> R.string.poi_trailhead
}

@StringRes
fun TrailGroup.labelRes(): Int = when (this) {
    TrailGroup.INT -> R.string.trail_group_int
    TrailGroup.NAT -> R.string.trail_group_nat
    TrailGroup.REG -> R.string.trail_group_reg
    TrailGroup.LOC -> R.string.trail_group_loc
    TrailGroup.OTRO -> R.string.trail_group_other
}

@StringRes
fun ThemeFamily.labelRes(): Int = when (this) {
    ThemeFamily.VERDE_MONTANA -> R.string.theme_green
    ThemeFamily.ALPINO -> R.string.theme_alpine
}

@StringRes
fun DarkMode.labelRes(): Int = when (this) {
    DarkMode.SISTEMA -> R.string.dark_mode_system
    DarkMode.CLARO -> R.string.dark_mode_light
    DarkMode.OSCURO -> R.string.dark_mode_dark
}

@StringRes
fun RouteError.messageRes(): Int = when (this) {
    RouteError.MISSING_API_KEY -> R.string.route_error_missing_key
    RouteError.INVALID_API_KEY -> R.string.route_error_invalid_key
    RouteError.QUOTA_EXCEEDED -> R.string.route_error_quota
    RouteError.START_NOT_FOUND -> R.string.route_error_start_not_found
    RouteError.DESTINATION_NOT_FOUND -> R.string.route_error_destination_not_found
    RouteError.ROUTE_NOT_FOUND -> R.string.route_error_no_route
    RouteError.WEATHER_UNAVAILABLE -> R.string.route_error_weather
    RouteError.SERVER_ERROR -> R.string.route_error_server
    RouteError.NETWORK -> R.string.route_error_network
    RouteError.UNEXPECTED -> R.string.route_error_unexpected
}

/** Códigos WMO de Open-Meteo agrupados en iconos (emoji) y descripciones. */
object WeatherCodes {
    fun emoji(code: Int?): String = when (code) {
        0 -> "☀️"
        1 -> "🌤️"
        2 -> "⛅"
        3 -> "☁️"
        45, 48 -> "🌫️"
        51, 53, 55, 80, 81, 82 -> "🌦️"
        56, 57, 66, 67 -> "🧊"
        61, 63, 65 -> "🌧️"
        71, 73, 75, 77 -> "❄️"
        85, 86 -> "🌨️"
        95, 96, 99 -> "⛈️"
        else -> "❔"
    }

    @StringRes
    fun descriptionRes(code: Int?): Int = when (code) {
        0 -> R.string.wc_clear
        1, 2 -> R.string.wc_partly_cloudy
        3 -> R.string.wc_cloudy
        45, 48 -> R.string.wc_fog
        51, 53, 55 -> R.string.wc_drizzle
        56, 57, 66, 67 -> R.string.wc_freezing_rain
        61, 63, 65 -> R.string.wc_rain
        71, 73, 75, 77 -> R.string.wc_snow
        80, 81, 82 -> R.string.wc_showers
        85, 86 -> R.string.wc_snow_showers
        95, 96, 99 -> R.string.wc_thunderstorm
        else -> R.string.wc_unknown
    }
}
