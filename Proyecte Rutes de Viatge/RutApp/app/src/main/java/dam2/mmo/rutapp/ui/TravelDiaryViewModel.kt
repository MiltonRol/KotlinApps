package dam2.mmo.rutapp.ui

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dam2.mmo.rutapp.R
import dam2.mmo.rutapp.RutApplication
import dam2.mmo.rutapp.data.RouteError
import dam2.mmo.rutapp.data.RouteException
import dam2.mmo.rutapp.data.PlaceQuery
import dam2.mmo.rutapp.data.RouteRepository
import dam2.mmo.rutapp.data.StorageRepository
import dam2.mmo.rutapp.data.export.GpxBuilder
import dam2.mmo.rutapp.domain.DateUtils
import dam2.mmo.rutapp.model.Difficulty
import dam2.mmo.rutapp.model.PickedPlace
import dam2.mmo.rutapp.model.RouteEntry
import dam2.mmo.rutapp.model.RouteType
import dam2.mmo.rutapp.model.TrailPick
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.UUID

/**
 * ViewModel compartido por Formulario, Mapa, Postal e Histórico (se crea a nivel de Activity en AppNavHost).
 * Por qué uno solo: el enunciado pide "pasar los datos entre pantallas"; compartir el ViewModel evita
 * meter la ruta entera (con miles de puntos) en argumentos de navegación.
 */
