package dam2.mmo.rutapp.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Fechas sin java.time: minSdk es 24 y java.time necesita API 26 (o activar "desugaring").
 * El DatePicker de Material 3 trabaja en milisegundos UTC a medianoche, por eso todo va en UTC.
 */
object DateUtils {
    /** Open-Meteo da previsión hasta 16 días (hoy + 15). El DatePicker no deja elegir más allá. */
    const val FORECAST_DAYS = 16
    private const val DAY_MS = 24L * 60 * 60 * 1000
    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    /** Hoy (fecha del móvil) expresado como medianoche UTC, que es como lo representa el DatePicker. */
    fun todayUtcMillis(): Long {
        val local = Calendar.getInstance()
        return Calendar.getInstance(UTC).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    fun isWithinForecast(utcMillis: Long): Boolean {
        val today = todayUtcMillis()
        return utcMillis in today..(today + (FORECAST_DAYS - 1) * DAY_MS)
    }

    // SimpleDateFormat no es thread-safe: se crea uno nuevo en cada llamada en vez de compartirlo.
    private fun isoFormat() = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = UTC }

    fun millisToIso(utcMillis: Long): String = isoFormat().format(Date(utcMillis))

    fun isoToMillis(iso: String): Long? = runCatching { isoFormat().parse(iso)?.time }.getOrNull()

    /** "2026-11-24" -> "24/11/2026" (formato que se ve en pantalla y en la crónica). */
    fun isoToDisplay(iso: String): String {
        val parts = iso.split("-")
        return if (parts.size == 3) "${parts[2]}/${parts[1]}/${parts[0]}" else iso
    }
}
