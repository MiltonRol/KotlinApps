package dam2.mmo.ollamachat.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/**
 * Cuerpo JSON de la petición POST /api/generate:
 * { "model": "...", "prompt": "...", "stream": false }
 *
 * ⚠ TRAMPA: `stream` NO tiene valor por defecto a propósito.
 * kotlinx.serialization NO escribe en el JSON las propiedades que valen su valor por defecto
 * (encodeDefaults = false). Si pusiéramos `val stream: Boolean = false`, el JSON saldría
 * SIN "stream", Ollama usaría su valor por defecto (true) y respondería en trozos (NDJSON)
 * que no se pueden leer como un solo objeto. (Lo comprueba OllamaRepositoryTest.)
 */
@Serializable
data class PeticioGenerate(
    val model: String,
    val prompt: String,
    val stream: Boolean
)

/**
 * Respuesta de Ollama. Solo nos interesa el campo `response` (requisito 4);
 * el resto se ignora gracias a `ignoreUnknownKeys` en crearClientHttp().
 */
@Serializable
data class RespostaGenerate(
    val response: String
)

/**
 * MODEL: la ÚNICA puerta al servidor Ollama.
 * Sabe la URL y el formato JSON; no sabe nada de pantallas ni de estados de carga.
 *
 * Todo entra por el constructor con valores por defecto: la app usa los de verdad y los tests
 * pasan un cliente falso (MockEngine) y un dispatcher de test, sin tocar esta clase.
 */
class OllamaRepository(
    private val client: HttpClient = ClientHttp.client,
    // URL por defecto si quien llama no pasa otra (la de Ajustos llega en cada pregunta).
    private val urlBasePerDefecte: String = ConfigOllama.URL_BASE,
    private val model: String = ConfigOllama.MODEL,
    // Inyectar el dispatcher permite que los tests controlen el tiempo (runTest).
    private val dispatcherIO: CoroutineDispatcher = Dispatchers.IO
) {
    /**
     * Envía la pregunta y devuelve el texto de la respuesta.
     *
     * Puede lanzar (comprobado en OllamaRepositoryTest y en el emulador):
     *  - IOException → nadie respondió:
     *      · ConnectException: no hay nada en localhost:11434 (Ollama apagado o sin túnel adb).
     *      · ClosedReadChannelException: con el túnel adb activo y Ollama apagado, adb acepta la
     *        conexión y la cierra. También es IOException.
     *      · timeout de la petición.
     *  - ResponseException (4xx/5xx, por expectSuccess) → el servidor respondió que no
     *    (p. ej. 404 si el modelo no existe).
     * NO las captura: decidir qué ve el usuario es trabajo del ViewModel.
     *
     * @param urlBase servidor al que preguntar («http://host:port»). Parámetro y no propiedad fija
     *   porque el usuario puede cambiarlo en Ajustos con la app abierta: cada pregunta usa el actual.
     *   Debe llegar YA VALIDADA (ServidorOllama): el repositorio no decide qué es una dirección buena.
     */
    suspend fun preguntar(prompt: String, urlBase: String = urlBasePerDefecte): String =
        // Requisito 3: la llamada de red va fuera del hilo principal con Dispatchers.IO.
        // (Ktor ya es no bloqueante, pero el enunciado lo pide explícitamente y así el
        // repositorio sigue siendo seguro aunque mañana se cambie por una API bloqueante.)
        withContext(dispatcherIO) {
            val resposta: RespostaGenerate = client.post("$urlBase/api/generate") {
                // Le decimos al servidor que el cuerpo es JSON; ContentNegotiation serializa el objeto.
                contentType(ContentType.Application.Json)
                setBody(PeticioGenerate(model = model, prompt = prompt, stream = false))
            }.body() // body() convierte el JSON en RespostaGenerate
            // trim(): los modelos suelen empezar o acabar con saltos de línea.
            resposta.response.trim()
        }
}
