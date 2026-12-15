package dam2.mmo.ollamachat.ui

import dam2.mmo.ollamachat.data.MagatzemPreferencies
import dam2.mmo.ollamachat.data.OllamaRepository
import dam2.mmo.ollamachat.data.PreferenciesGuardades
import dam2.mmo.ollamachat.data.crearClientHttp
import dam2.mmo.ollamachat.ui.theme.PaletaColor
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.ConnectException

/**
 * Tests del VIEWMODEL sin pantalla (apuntes ViewModel · «Un ViewModel sin ventana»).
 * Ollama se sustituye por MockEngine y DataStore por un almacén en memoria.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OllamaViewModelTest {

    // viewModelScope usa Dispatchers.Main, que en un test de JVM no existe → lo sustituimos.
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun preparar() = Dispatchers.setMain(dispatcher)

    @After
    fun netejar() = Dispatchers.resetMain()

    /** Almacén de preferencias falso: un StateFlow en memoria que se comporta como DataStore. */
    private class PreferenciesFalses(inicial: PreferenciesGuardades = PreferenciesGuardades()) : MagatzemPreferencies {
        val dades = MutableStateFlow(inicial)
        override val preferencies = dades
        override suspend fun guardarIdioma(nom: String) = dades.update { it.copy(idioma = nom) }
        override suspend fun guardarPaleta(nom: String) = dades.update { it.copy(paleta = nom) }
        override suspend fun guardarModeTema(nom: String) = dades.update { it.copy(modeTema = nom) }
        // Igual que DataStorePreferencies: vacío = borrar la clave (null).
        override suspend fun guardarServidor(host: String, port: String) = dades.update {
            it.copy(hostServidor = host.ifEmpty { null }, portServidor = port.ifEmpty { null })
        }
    }

    private val capJson = headersOf(HttpHeaders.ContentType, "application/json")

    private fun crearViewModel(
        prefs: PreferenciesFalses = PreferenciesFalses(),
        servidor: MockRequestHandler = { respond("""{"response":"Resposta"}""", HttpStatusCode.OK, capJson) }
    ) = OllamaViewModel(
        repositori = OllamaRepository(crearClientHttp(MockEngine(servidor)), "http://localhost:11434", "m", dispatcher),
        preferencies = prefs
    )

    /** Espera a que termine la petición (el MockEngine responde en otro hilo). */
    private suspend fun OllamaViewModel.esperarFiPeticio() = estat.first { !it.carregant && it.preguntaEnCurs == null }

    // ── Preferencias ──

    @Test
    fun `al primer arrencada el catala i els valors per defecte`() {
        val vm = crearViewModel()
        val estat = vm.estat.value
        assertTrue(estat.preferenciesCarregades)
        assertEquals(Idioma.CATALA, estat.idioma)
        assertEquals(PaletaColor.BLAU, estat.paleta)
        assertEquals(ModeTema.SISTEMA, estat.modeTema)
    }

    @Test
    fun `recupera les preferencies guardades`() {
        val vm = crearViewModel(PreferenciesFalses(PreferenciesGuardades("ANGLES", "AMBRE", "FOSC")))
        assertEquals(Idioma.ANGLES, vm.estat.value.idioma)
        assertEquals(PaletaColor.AMBRE, vm.estat.value.paleta)
        assertEquals(ModeTema.FOSC, vm.estat.value.modeTema)
    }

    @Test
    fun `un valor guardat que ja no existeix torna al per defecte`() {
        val vm = crearViewModel(PreferenciesFalses(PreferenciesGuardades(idioma = "KLINGON")))
        assertEquals(Idioma.CATALA, vm.estat.value.idioma)
    }

    @Test
    fun `canviar idioma paleta i mode es guarda i arriba a l'estat`() {
        val prefs = PreferenciesFalses()
        val vm = crearViewModel(prefs)

        vm.canviarIdioma(Idioma.CASTELLA)
        vm.canviarPaleta(PaletaColor.TURQUESA)
        vm.canviarModeTema(ModeTema.CLAR)

        // Guardado en el almacén (lo que sobrevivirá a cerrar la app)...
        assertEquals(PreferenciesGuardades("CASTELLA", "TURQUESA", "CLAR"), prefs.dades.value)
        // ...y reflejado en el estado por el collect del init.
        assertEquals(Idioma.CASTELLA, vm.estat.value.idioma)
        assertEquals(PaletaColor.TURQUESA, vm.estat.value.paleta)
        assertEquals(ModeTema.CLAR, vm.estat.value.modeTema)
    }

    // ── Servidor ──

    @Test
    fun `sense servidor guardat pregunta a localhost 11434`() = runTest(dispatcher) {
        var url = ""
        val vm = crearViewModel(servidor = { peticio ->
            url = peticio.url.toString()
            respond("""{"response":"ok"}""", HttpStatusCode.OK, capJson)
        })
        assertEquals("localhost:11434", vm.estat.value.adrecaServidor)

        vm.canviarPregunta("Hola?")
        vm.preguntar()
        vm.esperarFiPeticio()

        assertEquals("http://localhost:11434/api/generate", url)
    }

    @Test
    fun `desar un servidor valid el guarda i les preguntes hi van`() = runTest(dispatcher) {
        val prefs = PreferenciesFalses()
        var url = ""
        val vm = crearViewModel(prefs, servidor = { peticio ->
            url = peticio.url.toString()
            respond("""{"response":"ok"}""", HttpStatusCode.OK, capJson)
        })

        val desat = vm.desarServidor("192.168.1.10", "8080")
        vm.canviarPregunta("Hola?")
        vm.preguntar()
        vm.esperarFiPeticio()

        assertTrue(desat)
        assertEquals(PreferenciesGuardades(hostServidor = "192.168.1.10", portServidor = "8080"), prefs.dades.value)
        assertEquals("http://192.168.1.10:8080/api/generate", url)
    }

    @Test
    fun `nomes l'adreca fa servir el port per defecte`() {
        val vm = crearViewModel()
        vm.desarServidor("pc-milton", "")
        assertEquals("http://pc-milton:11434", vm.estat.value.urlServidor)
    }

    @Test
    fun `un servidor invalid no es desa i no es fa cap peticio`() {
        val prefs = PreferenciesFalses()
        var peticions = 0
        val vm = crearViewModel(prefs, servidor = { peticions++; respond("""{"response":"x"}""", HttpStatusCode.OK, capJson) })

        // El ViewModel no se fía de la View: aunque llegue un valor malo, no lo guarda.
        assertFalse(vm.desarServidor("192.168.1.300", "11434"))
        assertFalse(vm.desarServidor("localhost", "70000"))

        assertEquals(PreferenciesGuardades(), prefs.dades.value)
        assertEquals("http://localhost:11434", vm.estat.value.urlServidor)
        assertEquals(0, peticions)
    }

    @Test
    fun `buidar els camps torna al servidor per defecte`() {
        val prefs = PreferenciesFalses(PreferenciesGuardades(hostServidor = "192.168.1.10", portServidor = "8080"))
        val vm = crearViewModel(prefs)
        assertEquals("http://192.168.1.10:8080", vm.estat.value.urlServidor)

        vm.desarServidor("", "")

        assertEquals("http://localhost:11434", vm.estat.value.urlServidor)
        assertNull(prefs.dades.value.hostServidor)
    }

    @Test
    fun `un servidor guardat corrupte es descarta`() {
        // P. ej. un fichero de preferencias de otra versión con valores que hoy no pasan la validación.
        val vm = crearViewModel(PreferenciesFalses(PreferenciesGuardades(hostServidor = "no vàlid!", portServidor = "0")))
        assertEquals("http://localhost:11434", vm.estat.value.urlServidor)
    }

    // ── Chat ──

    @Test
    fun `preguntar afegeix el missatge a l'historial`() = runTest(dispatcher) {
        val vm = crearViewModel()
        vm.canviarPregunta("  Hola?  ")

        vm.preguntar()
        val estat = vm.esperarFiPeticio()

        assertEquals("Resposta", estat.resposta)
        assertEquals(1, estat.historial.size)
        assertEquals("Hola?", estat.historial[0].pregunta) // con trim()
        assertEquals("", estat.pregunta)                   // el campo se vacía
        assertNull(estat.error)
        assertFalse(estat.carregant)
    }

    @Test
    fun `servidor apagat mostra error i torna la pregunta al camp`() = runTest(dispatcher) {
        val vm = crearViewModel(servidor = { throw ConnectException("Connection refused") })
        vm.canviarPregunta("Hola?")

        vm.preguntar()
        val estat = vm.esperarFiPeticio()

        assertEquals(ErrorOllama.SENSE_RESPOSTA, estat.error)
        assertEquals("Hola?", estat.pregunta) // para reintentar con un solo clic
        assertTrue(estat.historial.isEmpty())
    }

    @Test
    fun `un 404 es un error de servidor`() = runTest(dispatcher) {
        val vm = crearViewModel(servidor = { respond("{}", HttpStatusCode.NotFound, capJson) })
        vm.canviarPregunta("Hola?")

        vm.preguntar()

        assertEquals(ErrorOllama.SERVIDOR, vm.esperarFiPeticio().error)
    }

    @Test
    fun `una pregunta buida no fa cap peticio`() {
        var peticions = 0
        val vm = crearViewModel(servidor = { peticions++; respond("""{"response":"x"}""", HttpStatusCode.OK, capJson) })
        vm.canviarPregunta("   ")

        vm.preguntar()

        assertEquals(0, peticions)
        assertFalse(vm.estat.value.carregant)
        assertFalse(vm.estat.value.potPreguntar)
    }
}
