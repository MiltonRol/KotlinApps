package dam2.mmo.rutapp.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import dam2.mmo.rutapp.model.RouteEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

/**
 * Capa de datos de ficheros (el "StorageRepository" del manual Storage-InternExtern):
 *  - INTERNO (filesDir): histórico privado en JSON. Nadie más lo ve y se borra al desinstalar.
 *  - EXTERNO (SAF): escribe en la Uri que el usuario eligió con CreateDocument. Persiste aunque se desinstale.
 *  - Compartir: crea un .gpx temporal en cacheDir/shared y lo expone con FileProvider.
 * Todo se ejecuta en Dispatchers.IO para no bloquear el hilo de la UI mientras se escribe en disco.
 */
class StorageRepository(private val context: Context, private val json: Json) {

    // Mutex: si se guardan dos rutas muy seguidas, dos corrutinas podrían escribir el fichero
    // a la vez y dejarlo corrupto. Con el candado, la segunda espera a que acabe la primera.
    private val fileMutex = Mutex()

    private val historyFile: File get() = File(context.filesDir, HISTORY_FILE)

    /** Lee el histórico. Si no existe (primera vez) o está corrupto, devuelve lista vacía en vez de petar. */
    suspend fun loadHistory(): List<RouteEntry> = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            val file = historyFile
            if (!file.exists()) return@withLock emptyList()
            try {
                json.decodeFromString<List<RouteEntry>>(file.readText())
            } catch (e: SerializationException) {
                emptyList()
            } catch (e: IllegalArgumentException) {
                emptyList()
            }
        }
    }

    /** Sobrescribe el fichero entero con la lista nueva (lo más simple para un JSON pequeño). */
    suspend fun saveHistory(entries: List<RouteEntry>) = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            historyFile.writeText(json.encodeToString(entries))
        }
    }

    /**
     * Escritura en almacenamiento EXTERNO vía Storage Access Framework.
     * No usamos rutas tipo /sdcard/... (prohibido con Scoped Storage, API 29+): solo la Uri que da el sistema.
     * .use { } cierra el stream aunque falle la escritura.
     */
    suspend fun writeToUri(uri: Uri, content: String) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri) ?: throw IOException("No se pudo abrir $uri")
        stream.use { it.write(content.toByteArray(Charsets.UTF_8)) }
    }

    /**
     * Prepara un .gpx para compartir con otras apps (Wikiloc, Komoot, Maps, correo...).
     * Va a cacheDir (temporal) y se devuelve como content:// Uri de FileProvider con permisos de lectura.
     */
    suspend fun createShareableFile(fileName: String, content: String): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
        val file = File(dir, fileName)
        file.writeText(content)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private companion object {
        const val HISTORY_FILE = "diari_viatges.json"   // nombre que propone el enunciado
        const val SHARE_DIR = "shared"                  // debe coincidir con res/xml/file_paths.xml
    }
}
