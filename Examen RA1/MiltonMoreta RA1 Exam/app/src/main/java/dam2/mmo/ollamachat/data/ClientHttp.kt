package dam2.mmo.ollamachat.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Configuración del servidor Ollama.
 * Cámbiala aquí y en ningún sitio más (el repositorio la recibe por defecto).
 */
object ConfigOllama {
    /**
     * Ollama en localhost.
     *
     * Dentro del emulador (o de un móvil por USB) "localhost" es el propio dispositivo.
     * Llega al Ollama del PC gracias al túnel `adb reverse tcp:11434 tcp:11434`, que la tarea
     * `adbReverseOllama` de app/build.gradle.kts crea antes de cada build (también al pulsar Run).
     * Ventaja: Ollama sigue escuchando solo en el localhost del PC (su valor por defecto):
     * no hace falta OLLAMA_HOST=0.0.0.0 ni abrir el puerto en el firewall.
     *
     * Por qué NO se usa 10.0.2.2 (ni como reserva): comprobado en el emulador Pixel_10_Pro,
     * las apps salen por la red WIFI virtual y desde ahí 10.0.2.2:11434 da timeout
     * (desde `adb shell` sí conecta porque sale por la red móvil). No es fiable.
     *
     * Si el emulador se reinicia el túnel se pierde: vuelve a pulsar Run (o `adb reverse tcp:11434 tcp:11434`).
     *
     * Son los valores PREDETERMINADOS (escritos en el código). El usuario puede poner otra dirección
     * y puerto en Ajustos → Servidor Ollama; si deja un campo vacío se usa el de aquí (ServidorOllama).
     */
    const val HOST_PER_DEFECTE = "localhost"
    const val PORT_PER_DEFECTE = 11434
    const val URL_BASE = "http://$HOST_PER_DEFECTE:$PORT_PER_DEFECTE"

    // Modelo descargado en tu servidor (comprobado con `ollama list`).
    const val MODEL = "qwen2.5-coder:latest"

    // Un modelo local puede tardar mucho en contestar (sobre todo la 1.ª vez, al cargarlo
    // en memoria). CIO corta a los 15 s por defecto → lo subimos a 3 minutos.
    const val TIMEOUT_MS = 180_000L
}

/**
 * Crea un HttpClient configurado para Ollama.
 *
 * Es una función (y no solo el `object` de abajo) para que los TESTS creen el cliente con la
 * MISMA configuración pero con un motor falso (MockEngine): así se prueba lo que de verdad usa la app.
 */
fun crearClientHttp(
    engine: HttpClientEngine = CIO.create { requestTimeout = ConfigOllama.TIMEOUT_MS }
): HttpClient = HttpClient(engine) {
    // expectSuccess: una respuesta 4xx/5xx lanza ResponseException EN CUANTO llega,
    // en vez de fallar una línea después con un error de JSON que confunde (apuntes § 4).
    expectSuccess = true

    install(ContentNegotiation) {
        json(Json {
            // Ollama devuelve muchos campos (model, created_at, context, durations...).
            // Solo declaramos `response`; sin esto, cada campo desconocido sería un error.
            ignoreUnknownKeys = true
        })
    }
}

/**
 * UN SOLO HttpClient para toda la app (regla de los apuntes «Compose HTTP § 6»):
 * reutiliza conexiones e hilos; crear uno por petición es varias veces más lento.
 *
 * `object` = singleton de Kotlin. `by lazy` = se crea la primera vez que se usa, no al arrancar.
 * No se cierra nunca: vive lo mismo que el proceso de la app, que es justo lo que queremos.
 */
object ClientHttp {
    val client: HttpClient by lazy { crearClientHttp() }
}
