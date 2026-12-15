package dam2.mmo.ollamachat.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests del filtro y la validación de dirección/puerto.
 * Casos elegidos por partición de equivalencia y VALORES LÍMITE
 * (0/1 y 65535/65536 en el puerto, 255/256 en cada bloque de la IP, 63/64 en un trozo del nombre).
 */
class ServidorOllamaTest {

    // ── Filtro de la dirección ──

    @Test
    fun `filtre host treu caracters impossibles`() {
        assertEquals("192.168.1.10", ServidorOllama.filtrarHost(" 192.168.1.10 "))
        assertEquals("pc-milton", ServidorOllama.filtrarHost("pc-milton!@#ñ "))
    }

    @Test
    fun `filtre host d'una URL enganxada es queda amb l'adreca`() {
        assertEquals("192.168.1.10", ServidorOllama.filtrarHost("http://192.168.1.10:11434/api/generate"))
        assertEquals("ollama.local", ServidorOllama.filtrarHost("HTTPS://ollama.local/"))
    }

    @Test
    fun `filtre host limita la longitud`() {
        assertEquals(ServidorOllama.MAX_HOST, ServidorOllama.filtrarHost("a".repeat(400)).length)
    }

    // ── Filtro del puerto ──

    @Test
    fun `filtre port nomes digits i maxim 5`() {
        assertEquals("11434", ServidorOllama.filtrarPort("11a4b34"))
        assertEquals("12345", ServidorOllama.filtrarPort("1234567"))
        assertEquals("", ServidorOllama.filtrarPort("abc"))
    }

    // ── Validación de la dirección ──

    @Test
    fun `host buit es valid (= localhost)`() = assertNull(ServidorOllama.validarHost(""))

    @Test
    fun `IPv4 valides`() {
        for (ip in listOf("127.0.0.1", "192.168.1.10", "0.0.0.0", "255.255.255.255", "10.0.2.2")) {
            assertNull("$ip hauria de ser vàlida", ServidorOllama.validarHost(ip))
        }
    }

    @Test
    fun `IPv4 invalides`() {
        // 256 (límite +1), 3 bloques, 5 bloques, bloque vacío, cero a la izquierda
        for (ip in listOf("256.1.1.1", "192.168.1", "1.2.3.4.5", "192..1.1", "192.168.01.1", "1.2.3.")) {
            assertEquals("$ip hauria de ser invàlida", ServidorOllama.ErrorHost.FORMAT, ServidorOllama.validarHost(ip))
        }
    }

    @Test
    fun `noms de host valids`() {
        for (nom in listOf("localhost", "pc-milton", "ollama.local", "a", "a".repeat(63))) {
            assertNull("$nom hauria de ser vàlid", ServidorOllama.validarHost(nom))
        }
    }

    @Test
    fun `noms de host invalids`() {
        // guion al principio/final, trozo vacío, trozo de 64 (límite +1)
        for (nom in listOf("-pc", "pc-", "ollama..local", ".local", "a".repeat(64))) {
            assertEquals("$nom hauria de ser invàlid", ServidorOllama.ErrorHost.FORMAT, ServidorOllama.validarHost(nom))
        }
    }

    // ── Validación del puerto ──

    @Test
    fun `port buit es valid (= 11434)`() = assertNull(ServidorOllama.validarPort(""))

    @Test
    fun `limits del port`() {
        assertEquals(ServidorOllama.ErrorPort.FORA_DE_RANG, ServidorOllama.validarPort("0"))
        assertNull(ServidorOllama.validarPort("1"))
        assertNull(ServidorOllama.validarPort("65535"))
        assertEquals(ServidorOllama.ErrorPort.FORA_DE_RANG, ServidorOllama.validarPort("65536"))
        assertEquals(ServidorOllama.ErrorPort.FORA_DE_RANG, ServidorOllama.validarPort("99999"))
    }

    // ── URL resultante ──

    @Test
    fun `camps buits fan servir localhost 11434`() {
        assertEquals("http://localhost:11434", ServidorOllama.urlBase("", ""))
        assertEquals(ConfigOllama.URL_BASE, ServidorOllama.urlBase("", ""))
    }

    @Test
    fun `amb valors fa servir els valors`() {
        assertEquals("http://192.168.1.10:8080", ServidorOllama.urlBase("192.168.1.10", "8080"))
        assertEquals("http://pc-milton:11434", ServidorOllama.urlBase("pc-milton", ""))
        assertEquals("http://localhost:9000", ServidorOllama.urlBase("", "9000"))
    }

    @Test
    fun `validacio conjunta`() {
        assertTrue(ServidorOllama.validar("192.168.1.10", "11434").esValid)
        assertFalse(ServidorOllama.validar("192.168.1.300", "11434").esValid)
        assertFalse(ServidorOllama.validar("localhost", "0").esValid)
    }
}
