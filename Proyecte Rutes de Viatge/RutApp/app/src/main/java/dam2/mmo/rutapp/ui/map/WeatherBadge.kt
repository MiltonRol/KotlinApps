package dam2.mmo.rutapp.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import androidx.core.graphics.createBitmap

/**
 * Dibuja a mano (Canvas de Android) la "chapita" de un marcador: texto/emoji (tiempo, cima, refugio, bandera)
 * con borde de color (riesgo o tipo) y un piquito abajo que señala el punto exacto.
 * Por qué Canvas y no Compose: los marcadores de osmdroid son Views clásicas y solo aceptan un Drawable.
 */
fun mapBadge(context: Context, text: String, riskColor: Int): BitmapDrawable {
    val d = context.resources.displayMetrics.density     // trabajamos en dp para que se vea igual en todas las pantallas
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 14 * d
        color = android.graphics.Color.BLACK
        typeface = Typeface.DEFAULT_BOLD
    }
    val padding = 8 * d
    val boxHeight = 28 * d
    val pointer = 8 * d
    val border = 3 * d
    val width = textPaint.measureText(text) + padding * 2

    val bitmap: Bitmap = createBitmap((width + border).toInt(), (boxHeight + pointer + border).toInt())
    val canvas = Canvas(bitmap)
    val half = border / 2
    val box = RectF(half, half, width, boxHeight)

    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = riskColor
        style = Paint.Style.STROKE
        strokeWidth = border
    }
    canvas.drawRoundRect(box, 8 * d, 8 * d, fill)
    canvas.drawRoundRect(box, 8 * d, 8 * d, stroke)

    // Piquito triangular centrado bajo la caja
    val cx = (width + half) / 2
    val tip = Path().apply {
        moveTo(cx - pointer, boxHeight)
        lineTo(cx + pointer, boxHeight)
        lineTo(cx, boxHeight + pointer)
        close()
    }
    canvas.drawPath(tip, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = riskColor })

    // Texto centrado verticalmente: (ascent + descent) / 2 compensa la línea base de la fuente
    val baseline = boxHeight / 2 - (textPaint.ascent() + textPaint.descent()) / 2
    canvas.drawText(text, padding, baseline, textPaint)

    return BitmapDrawable(context.resources, bitmap)
}
