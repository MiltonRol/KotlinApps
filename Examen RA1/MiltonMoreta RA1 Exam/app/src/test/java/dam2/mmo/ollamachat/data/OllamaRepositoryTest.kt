package dam2.mmo.ollamachat.data

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.ResponseException
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.ServerSocket
import kotlin.concurrent.thread

/**
 * Tests del MODEL (OllamaRepository), sin emulador ni Ollama.
 * - Con MockEngine: un servidor falso que responde lo que le digamos.
 * - Con CIO y un ServerSocket local: fallos de red REALES (puerto cerrado, conexión cortada).
 */
class OllamaRepositoryTest {

    // Cabecera para que ContentNegotiation sepa que la respuesta es JSON.
    private val capJson = headersOf(HttpHeaders.ContentType, "application/json")

    @Test
    fun `envia un POST a api-generate amb stream false i llegeix response`() = runTest {
        var metode: HttpMethod? = null
        var ruta = ""
        var cos = ""
        val engine = MockEngine { peticio ->
            metode = peticio.method
            ruta = peticio.url.encodedPath
            cos = peticio.body.toByteArray().decodeToString()
            // Respuesta con campos extra (como la real de Ollama): ignoreUnknownKeys los descarta.
            respond("""{"model":"m","response":"  Hola!\n","done":true,"context":[1,2,3]}""", HttpStatusCode.OK, capJson)
        }
        val repo = OllamaRepository(crearClientHttp(engine), "http://localhost:11434", "qwen")

        val resposta = repo.preguntar("Què és una abella reina?")

        assertEquals("Hola!", resposta) // con trim()
        assertEquals(HttpMethod.Post, metode)
        assertEquals("/api/generate", ruta)
        val json = Json.parseToJsonElement(cos).jsonObject
        assertEquals("qwen", json["model"]?.jsonPrimitive?.content)
        assertEquals("Què és una abella reina?", json["prompt"]?.jsonPrimitive?.content)
        // Regresión de la trampa de encodeDefaults: "stream" TIENE que viajar en el JSON.
        assertEquals(false, json["stream"]?.jsonPrimitive?.boolean)
    }

    @Test
    fun `un 404 del servidor llanca ResponseException`() = runTest {
        val engine = MockEngine { respond("""{"error":"model not found"}""", HttpStatusCode.NotFound, capJson) }
        val repo = OllamaRepository(crearClientHttp(engine), "http://localhost:11434", "noexisteix")

        val error = runCatching { repo.preguntar("hola") }.exceptionOrNull()

        assertTrue("S'esperava ResponseException i ha arribat $error", error is ResponseException)
    }

    @Test
    fun `per defecte apunta a Ollama a localhost`() = runTest {
        var url = ""
        val engine = MockEngine { peticio ->
            url = peticio.url.toString()
            respond("""{"response":"ok"}""", HttpStatusCode.OK, capJson)
        }
        // Sin pasar urlBase: usa ConfigOllama.URL_BASE, la que usa la app.
        OllamaRepository(crearClientHttp(engine)).preguntar("hola")

        assertEquals("http://localhost:11434/api/generate", url)
    }

    @Test
    fun `port tancat amb CIO real llanca ConnectException (Ollama apagat o sense tunel)`() = runTest {
        // Pedimos un puerto libre al sistema y lo cerramos: nadie escucha ahí.
        val port = ServerSocket(0).use { it.localPort }
        val repo = OllamaRepository(crearClientHttp(), "http://127.0.0.1:$port", "m")

        val error = runCatching { repo.preguntar("hola") }.exceptionOrNull()

        // ConnectException es una IOException → el ViewModel muestra «no s'ha pogut connectar».
        assertTrue("S'esperava ConnectException i ha arribat $error", error is ConnectException)
        assertTrue(error is IOException)
    }

    @Test
    fun `connexio acceptada i tallada (adb reverse amb Ollama apagat) llanca IOException`() = runTest {
        // Simula el túnel de adb con Ollama apagado: acepta la conexión y la cierra sin responder.
        val servidor = ServerSocket(0)
        val fil = thread(isDaemon = true) {
            runCatching { servidor.accept().use { /* se cierra sin escribir nada */ } }
        }
        val repo = OllamaRepository(crearClientHttp(), "http://127.0.0.1:${servidor.localPort}", "m")

        val error = runCatching { repo.preguntar("hola") }.exceptionOrNull()
        servidor.close()
        fil.join(1_000)

        // Lo importante: es una IOException → el ViewModel la convierte en mensaje, la app no se cierra.
        assertTrue("S'esperava IOException i ha arribat $error", error is IOException)
    }
}
