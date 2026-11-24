package dam2.mmo.rutapp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dam2.mmo.rutapp.RutApplication
import dam2.mmo.rutapp.data.ExploreRepository
import dam2.mmo.rutapp.data.RouteRepository
import dam2.mmo.rutapp.model.HikingTrail
import dam2.mmo.rutapp.model.MapViewport
import dam2.mmo.rutapp.model.PickedPlace
import dam2.mmo.rutapp.model.Poi
import dam2.mmo.rutapp.model.TrackPoint
import dam2.mmo.rutapp.model.TrailPick
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/** Petición para mover la cámara del mapa. El id cambia en cada petición para que la Vista la detecte aunque el destino se repita. */
data class CameraRequest(val id: Long, val center: TrackPoint, val zoom: Double)

/** Lo que el usuario ha tocado y espera el menú "¿inicio o destino?". */
sealed interface PendingPick {
    data class PoiPick(val poi: Poi) : PendingPick
    data class PointPick(val place: PickedPlace) : PendingPick
    /** pick = null: no se pudo saber dónde empieza/acaba el sendero. */
    data class TrailChoice(val trail: HikingTrail, val pick: TrailPick?) : PendingPick
}

data class ExploreUiState(
    // Cámara guardada: al volver del mapa de ruta, la primera página aparece donde la dejaste
    val center: TrackPoint = DEFAULT_CENTER,
    val zoom: Double = DEFAULT_ZOOM,
    val cameraRequest: CameraRequest? = null,
    val pois: List<Poi> = emptyList(),
    val trails: List<HikingTrail> = emptyList(),
    val highlightedTrail: List<List<TrackPoint>> = emptyList(),
    val zoomTooLow: Boolean = false,
    val isLoading: Boolean = false,
    val poisUnavailable: Boolean = false,
    val isResolving: Boolean = false,      // buscando nombre (pulsación larga) o trazado (sendero)
    val pending: PendingPick? = null,
    val showTrailList: Boolean = false,
    val locationAsked: Boolean = false,    // para pedir el permiso solo una vez por sesión
) {
    companion object {
        /** Sin permiso de ubicación: Vall de Núria (Pirineo), zona de montaña con cimas, refugios y GR. */
        val DEFAULT_CENTER = TrackPoint(42.397, 2.153)
        const val DEFAULT_ZOOM = 13.0
    }
}

/**
 * ViewModel del mapa de exploración. Separado de TravelDiaryViewModel porque es otra responsabilidad
 * (descubrir lugares); cuando el usuario elige uno, la Vista se lo pasa al formulario.
 */
class ExploreViewModel(
    private val exploreRepository: ExploreRepository,
    private val routeRepository: RouteRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null
    private var cameraCounter = 0L

    /**
     * La Vista avisa (ya con retardo, DelayedMapListener) de que el usuario ha movido el mapa.
     * Cancelamos la carga anterior: si el usuario sigue moviéndose, solo importa la última zona.
     */
    fun onViewportChanged(viewport: MapViewport) {
        _uiState.update { it.copy(center = viewport.center, zoom = viewport.zoom) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val showPois = viewport.zoom >= MIN_ZOOM_POIS
            val showTrails = viewport.zoom >= MIN_ZOOM_TRAILS
            _uiState.update { it.copy(zoomTooLow = !showPois, isLoading = showPois || showTrails) }

            // Las dos fuentes en paralelo y con errores independientes: si Overpass está saturado,
            // los senderos siguen apareciendo.
            val poisDeferred = async { if (showPois) runCatchingNotCancel { exploreRepository.poisIn(viewport) } else Result.success(emptyList()) }
            val trailsDeferred = async { if (showTrails) runCatchingNotCancel { exploreRepository.trailsIn(viewport) } else Result.success(emptyList()) }
            val pois = poisDeferred.await()
            val trails = trailsDeferred.await()

            _uiState.update {
                it.copy(
                    isLoading = false,
                    // Si Overpass falla, conservamos las marcas que ya teníamos dentro de la vista
                    pois = pois.getOrElse { _ -> it.pois.filter { poi -> viewport.contains(poi.point) } },
                    poisUnavailable = pois.isFailure,
                    trails = trails.getOrDefault(it.trails),
                )
            }
        }
    }

    fun onPoiClicked(poi: Poi) = _uiState.update { it.copy(pending = PendingPick.PoiPick(poi)) }

    /** Pulsación larga: buscamos el nombre del sitio; si no hay, usamos las coordenadas como nombre. */
    fun onLongPress(point: TrackPoint) {
        _uiState.update { it.copy(isResolving = true) }
        viewModelScope.launch {
            val name = routeRepository.reverseGeocode(point)
                ?: String.format(Locale.US, "%.5f, %.5f", point.lat, point.lon)
            _uiState.update { it.copy(isResolving = false, pending = PendingPick.PointPick(PickedPlace(name, point))) }
        }
    }

    fun showTrailList(show: Boolean) = _uiState.update { it.copy(showTrailList = show) }

    /** Sendero elegido de la lista: descargamos su trazado, lo resaltamos y preguntamos si seguirlo. */
    fun onTrailSelected(trail: HikingTrail) {
        _uiState.update { it.copy(showTrailList = false, isResolving = true) }
        viewModelScope.launch {
            val pick = runCatchingNotCancel { exploreRepository.trailPick(trail) }.getOrNull()
            _uiState.update {
                it.copy(
                    isResolving = false,
                    highlightedTrail = pick?.lines ?: emptyList(),
                    pending = PendingPick.TrailChoice(trail, pick),
                )
            }
        }
    }

    fun clearPending() = _uiState.update { it.copy(pending = null) }

    fun markLocationAsked() = _uiState.update { it.copy(locationAsked = true) }

    fun centerOn(point: TrackPoint, zoom: Double = DEFAULT_LOCATION_ZOOM) {
        cameraCounter++
        _uiState.update { it.copy(cameraRequest = CameraRequest(cameraCounter, point, zoom)) }
    }

    /** Como runCatching, pero sin atrapar la cancelación (si no, la corrutina no se podría cancelar). */
    private inline fun <T> runCatchingNotCancel(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    companion object {
        /** Con menos zoom la zona es enorme: demasiadas cimas y una consulta pesada para Overpass. */
        const val MIN_ZOOM_POIS = 12.0
        const val MIN_ZOOM_TRAILS = 11.0
        const val DEFAULT_LOCATION_ZOOM = 13.0

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RutApplication
                ExploreViewModel(app.container.exploreRepository, app.container.routeRepository)
            }
        }
    }
}
