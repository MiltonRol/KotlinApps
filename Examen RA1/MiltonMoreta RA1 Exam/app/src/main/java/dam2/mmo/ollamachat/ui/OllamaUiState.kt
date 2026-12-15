package dam2.mmo.ollamachat.ui

import dam2.mmo.ollamachat.data.Mensaje
import dam2.mmo.ollamachat.data.ServidorOllama
import dam2.mmo.ollamachat.ui.theme.PaletaColor

/**
 * Tipos de error que puede ver el usuario.
 *
 * Enum y no `String?` (como el UiState mínimo del enunciado) porque el texto depende
 * del IDIOMA elegido: el ViewModel no debe conocer Context ni Resources, así que guarda
 * QUÉ pasó y la View lo traduce con stringResource(). Si el ViewModel guardase el texto
 * ya escrito, al cambiar de idioma el error se quedaría en el idioma anterior.
 */
enum class ErrorOllama {
    /** IOException: nadie respondió (servidor apagado, IP mala, timeout). */
    SENSE_RESPOSTA,
    /** ResponseException: el servidor respondió con 4xx/5xx (p. ej. modelo inexistente). */
    SERVIDOR
}

/**
 * Una única "foto" de la pantalla (apuntes MVVM · UiState): si la View tiene esto, lo pinta todo.
 * Parte del UiState mínimo del enunciado (pregunta, resposta, carregant, error) y añade
 * el historial del chat y las preferencias.
 */
data class OllamaUiState(
    /** Texto que hay escrito ahora mismo en el campo. */
    val pregunta: String = "",
    /** Última respuesta recibida (requisito 4). También queda guardada en el historial. */
    val resposta: String = "",
    /** true mientras se espera a Ollama → «Pensant...» y botón deshabilitado (requisito 6). */
    val carregant: Boolean = false,
    /** null si todo va bien. */
    val error: ErrorOllama? = null,
    /** Pregunta enviada que todavía no tiene respuesta: se pinta como burbuja del usuario. */
    val preguntaEnCurs: String? = null,
    /** Conversación completa (opcional del enunciado: historial con LazyColumn). */
    val historial: List<Mensaje> = emptyList(),

    // ── Preferencias ──
    /**
     * false hasta que DataStore ha leído las preferencias guardadas (tarda milisegundos).
     * Mientras es false la app no pinta nada: así no se ve un instante el tema/idioma por
     * defecto y luego un salto al que el usuario había elegido.
     */
    val preferenciesCarregades: Boolean = false,
    /** Catalán como predeterminado (requisito del usuario). */
    val idioma: Idioma = Idioma.CATALA,
    val paleta: PaletaColor = PaletaColor.BLAU,
    val modeTema: ModeTema = ModeTema.SISTEMA,

    // ── Servidor (Ajustos → Servidor Ollama) ──
    /** Dirección escrita por el usuario, ya validada. "" = usar la predeterminada (localhost). */
    val hostServidor: String = "",
    /** Puerto escrito por el usuario, ya validado. "" = usar el predeterminado (11434). */
    val portServidor: String = ""
) {
    /** URL a la que se envían las preguntas. Derivada: vacíos → valores por defecto del código. */
    val urlServidor: String
        get() = ServidorOllama.urlBase(hostServidor, portServidor)

    /** «host:port» para mostrarlo en el menú. */
    val adrecaServidor: String
        get() = ServidorOllama.adreca(hostServidor, portServidor)

    /**
     * Dato DERIVADO (se calcula, no se guarda): ¿se puede pulsar «Pregunta»?
     * Como campo aparte habría que acordarse de actualizarlo en cada evento y acabaría desincronizado.
     */
    val potPreguntar: Boolean
        get() = !carregant && pregunta.isNotBlank()
}
