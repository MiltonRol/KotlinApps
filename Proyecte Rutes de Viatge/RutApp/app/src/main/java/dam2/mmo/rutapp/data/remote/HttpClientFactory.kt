package dam2.mmo.rutapp.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Configuración JSON única para APIs e histórico:
 *  - ignoreUnknownKeys: las APIs devuelven muchos campos que no usamos; sin esto, decode falla.
 *  - encodeDefaults: OJO, sin esto NO se envía "elevation": true a OpenRouteService (es un valor por defecto).
 *  - explicitNulls = false: no escribe "campo": null en el JSON y, al leer, un campo ausente vale null.
 */
val AppJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}

/**
 * Un solo HttpClient para toda la app (lo crea AppContainer). Crearlo por petición desperdicia
 * conexiones e hilos de OkHttp.
 */
fun createHttpClient(json: Json): HttpClient = HttpClient(OkHttp) {
    // Códigos 4xx/5xx lanzan ClientRequestException/ServerResponseException en vez de intentar leer
    // un JSON de error como si fuera la respuesta buena. RouteRepository los traduce a RouteError.
    expectSuccess = true

    install(ContentNegotiation) {
        json(json)
        // OpenRouteService responde Content-Type: application/geo+json; si no lo registramos,
        // Ktor no sabe convertirlo y body<DirectionsResponse>() fallaría.
        json(json, ContentType("application", "geo+json"))
    }
    install(HttpTimeout) {
        connectTimeoutMillis = 15_000
        requestTimeoutMillis = 30_000   // una ruta larga con elevación puede tardar varios segundos
    }
    // Nombre genérico de cliente: las APIs públicas piden identificarse, pero sin datos personales.
    install(UserAgent) { agent = "RutApp-DAM2/1.0 (Android; Ktor)" }
}
