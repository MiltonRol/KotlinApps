package dam2.mmo.ollamachat.data

/**
 * Reglas de la dirección y el puerto del servidor Ollama que el usuario escribe en Ajustos.
 *
 * Kotlin puro (sin Android ni Compose): lo usan la pantalla (para avisar mientras se escribe),
 * el ViewModel (para no guardar nunca un valor malo) y los tests (ServidorOllamaTest).
 * Una sola fuente de las reglas → la UI y el ViewModel no pueden discrepar.
 *
 * Dos niveles de protección ANTES de intentar conectar:
 *  1. FILTRO (filtrarHost / filtrarPort): se aplica a cada tecla y deja fuera los caracteres
 *     que nunca pueden ser válidos (espacios, letras en el puerto, `ñ`, `@`...).
 *  2. VALIDACIÓN (validarHost / validarPort): comprueba que el conjunto tiene sentido
 *     (4 números de 0 a 255 en una IP, puerto de 1 a 65535...). Con un error, «Desa» se deshabilita.
 *
 * Campo VACÍO = válido = usar el valor por defecto (ConfigOllama: localhost:11434).
 */
object ServidorOllama {

    /** Longitud máxima de un nombre de host (RFC 1123). */
    const val MAX_HOST = 253

    /** 65535 tiene 5 cifras: más dígitos nunca pueden ser un puerto. */
    const val MAX_DIGITS_PORT = 5

    private const val MAX_ETIQUETA = 63     // cada trozo entre puntos de un nombre
    private const val PORT_MIN = 1
    private const val PORT_MAX = 65535
    private const val OCTET_MAX = 255

    enum class ErrorHost {
        /** No es una IPv4 válida ni un nombre de host válido. */
        FORMAT
    }

    enum class ErrorPort {
        /** No es un número entre 1 y 65535. */
        FORA_DE_RANG
    }

    /** Resultado de validar los dos campos a la vez. */
    data class Validacio(val errorHost: ErrorHost?, val errorPort: ErrorPort?) {
        val esValid: Boolean get() = errorHost == null && errorPort == null
    }

    // ── 1. FILTROS (en cada tecla) ──────────────────────────────────────────

    /**
     * Deja solo lo que puede formar parte de una dirección: letras ASCII, dígitos, `.` y `-`.
     * Si se PEGA una URL entera («http://192.168.1.10:11434/api»), se queda con la dirección
     * («192.168.1.10»): quita el esquema y corta en el primer `:` o `/` (el puerto va en su campo).
     */
    fun filtrarHost(text: String): String {
        var t = text.trim()
        // ignoreCase: también «HTTP://» pegado de algún sitio
        for (esquema in listOf("http://", "https://")) {
            if (t.startsWith(esquema, ignoreCase = true)) t = t.substring(esquema.length)
        }
        t = t.substringBefore('/').substringBefore(':')
        return t.filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '.' || it == '-' }
            .take(MAX_HOST)
    }

    /** Solo dígitos y como máximo 5 (el teclado numérico ya ayuda, pero se puede pegar texto). */
    fun filtrarPort(text: String): String = text.filter { it in '0'..'9' }.take(MAX_DIGITS_PORT)

    // ── 2. VALIDACIÓN (antes de guardar y de conectar) ──────────────────────

    /** null si es válido. Vacío es válido (= localhost). */
    fun validarHost(host: String): ErrorHost? {
        if (host.isEmpty()) return null
        // Solo dígitos y puntos → se trata como IPv4 (así «1.2.3» o «999.1.1.1» no pasan como nombre).
        val esIp = host.all { it.isDigit() || it == '.' }
        val valid = if (esIp) esIpv4Valida(host) else esNomValid(host)
        return if (valid) null else ErrorHost.FORMAT
    }

    /** null si es válido. Vacío es válido (= 11434). */
    fun validarPort(port: String): ErrorPort? {
        if (port.isEmpty()) return null
        val numero = port.toIntOrNull() // null si no son dígitos o no cabe en un Int
        return if (numero != null && numero in PORT_MIN..PORT_MAX) null else ErrorPort.FORA_DE_RANG
    }

    fun validar(host: String, port: String) = Validacio(validarHost(host), validarPort(port))

    /**
     * URL base para el repositorio. Campos vacíos → valores por defecto.
     * Se llama solo con valores ya validados (la UI y el ViewModel lo garantizan).
     */
    fun urlBase(host: String, port: String): String {
        val h = host.ifEmpty { ConfigOllama.HOST_PER_DEFECTE }
        val p = port.ifEmpty { ConfigOllama.PORT_PER_DEFECTE.toString() }
        return "http://$h:$p"
    }

    /** Texto corto para mostrar en el menú: «localhost:11434». */
    fun adreca(host: String, port: String): String = urlBase(host, port).removePrefix("http://")

    // ── Reglas internas ──────────────────────────────────────────────────────

    /** 4 bloques de 1 a 3 cifras, cada uno de 0 a 255. Sin ceros a la izquierda («01» se rechaza). */
    private fun esIpv4Valida(ip: String): Boolean {
        val parts = ip.split('.')
        return parts.size == 4 && parts.all { part ->
            part.length in 1..3 &&
                (part == "0" || !part.startsWith('0')) &&
                part.toInt() in 0..OCTET_MAX
        }
    }

    /**
     * Nombre de host (RFC 1123): trozos separados por puntos, cada uno de 1 a 63 caracteres
     * alfanuméricos o `-`, sin empezar ni acabar en `-`. Ejemplos: localhost, pc-milton, ollama.local
     */
    private fun esNomValid(nom: String): Boolean {
        if (nom.length > MAX_HOST) return false
        return nom.split('.').all { etiqueta ->
            etiqueta.length in 1..MAX_ETIQUETA &&
                !etiqueta.startsWith('-') && !etiqueta.endsWith('-') &&
                etiqueta.all { it.isLetterOrDigit() || it == '-' }
        }
    }
}
