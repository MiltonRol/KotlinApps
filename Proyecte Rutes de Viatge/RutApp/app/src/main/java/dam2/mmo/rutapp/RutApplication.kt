package dam2.mmo.rutapp

import android.app.Application
import dam2.mmo.rutapp.di.AppContainer
import org.osmdroid.config.Configuration
import java.io.File

/**
 * Application propia: Android la crea UNA vez al arrancar el proceso, antes que cualquier Activity.
 * Guarda el AppContainer para que todos los ViewModels compartan el mismo HttpClient y repositorios.
 * Registrada en el manifest con android:name=".RutApplication".
 */
class RutApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        configureOsmdroid()
    }

    private fun configureOsmdroid() {
        Configuration.getInstance().apply {
            // La política de los servidores de teselas de OSM exige un User-Agent que identifique la app;
            // sin él pueden bloquear las descargas y el mapa sale gris.
            userAgentValue = packageName
            // Por defecto osmdroid guarda la caché en almacenamiento externo (pide permisos en Android antiguos).
            // La movemos a cacheDir: privada, sin permisos y Android la puede limpiar si falta espacio.
            osmdroidBasePath = File(cacheDir, "osmdroid")
            osmdroidTileCache = File(cacheDir, "osmdroid/tiles")
        }
    }
}
