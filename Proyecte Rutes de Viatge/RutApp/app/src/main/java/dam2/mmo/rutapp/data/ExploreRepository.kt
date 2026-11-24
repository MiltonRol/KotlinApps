package dam2.mmo.rutapp.data

import dam2.mmo.rutapp.data.remote.OverpassApi
import dam2.mmo.rutapp.data.remote.WaymarkedTrailsApi
import dam2.mmo.rutapp.model.HikingTrail
import dam2.mmo.rutapp.model.MapViewport
import dam2.mmo.rutapp.model.PickedPlace
import dam2.mmo.rutapp.model.Poi
import dam2.mmo.rutapp.model.TrackPoint
import dam2.mmo.rutapp.model.TrailGroup
import dam2.mmo.rutapp.model.TrailPick
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Datos del mapa de exploración: cimas/refugios (Overpass) y senderos marcados (Waymarked Trails).
 * Tiene una caché en memoria para no repetir consultas al mover un poco el mapa
 * (Overpass es un servicio gratuito y saturado: cada petición que nos ahorramos cuenta).
 */
class ExploreRepository(
    private val overpass: OverpassApi,
    private val waymarked: WaymarkedTrailsApi,
) {
    private val mutex = Mutex()                       // la caché se toca desde varias corrutinas
    private val poiCache = LinkedHashMap<Long, Poi>() // por id: sin duplicados al juntar zonas
    private var coveredArea: MapViewport? = null      // última zona (ampliada) ya descargada

    /** Cimas y refugios visibles. Solo consulta a Overpass si la vista se sale de la zona ya descargada. */
    suspend fun poisIn(viewport: MapViewport): List<Poi> = mutex.withLock {
        if (coveredArea?.contains(viewport) != true) {
            // Pedimos un 50 % más por cada lado: los desplazamientos pequeños ya no necesitarán red
            val area = viewport.expanded(0.5)
            overpass.mountainPois(area).forEach { poiCache[it.id] = it }
            coveredArea = area
            // Límite de memoria: si crece mucho, nos quedamos con lo último descargado
            while (poiCache.size > MAX_CACHED_POIS) poiCache.remove(poiCache.keys.first())
        }
        poiCache.values.filter { viewport.contains(it.point) }
    }

    /** Senderos de la zona, primero los locales/regionales (los de una jornada), después GR y europeos. */
    suspend fun trailsIn(viewport: MapViewport): List<HikingTrail> =
        waymarked.trailsIn(viewport).sortedBy { GROUP_ORDER.indexOf(it.group) }

    /**
     * Convierte un sendero en inicio + destino + puntos de paso.
     * - Senderos largos (GR, europeos): su trazado ocupa megas; usamos solo el itinerario (nombres) si lo hay.
     * - Locales/regionales: descargamos el trazado para tener coordenadas exactas y resaltarlo en el mapa.
     * Devuelve null si no hay forma de saber dónde empieza y acaba.
     */
    suspend fun trailPick(trail: HikingTrail): TrailPick? {
        val firstName = trail.itinerary.firstOrNull()
        val lastName = trail.itinerary.lastOrNull()

        if (trail.group == TrailGroup.INT || trail.group == TrailGroup.NAT) {
            if (firstName == null || lastName == null || firstName == lastName) return null
            return TrailPick(PickedPlace(firstName, null), PickedPlace(lastName, null), emptyList(), emptyList())
        }

        val lines = waymarked.trailLines(trail).filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null
        val all = lines.flatten()
        // Aproximación: extremos = primer punto de la primera línea y último de la última.
        // Waymarked Trails ya devuelve los tramos en orden de recorrido, así que suele ser exacto.
        val start = all.first()
        val end = all.last()
        // 3 puntos de paso (25 %, 50 %, 75 %) para que OpenRouteService siga ESTE sendero
        // y no otro camino más corto. En circulares (inicio = fin) son imprescindibles.
        val via = listOf(0.25, 0.5, 0.75).map { all[((all.size - 1) * it).toInt()] }
        return TrailPick(
            start = PickedPlace(firstName ?: trail.name, start),
            end = PickedPlace(lastName ?: trail.name, end),
            via = via,
            lines = lines,
        )
    }

    private companion object {
        const val MAX_CACHED_POIS = 1500
        val GROUP_ORDER = listOf(TrailGroup.LOC, TrailGroup.REG, TrailGroup.NAT, TrailGroup.INT, TrailGroup.OTRO)
    }
}
