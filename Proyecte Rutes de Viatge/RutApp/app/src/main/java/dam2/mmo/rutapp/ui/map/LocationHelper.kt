package dam2.mmo.rutapp.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import dam2.mmo.rutapp.model.TrackPoint
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Ubicación aproximada con el LocationManager del sistema.
 * Por qué no Google Play Services (FusedLocationProvider): sería otra dependencia más y no funciona
 * en móviles sin servicios de Google. Para centrar un mapa, el LocationManager basta.
 */
object LocationHelper {

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    /** Devuelve la ubicación o null (sin permiso, sin proveedores activos o sin respuesta en 8 s). */
    @SuppressLint("MissingPermission")   // el permiso se comprueba en la primera línea
    suspend fun currentLocation(context: Context): TrackPoint? {
        if (!hasPermission(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        // 1) Última posición conocida: instantánea y sin gastar batería.
        //    Cada proveedor guarda la suya; nos quedamos con la MÁS RECIENTE (la de red puede ser de hace días).
        val newest = providers
            .mapNotNull { provider -> try { lm.getLastKnownLocation(provider) } catch (e: SecurityException) { null } }
            .maxByOrNull { it.time }
        if (newest != null) return TrackPoint(newest.latitude, newest.longitude)

        // 2) Si no hay ninguna guardada, pedimos UNA lectura nueva (con tiempo máximo)
        val provider = providers.firstOrNull { it != LocationManager.PASSIVE_PROVIDER } ?: return null
        return withTimeoutOrNull(8_000) {
            // suspendCancellableCoroutine convierte la API de callback en una función suspend
            suspendCancellableCoroutine { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }   // si vence el timeout, dejamos de escuchar
                try {
                    LocationManagerCompat.getCurrentLocation(lm, provider, signal, ContextCompat.getMainExecutor(context)) { loc ->
                        if (cont.isActive) cont.resume(loc?.let { TrackPoint(it.latitude, it.longitude) })
                    }
                } catch (e: SecurityException) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
    }
}
