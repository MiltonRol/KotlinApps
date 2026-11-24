package dam2.mmo.rutapp.ui.export

import android.content.Context
import dam2.mmo.rutapp.R
import dam2.mmo.rutapp.domain.DateUtils
import dam2.mmo.rutapp.domain.WeatherRisk
import dam2.mmo.rutapp.model.RouteEntry
import dam2.mmo.rutapp.ui.WeatherCodes
import dam2.mmo.rutapp.ui.labelRes
import kotlin.math.roundToInt

/**
 * Texto de la crónica (Markdown, que también se lee bien como .txt) para exportar y compartir.
 * Recibe un Context de la Activity: sus recursos ya están en el idioma elegido en la app.
 */
object ChronicleFormatter {

    fun format(context: Context, entry: RouteEntry): String = buildString {
        fun s(id: Int, vararg args: Any) = context.getString(id, *args)
        val yesNo = s(if (entry.isSolo) R.string.yes else R.string.no)

        appendLine("# ${entry.routeName}")
        appendLine()
        appendLine("**${entry.startLabel} → ${entry.destinationLabel}**")
        appendLine()
        appendLine("- ${s(R.string.chronicle_date, DateUtils.isoToDisplay(entry.date))}")
        appendLine("- ${s(R.string.chronicle_type, s(entry.routeType.labelRes()), s(entry.difficulty.labelRes()))}")
        appendLine("- ${s(R.string.chronicle_distance, entry.distanceKm, entry.ascentM.roundToInt(), entry.descentM.roundToInt())}")
        appendLine("- ${s(R.string.chronicle_duration, formatDuration(entry.durationMin))}")
        appendLine("- ${s(R.string.chronicle_budget, entry.estimatedBudget)}")
        appendLine("- ${s(R.string.chronicle_solo, yesNo)}")
        appendLine()
        appendLine("## ${s(R.string.chronicle_weather_title)}")
        entry.weather.forEach { sample ->
            val h = WeatherRisk.representative(sample.hourly)
            appendLine(
                "- " + s(
                    R.string.chronicle_weather_line,
                    sample.distanceKm,
                    (sample.point.ele ?: 0.0).roundToInt(),
                    WeatherCodes.emoji(h?.weatherCode),
                    s(WeatherCodes.descriptionRes(h?.weatherCode)),
                    (h?.temperature ?: 0.0).roundToInt(),
                    (h?.windGusts ?: 0.0).roundToInt(),
                    s(sample.risk.labelRes()),
                ),
            )
        }
        if (entry.notes.isNotBlank()) {
            appendLine()
            appendLine("## ${s(R.string.chronicle_notes_title)}")
            appendLine(entry.notes)
        }
        appendLine()
        appendLine("_${s(R.string.chronicle_footer)}_")
    }

    /** 275 min -> "4 h 35 min". */
    fun formatDuration(minutes: Double): String {
        val total = minutes.roundToInt()
        return if (total >= 60) "${total / 60} h ${total % 60} min" else "$total min"
    }
}
