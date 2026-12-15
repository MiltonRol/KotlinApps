package dam2.mmo.ollamachat.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dam2.mmo.ollamachat.data.MagatzemPreferencies
import dam2.mmo.ollamachat.data.Mensaje
import dam2.mmo.ollamachat.data.OllamaRepository
import dam2.mmo.ollamachat.data.PreferenciesGuardades
import dam2.mmo.ollamachat.data.ServidorOllama
import dam2.mmo.ollamachat.ui.theme.PaletaColor
import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

/**
 * VIEWMODEL: guarda el estado de la pantalla y recibe sus eventos.
 *
 * - Hereda de ViewModel → sobrevive al giro de pantalla y tiene viewModelScope.
 * - Las dependencias entran por el constructor → en los tests se pasan falsas
 *   (MockEngine para Ollama, un almacén en memoria para las preferencias).
 * - No importa nada de Compose ni de Context: se prueba sin pantalla (OllamaViewModelTest).
 */
class OllamaViewModel(
    private val repositori: OllamaRepository,
    private val preferencies: MagatzemPreferencies
) : ViewModel() {

    // Patrón "backing property": _estat MUTABLE y privado, solo el ViewModel escribe...
    private val _estat = MutableStateFlow(OllamaUiState())

    // ...y estat de SOLO LECTURA hacia fuera: la View observa pero no puede asignar.
    val estat: StateFlow<OllamaUiState> = _estat.asStateFlow()

    // La petición en curso, para poder cancelarla (apuntes Compose HTTP § 5.1).
    private var feina: Job? = null

    init {
        // FUENTE ÚNICA DE VERDAD de las preferencias: DataStore.
        // Recogemos su Flow mientras viva el ViewModel; cada cambio guardado vuelve por aquí
        // y actualiza el estado. Los eventos canviarX() solo GUARDAN, no tocan _estat:
        // así es imposible que pantalla y disco digan cosas distintas.
        viewModelScope.launch {
            preferencies.preferencies.collect { guardades -> aplicarPreferencies(guardades) }
        }
    }

    private fun aplicarPreferencies(guardades: PreferenciesGuardades) {
        _estat.update {
            it.copy(
                preferenciesCarregades = true,
                // Texto guardado → enum. Si no hay nada (primer arranque) o el texto ya no existe
                // (se renombró un valor en una versión nueva), se usa el valor por defecto.
                idioma = Idioma.entries.find { i -> i.name == guardades.idioma } ?: Idioma.CATALA,
                paleta = PaletaColor.entries.find { p -> p.name == guardades.paleta } ?: PaletaColor.BLAU,
                modeTema = ModeTema.entries.find { m -> m.name == guardades.modeTema } ?: ModeTema.SISTEMA,
                // Servidor: se vuelve a validar al LEER (el fichero podría venir de una versión
                // anterior o estar dañado). Inválido o ausente → "" → valor por defecto.
                hostServidor = guardades.hostServidor
                    ?.takeIf { h -> ServidorOllama.validarHost(h) == null } ?: "",
                portServidor = guardades.portServidor
                    ?.takeIf { p -> ServidorOllama.validarPort(p) == null } ?: ""
            )
        }
    }

    // ── EVENTOS DEL CHAT ────────────────────────────────────────────────────

    /** El usuario ha escrito en el campo. */
    fun canviarPregunta(text: String) {
        // update { copy() }: cambio atómico que crea un estado NUEVO (nunca se modifica el anterior).
        _estat.update { it.copy(pregunta = text) }
    }

    /** El usuario ha pulsado «Pregunta». */
    fun preguntar() {
        // Copias locales: la corrutina usará la pregunta y el servidor de ESTE clic aunque cambien después.
        val pregunta = _estat.value.pregunta.trim()
        val url = _estat.value.urlServidor
        // Doble protección: el botón ya está deshabilitado, pero el ViewModel no se fía de la View.
        if (pregunta.isEmpty() || _estat.value.carregant) return

        feina?.cancel()
        feina = viewModelScope.launch {
            // Estado de carga: vaciamos el campo, mostramos la pregunta como burbuja y «Pensant...».
            _estat.update {
                it.copy(
                    pregunta = "",
                    preguntaEnCurs = pregunta,
                    carregant = true,
                    error = null
                )
            }
            try {
                // El repositorio ya cambia a Dispatchers.IO: aquí seguimos en el hilo principal
                // y podemos actualizar el estado sin preocuparnos del hilo.
                val resposta = repositori.preguntar(pregunta, url)
                _estat.update {
                    it.copy(
                        resposta = resposta,
                        // `+` crea una lista NUEVA → StateFlow detecta el cambio.
                        historial = it.historial + Mensaje(pregunta, resposta),
                        preguntaEnCurs = null,
                        carregant = false
                    )
                }
            } catch (e: IOException) {
                // Nadie respondió. La app NO se cierra (requisito 6): pasamos a estado de error.
                mostrarError(ErrorOllama.SENSE_RESPOSTA, pregunta)
            } catch (e: ResponseException) {
                // El servidor respondió que no (4xx/5xx gracias a expectSuccess).
                mostrarError(ErrorOllama.SERVIDOR, pregunta)
            }
            // ⚠ NO hay catch (e: Exception): también atraparía la CancellationException
            // de feina?.cancel() y registraría un error que nunca ocurrió (apuntes § 5.2).
        }
    }

    private fun mostrarError(error: ErrorOllama, pregunta: String) {
        _estat.update {
            it.copy(
                error = error,
                carregant = false,
                preguntaEnCurs = null,
                // Devolvemos la pregunta al campo: el usuario solo tiene que volver a pulsar.
                pregunta = pregunta
            )
        }
    }

    // ── EVENTOS DE AJUSTES ──────────────────────────────────────────────────
    // Solo guardan en DataStore; el cambio llega al estado por el collect del init.
    // Viven en el mismo ViewModel porque es una app de una sola pantalla y el tema/idioma
    // se aplican por encima de ella. Con varias pantallas irían en un ViewModel propio.

    fun canviarIdioma(idioma: Idioma) {
        viewModelScope.launch { preferencies.guardarIdioma(idioma.name) }
    }

    fun canviarPaleta(paleta: PaletaColor) {
        viewModelScope.launch { preferencies.guardarPaleta(paleta.name) }
    }

    fun canviarModeTema(mode: ModeTema) {
        viewModelScope.launch { preferencies.guardarModeTema(mode.name) }
    }

    /**
     * El usuario ha pulsado «Desa» en el diálogo del servidor.
     *
     * Aunque el botón solo se habilita con valores válidos, el ViewModel NO se fía de la View:
     * vuelve a filtrar y validar. Si algo no es válido no guarda nada (y devuelve false),
     * así nunca se intentará conectar a una dirección mal formada.
     * Campos vacíos = volver a localhost:11434.
     *
     * @return true si se ha guardado.
     */
    fun desarServidor(host: String, port: String): Boolean {
        val h = ServidorOllama.filtrarHost(host)
        val p = ServidorOllama.filtrarPort(port)
        if (!ServidorOllama.validar(h, p).esValid) return false
        viewModelScope.launch { preferencies.guardarServidor(h, p) }
        return true
    }
}
