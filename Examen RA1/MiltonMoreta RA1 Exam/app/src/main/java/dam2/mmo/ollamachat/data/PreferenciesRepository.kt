package dam2.mmo.ollamachat.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Preferencias tal y como se guardan: TEXTO (el `name` de cada enum), o null si nunca se eligió.
 *
 * Por qué String y no los enums Idioma/PaletaColor: esos enums son de la capa de UI
 * (PaletaColor lleva ColorScheme de Compose). La capa de datos no debe depender de la UI;
 * el ViewModel traduce texto ↔ enum.
 */
data class PreferenciesGuardades(
    val idioma: String? = null,
    val paleta: String? = null,
    val modeTema: String? = null,
    /** Dirección del servidor Ollama escrita en Ajustos; null = no se ha puesto (→ localhost). */
    val hostServidor: String? = null,
    /** Puerto escrito en Ajustos; null = no se ha puesto (→ 11434). */
    val portServidor: String? = null
)

/**
 * Contrato del almacén de preferencias.
 * Es una interfaz para que el ViewModel no dependa de Android (Context, DataStore):
 * la app usa DataStorePreferencies y los tests un almacén falso en memoria.
 */
interface MagatzemPreferencies {
    /** Emite las preferencias al empezar y cada vez que cambian. */
    val preferencies: Flow<PreferenciesGuardades>
    suspend fun guardarIdioma(nom: String)
    suspend fun guardarPaleta(nom: String)
    suspend fun guardarModeTema(nom: String)
    /** Guarda dirección y puerto JUNTOS (una sola escritura). Vacío = borrar = volver al valor por defecto. */
    suspend fun guardarServidor(host: String, port: String)
}

/**
 * UNA sola instancia de DataStore por fichero: preferencesDataStore() como propiedad de extensión
 * a nivel de fichero lo garantiza. Dos instancias sobre el mismo fichero lanzan
 * IllegalStateException ("multiple DataStores active for the same file").
 */
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "preferencies")

/**
 * Implementación real con DataStore Preferences (sustituto moderno de SharedPreferences):
 * asíncrono (suspend / Flow), sin bloquear el hilo principal y seguro ante escrituras a la vez.
 */
class DataStorePreferencies(context: Context) : MagatzemPreferencies {

    // applicationContext: el DataStore vive lo que la app; guardar la Activity la filtraría en memoria.
    private val dataStore = context.applicationContext.dataStore

    // Claves tipadas: el nombre es el que se escribe en el fichero.
    private object Claus {
        val IDIOMA = stringPreferencesKey("idioma")
        val PALETA = stringPreferencesKey("paleta")
        val MODE_TEMA = stringPreferencesKey("mode_tema")
        val HOST_SERVIDOR = stringPreferencesKey("host_servidor")
        val PORT_SERVIDOR = stringPreferencesKey("port_servidor")
    }

    override val preferencies: Flow<PreferenciesGuardades> = dataStore.data.map { prefs ->
        PreferenciesGuardades(
            idioma = prefs[Claus.IDIOMA],
            paleta = prefs[Claus.PALETA],
            modeTema = prefs[Claus.MODE_TEMA],
            hostServidor = prefs[Claus.HOST_SERVIDOR],
            portServidor = prefs[Claus.PORT_SERVIDOR]
        )
    }

    // edit {} es atómico: lee, cambia y escribe el fichero de una vez.
    override suspend fun guardarIdioma(nom: String) {
        dataStore.edit { it[Claus.IDIOMA] = nom }
    }

    override suspend fun guardarPaleta(nom: String) {
        dataStore.edit { it[Claus.PALETA] = nom }
    }

    override suspend fun guardarModeTema(nom: String) {
        dataStore.edit { it[Claus.MODE_TEMA] = nom }
    }

    override suspend fun guardarServidor(host: String, port: String) {
        // Un solo edit: los dos valores cambian a la vez (nunca se ve la dirección nueva con el puerto viejo).
        dataStore.edit { prefs ->
            // Vacío → se BORRA la clave: así "por defecto" no queda guardado como texto vacío.
            if (host.isEmpty()) prefs.remove(Claus.HOST_SERVIDOR) else prefs[Claus.HOST_SERVIDOR] = host
            if (port.isEmpty()) prefs.remove(Claus.PORT_SERVIDOR) else prefs[Claus.PORT_SERVIDOR] = port
        }
    }
}
