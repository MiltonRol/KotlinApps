package dam2.mmo.rutapp.model

/*
 * Modelo de la pantalla de exploración (mapa de la primera página).
 * No es @Serializable: no se guarda en disco, se vuelve a pedir a las APIs.
 */

/** Tipos de punto de interés que se pintan en el mapa (datos de OpenStreetMap vía Overpass). */
enum class PoiType { CIMA, REFUGIO, INICIO_SENDERO }

data class Poi(
    val id: Long,
    val type: PoiType,
    val name: String?,      // los refugios a veces no tienen nombre en OSM
    val point: TrackPoint,
    val ele: Double?,       // altitud de la cima/refugio si está en OSM (etiqueta ele)
)

/** Grupo de Waymarked Trails: INT (internacional, E-xx), NAT (GR), REG (regional), LOC (PR/SL). */
enum class TrailGroup { INT, NAT, REG, LOC, OTRO }

/** Sendero marcado tal como sale en la lista de Waymarked Trails (sin geometría: es ligera). */
data class HikingTrail(
    val id: Long,
    val type: String,               // "relation" casi siempre; hace falta para pedir el detalle
    val name: String,
    val ref: String?,               // "GR 11", "PR-C 123"...
    val group: TrailGroup,
    val itinerary: List<String>,    // lugares de paso según OSM: el primero y el último sirven de inicio/destino
)

/**
 * Lugar elegido en el mapa. point = null significa "solo tengo el nombre": habrá que geocodificarlo.
 * Si hay point, RouteRepository usa directamente las coordenadas (más fiable que buscar por nombre).
 */
data class PickedPlace(val name: String, val point: TrackPoint?)

/** Resultado de elegir un sendero: extremos, puntos de paso para que ORS lo siga y trazado para resaltarlo. */
data class TrailPick(
    val start: PickedPlace,
    val end: PickedPlace,
    val via: List<TrackPoint>,
    val lines: List<List<TrackPoint>>,
)

/** Zona visible del mapa: la manda la Vista al ViewModel cada vez que el usuario mueve o hace zoom. */
data class MapViewport(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double,
    val zoom: Double,
    val center: TrackPoint,
) {
    fun contains(p: TrackPoint) = p.lat in south..north && p.lon in west..east

    fun contains(other: MapViewport) =
        other.south >= south && other.north <= north && other.west >= west && other.east <= east

    /** Amplía la caja un porcentaje por cada lado (para precargar lo que hay justo fuera de pantalla). */
    fun expanded(fraction: Double): MapViewport {
        val dLat = (north - south) * fraction
        val dLon = (east - west) * fraction
        return copy(south = south - dLat, north = north + dLat, west = west - dLon, east = east + dLon)
    }
}