class TravelDiaryViewModel(
    private val routeRepository: RouteRepository,
    private val storageRepository: StorageRepository,
) : ViewModel() {

    // MutableStateFlow privado + StateFlow público de solo lectura: solo el ViewModel puede cambiar el estado.
    private val _uiState = MutableStateFlow(TravelDiaryUiState())
    val uiState: StateFlow<TravelDiaryUiState> = _uiState.asStateFlow()

    init {
        // Al abrir la app se carga el histórico de filesDir (requisito del enunciado).
        viewModelScope.launch {
            val history = storageRepository.loadHistory()
            _uiState.update { it.copy(history = history) }
        }
    }

    // ---------------------------------------------------------------- Formulario

    fun onRouteNameChanged(value: String) = updateForm { it.copy(routeName = value, routeNameError = requiredError(value)) }

    // Si el usuario edita el texto a mano, las coordenadas del mapa ya no corresponden: se descartan
    // (y también los puntos de paso del sendero, que dependían de ese inicio/destino).
    fun onStartPointChanged(value: String) = updateForm {
        it.copy(startPoint = value, startPointError = requiredError(value), startCoords = null, viaPoints = emptyList())
    }

    fun onDestinationChanged(value: String) = updateForm {
        it.copy(destination = value, destinationError = requiredError(value), destinationCoords = null, viaPoints = emptyList())
    }

    // --- Lugares elegidos en el mapa de exploración ---

    fun onStartPicked(place: PickedPlace) = updateForm {
        it.copy(startPoint = place.name, startPointError = null, startCoords = place.point, viaPoints = emptyList())
    }

    fun onDestinationPicked(place: PickedPlace) = updateForm {
        it.copy(destination = place.name, destinationError = null, destinationCoords = place.point, viaPoints = emptyList())
    }

    /**
     * "Seguir este sendero": rellena inicio y destino a la vez y guarda los puntos de paso.
     * Si el usuario aún no ha puesto nombre a la ruta, usamos el del sendero.
     */
    fun onTrailPicked(pick: TrailPick, trailName: String) = updateForm {
        it.copy(
            routeName = it.routeName.ifBlank { trailName },
            routeNameError = null,
            startPoint = pick.start.name, startPointError = null, startCoords = pick.start.point,
            destination = pick.end.name, destinationError = null, destinationCoords = pick.end.point,
            viaPoints = pick.via,
        )
    }

    fun onRouteTypeSelected(type: RouteType) = updateForm { it.copy(routeType = type) }

    fun onDifficultySelected(difficulty: Difficulty) = updateForm { it.copy(difficulty = difficulty) }

    fun onBudgetChanged(value: String) = updateForm { it.copy(budgetText = value, budgetError = budgetError(value)) }

    /** Recibe los milisegundos UTC del DatePicker y los guarda como "yyyy-MM-dd". */
    fun onDateSelected(utcMillis: Long) = updateForm { it.copy(date = DateUtils.millisToIso(utcMillis)) }

    fun onSoloChanged(value: Boolean) = updateForm { it.copy(isSolo = value) }

    fun onNotesChanged(value: String) = updateForm { it.copy(notes = value) }

    /** Vacía el formulario pero conserva el histórico. */
    fun resetForm() = _uiState.update { TravelDiaryUiState(history = it.history) }

    /**
     * Aplica un cambio de campo, recalcula isFormValid y borra el error de cálculo anterior
     * (si el usuario corrige el destino, el "no se encontró el destino" ya no tiene sentido).
     */
    private fun updateForm(change: (TravelDiaryUiState) -> TravelDiaryUiState) {
        _uiState.update { current -> withValidity(change(current)).copy(calcError = null) }
    }

    // --- Reglas de validación (devuelven el texto de error o null si está bien) ---

    private fun requiredError(value: String): Int? = if (value.isBlank()) R.string.error_required else null

    private fun budgetError(text: String): Int? {
        if (text.isBlank()) return R.string.error_required
        val value = parseBudget(text) ?: return R.string.error_budget_invalid
        return if (value < 0) R.string.error_budget_negative else null
    }

    /** Acepta coma o punto decimal: con teclado en español/catalán el usuario escribirá "12,50". */
    private fun parseBudget(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

    /** Se comprueban los VALORES (no solo los errores) porque al principio los errores son null y los campos están vacíos. */
    private fun withValidity(s: TravelDiaryUiState) = s.copy(
        isFormValid = s.routeName.isNotBlank() &&
            s.startPoint.isNotBlank() &&
            s.destination.isNotBlank() &&
            (parseBudget(s.budgetText)?.let { it >= 0 } == true) &&
            s.date != null,
    )

    // ---------------------------------------------------------------- Ruta + tiempo

    /** Llama a las APIs. Si todo va bien deja currentRoute lista y pide navegar al mapa. */
    fun calculateRoute() {
        val s = _uiState.value
        if (!s.isFormValid || s.isCalculating) return
        val date = s.date ?: return
        _uiState.update { it.copy(isCalculating = true, calcError = null) }

        viewModelScope.launch {
            try {
                val planned = routeRepository.planRoute(
                    start = PlaceQuery(s.startPoint.trim(), s.startCoords),
                    destination = PlaceQuery(s.destination.trim(), s.destinationCoords),
                    via = s.viaPoints,
                    date = date,
                )
                val entry = RouteEntry(
                    id = UUID.randomUUID().toString(),
                    createdAt = System.currentTimeMillis(),
                    routeName = s.routeName.trim(),
                    startPoint = s.startPoint.trim(),
                    startLabel = planned.startLabel,
                    destination = s.destination.trim(),
                    destinationLabel = planned.destinationLabel,
                    routeType = s.routeType,
                    difficulty = s.difficulty,
                    estimatedBudget = parseBudget(s.budgetText) ?: 0.0,
                    date = date,
                    isSolo = s.isSolo,
                    notes = s.notes.trim(),
                    track = planned.track,
                    distanceKm = planned.distanceKm,
                    ascentM = planned.ascentM,
                    descentM = planned.descentM,
                    durationMin = planned.durationMin,
                    weather = planned.weather,
                )
                _uiState.update { it.copy(isCalculating = false, currentRoute = entry, navigateToMap = true) }
            } catch (e: CancellationException) {
                throw e   // nunca "tragarse" la cancelación: rompería la concurrencia estructurada
            } catch (e: RouteException) {
                _uiState.update { it.copy(isCalculating = false, calcError = e.error) }
            } catch (e: IOException) {
                // Sin conexión, DNS, timeout (HttpRequestTimeoutException hereda de IOException)
                Log.w(TAG, "Error de red", e)
                _uiState.update { it.copy(isCalculating = false, calcError = RouteError.NETWORK) }
            } catch (e: Exception) {
                Log.e(TAG, "Error inesperado calculando la ruta", e)
                _uiState.update { it.copy(isCalculating = false, calcError = RouteError.UNEXPECTED) }
            }
        }
    }

    fun onMapNavigationHandled() = _uiState.update { it.copy(navigateToMap = false) }

    // ---------------------------------------------------------------- Histórico (almacenamiento interno)

    /**
     * Guarda la ruta actual al generar la postal (requisito: "cada vez que se genera una crónica").
     * Si ya estaba (abierta desde el histórico), se reemplaza por id: no se duplica.
     */
    fun saveCurrentRoute() {
        val entry = _uiState.value.currentRoute ?: return
        val newHistory = listOf(entry) + _uiState.value.history.filterNot { it.id == entry.id }
        _uiState.update { it.copy(history = newHistory) }
        viewModelScope.launch { storageRepository.saveHistory(newHistory) }
    }

    fun selectFromHistory(entry: RouteEntry) = _uiState.update { it.copy(currentRoute = entry) }

    fun deleteFromHistory(id: String) {
        val newHistory = _uiState.value.history.filterNot { it.id == id }
        _uiState.update { it.copy(history = newHistory) }
        viewModelScope.launch { storageRepository.saveHistory(newHistory) }
    }

    // ---------------------------------------------------------------- Exportar / compartir

    /**
     * Escribe en la Uri que devolvió CreateDocument (almacenamiento externo, SAF).
     * La Vista solo tiene el launcher; la escritura la hace el ViewModel (manual Storage, apartado 4).
     * onResult se llama en el hilo principal: la Vista lo usa para mostrar un Snackbar.
     */
    fun exportToUri(uri: Uri, content: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = try {
                storageRepository.writeToUri(uri, content)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error exportando", e)
                false
            }
            onResult(ok)
        }
    }

    /** Crea el .gpx temporal y devuelve su Uri para que la Vista lance el Intent de compartir. */
    fun prepareGpxShare(entry: RouteEntry, onReady: (Uri) -> Unit, onError: () -> Unit) {
        viewModelScope.launch {
            try {
                onReady(storageRepository.createShareableFile(GpxBuilder.fileName(entry, "gpx"), GpxBuilder.build(entry)))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error creando GPX", e)
                onError()
            }
        }
    }

    companion object {
        private const val TAG = "TravelDiaryVM"

        /**
         * Factoría: el ViewModel necesita repositorios en el constructor y viewModel() por sí solo no sabe crearlos.
         * Los sacamos del AppContainer de la Application (APPLICATION_KEY).
         */
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RutApplication
                TravelDiaryViewModel(app.container.routeRepository, app.container.storageRepository)
            }
        }
    }
}
