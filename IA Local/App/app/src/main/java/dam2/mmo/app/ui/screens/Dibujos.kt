package dam2.mmo.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dam2.mmo.app.model.Producto
import dam2.mmo.app.model.Recipiente
import dam2.mmo.app.model.TipoBebida
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import dam2.mmo.app.model.AdornoCafe
import dam2.mmo.app.model.Cafe
import dam2.mmo.app.model.Bebida
import dam2.mmo.app.model.CrepeSalada
import dam2.mmo.app.model.Decoracion
import dam2.mmo.app.model.Helado
import dam2.mmo.app.model.FormaRelleno
import dam2.mmo.app.model.Relleno
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import dam2.mmo.app.model.Topping
import kotlin.math.min

// ============================================================
//  DIBUJOS VECTORIALES (SVG) DEL HELADO Y LAS BEBIDAS
//
//  ¿Por qué no archivos .svg / vector drawables en res/drawable?
//  Porque un drawable tiene los colores "horneados": para que cada bola
//  cambie de color según el sabor habría que teñir capas por separado.
//  Aquí usamos la MISMA sintaxis de path SVG ("M x y L ... Q ... Z"),
//  la convertimos a Path de Compose con PathParser y la pintamos en un
//  Canvas con el color que diga el estado -> dibujo 100% dinámico.
//
//  Todas las coordenadas están en un "viewBox" de 100 x 150 (como en SVG):
//  enViewBox() escala y centra ese lienzo al tamaño real del Canvas.
// ============================================================

private const val VB_ANCHO = 100f
private const val VB_ALTO = 150f
private const val RADIO_BOLA = 20f

/** Hueco extra encima del helado para que lo clavado en la bola de arriba (Kit Kat) no se salga del Canvas. */
private const val MARGEN_SUP = 18f

/** Bola neutra sobre la que se enseña cada topping en su tarjeta. */
private val COLOR_BOLA_MUESTRA = Color(0xFFF8BBD0)

/** Color de una bola cuyo sabor aún no se ha elegido. */
private val COLOR_SIN_SABOR = Color(0xFFE0E0E0)

// Paleta fija de los recipientes.
private val COLOR_GALLETA = Color(0xFFE0A96D)
private val COLOR_GALLETA_OSCURO = Color(0xFFB07A42)
private val COLOR_TARRINA = Color(0xFFF8BBD0)
private val COLOR_TARRINA_BORDE = Color(0xFFEC407A)
private val COLOR_CREPE = Color(0xFFF6D28B)
private val COLOR_CREPE_TOSTADO = Color(0xFFC99447)
private val COLOR_CUCHARA = Color(0xFFBDBDBD)
private val COLOR_PAJITA = Color(0xFFE53935)

/** Convierte un "d" de SVG en un Path de Compose. */
private fun svg(d: String): Path = PathParser().parsePathString(d).toPath()

// `by lazy`: cada path se parsea UNA vez (la primera vez que se dibuja) y se
// reutiliza en cada frame. Parsear dentro del Canvas lo haría 60 veces por segundo.

// --- Bola: el goteo de la parte de abajo, relativo al centro (0,0) ---
private val GOTEO by lazy { svg("M-20 4 Q-15 15 -10 8 Q-5 16 0 8 Q5 16 10 8 Q15 15 20 4 Z") }

// --- Cono ---
private val CONO by lazy { svg("M26 78 L74 78 L50 148 Z") }
private val CONO_REJILLA by lazy {
    svg("M32 84 L58 140 M44 80 L66 122 M58 80 L71 104 M68 84 L42 140 M56 80 L34 122 M42 80 L29 104")
}
private val CONO_BORDE by lazy { svg("M22 74 Q50 68 78 74 L77 84 Q50 78 23 84 Z") }

// --- Tarrina ---
private val TARRINA by lazy { svg("M20 98 L80 98 L72 146 L28 146 Z") }
private val TARRINA_RAYAS by lazy { svg("M35 98 L38 146 M50 98 L50 146 M65 98 L62 146") }
private val TARRINA_BORDE by lazy {
    svg("M15 90 L85 90 Q87 90 87 92 L87 98 Q87 100 85 100 L15 100 Q13 100 13 98 L13 92 Q13 90 15 90 Z")
}

// --- Crepe (triángulo doblado con el borde superior curvo) ---
private val CREPE by lazy { svg("M8 78 Q50 102 92 78 L58 146 Q50 151 42 146 Z") }
private val CREPE_PLIEGUE by lazy { svg("M8 78 Q32 104 46 147") }
private val CREPE_MANCHAS = listOf(
    Offset(32f, 100f), Offset(66f, 100f), Offset(48f, 112f), Offset(58f, 128f), Offset(42f, 132f)
)

// --- Gofre (rectángulo redondeado con cuadrícula) ---
private val GOFRE by lazy {
    svg("M10 104 Q10 98 16 98 L84 98 Q90 98 90 104 L90 136 Q90 142 84 142 L16 142 Q10 142 10 136 Z")
}
private val GOFRE_REJILLA by lazy {
    svg("M10 109 L90 109 M10 120 L90 120 M10 131 L90 131 M23 98 L23 142 M36 98 L36 142 M50 98 L50 142 M64 98 L64 142 M77 98 L77 142")
}

// --- Vaso de bebida ---
private val VASO by lazy { svg("M24 30 L76 30 L68 146 L32 146 Z") }
private val VASO_LIQUIDO by lazy { svg("M26.5 50 L73.5 50 L67.5 144 L32.5 144 Z") }
private val CRISTALES_HIELO = listOf(
    Offset(38f, 70f), Offset(55f, 82f), Offset(45f, 100f), Offset(60f, 115f),
    Offset(40f, 125f), Offset(52f, 60f), Offset(48f, 135f), Offset(62f, 95f)
)
// Cubitos del batido con hielo: posición + giro (fijos, para que no "bailen").
private val CUBITOS = listOf(Offset(42f, 76f) to 15f, Offset(58f, 94f) to -20f, Offset(46f, 116f) to 30f)

// ------------------------------------------------------------
//  Utilidades de dibujo
// ------------------------------------------------------------

/**
 * Escala y centra un lienzo lógico ancho x alto dentro del Canvas real,
 * manteniendo la proporción (como preserveAspectRatio="xMidYMid meet" en SVG).
 * Así todos los dibujos usan coordenadas fijas, sea cual sea el tamaño en pantalla.
 */
private inline fun DrawScope.enViewBox(ancho: Float, alto: Float, dibujo: DrawScope.() -> Unit) {
    val s = min(size.width / ancho, size.height / alto)
    val dx = (size.width - ancho * s) / 2f
    val dy = (size.height - alto * s) / 2f
    withTransform({
        translate(dx, dy)
        scale(s, s, pivot = Offset.Zero)
    }, dibujo)
}

/**
 * Una bola de helado: círculo + goteo + contorno superior + brillo.
 * @param escala       0..1 para la animación de "aparecer con rebote".
 * @param toppings     se dibujan encima, en las coordenadas de la bola (rebotan con ella).
 * @param esLaDeArriba solo en ella se clavan las piezas grandes (barrita, galleta).
 */
private fun DrawScope.dibujarBola(
    centro: Offset,
    color: Color,
    escala: Float = 1f,
    toppings: List<Topping> = emptyList(),
    esLaDeArriba: Boolean = false
) {
    if (escala <= 0f) return
    // lerp hacia negro = el mismo color un 25 % más oscuro, para el contorno.
    val contorno = lerp(color, Color.Black, 0.25f)
    withTransform({
        translate(centro.x, centro.y)
        scale(escala, escala, pivot = Offset.Zero)
    }) {
        drawCircle(color, RADIO_BOLA, Offset.Zero)
        drawPath(GOTEO, color)
        // Solo el arco de arriba: un círculo completo cruzaría el goteo.
        drawArc(
            color = contorno,
            startAngle = 170f,
            sweepAngle = 200f,
            useCenter = false,
            topLeft = Offset(-RADIO_BOLA, -RADIO_BOLA),
            size = Size(RADIO_BOLA * 2, RADIO_BOLA * 2),
            style = Stroke(1.2f)
        )
        // Brillo: óvalo blanco semitransparente arriba a la izquierda (da volumen).
        drawOval(Color.White.copy(alpha = 0.45f), Offset(-13f, -15f), Size(10f, 6f))
        if (toppings.isNotEmpty()) dibujarToppings(toppings, esLaDeArriba)
    }
}

/**
 * Dónde va cada bola según el recipiente y cuántas hay.
 * Cono: apiladas en vertical. Resto: lado a lado (y la 3.ª encima en la tarrina).
 */
private fun posicionesBolas(r: Recipiente?, n: Int): List<Offset> {
    if (n <= 0) return emptyList()
    val tabla: List<List<Offset>> = when (r) {
        Recipiente.TARRINA -> listOf(
            listOf(Offset(50f, 80f)),
            listOf(Offset(36f, 82f), Offset(64f, 82f)),
            listOf(Offset(33f, 84f), Offset(67f, 84f), Offset(50f, 64f))
        )
        Recipiente.CREPE -> listOf(
            listOf(Offset(50f, 78f)),
            listOf(Offset(36f, 78f), Offset(64f, 78f))
        )
        Recipiente.GOFRE -> listOf(
            listOf(Offset(50f, 80f)),
            listOf(Offset(34f, 82f), Offset(66f, 82f))
        )
        Recipiente.CONO, null -> emptyList()  // el cono se calcula abajo
    }
    // Si no hay entrada en la tabla (cono o más bolas de las previstas): apiladas.
    return tabla.getOrNull(n - 1) ?: List(n) { i -> Offset(50f, 64f - i * 20f) }
}

private fun DrawScope.conoCuerpo(alpha: Float = 1f) {
    drawPath(CONO, COLOR_GALLETA, alpha = alpha)
    // clipPath: la rejilla solo se ve DENTRO del cono (como un clip-path de SVG).
    clipPath(CONO) { drawPath(CONO_REJILLA, COLOR_GALLETA_OSCURO, alpha = alpha, style = Stroke(1.5f)) }
}

private fun DrawScope.conoBorde(alpha: Float = 1f) = drawPath(CONO_BORDE, COLOR_GALLETA_OSCURO, alpha = alpha)

private fun DrawScope.cuchara() {
    drawLine(COLOR_CUCHARA, Offset(64f, 92f), Offset(82f, 56f), strokeWidth = 4f, cap = StrokeCap.Round)
    drawOval(COLOR_CUCHARA, Offset(78f, 42f), Size(10f, 15f))
}

private fun DrawScope.tarrina() {
    drawPath(TARRINA, COLOR_TARRINA)
    clipPath(TARRINA) { drawPath(TARRINA_RAYAS, Color.White, alpha = 0.7f, style = Stroke(5f)) }
    drawPath(TARRINA_BORDE, COLOR_TARRINA_BORDE)
}

private fun DrawScope.crepe() {
    drawPath(CREPE, COLOR_CREPE)
    CREPE_MANCHAS.forEach { drawCircle(COLOR_CREPE_TOSTADO, 2.5f, it) }
    drawPath(CREPE_PLIEGUE, COLOR_CREPE_TOSTADO, style = Stroke(2f))
}

private fun DrawScope.gofre() {
    drawPath(GOFRE, COLOR_GALLETA)
    clipPath(GOFRE) { drawPath(GOFRE_REJILLA, COLOR_GALLETA_OSCURO, style = Stroke(2.5f)) }
}

// ------------------------------------------------------------
//  Toppings. Coordenadas LOCALES de la bola: centro (0,0), radio 20,
//  y negativo = hacia arriba. Así el mismo código vale para cualquier bola.
// ------------------------------------------------------------

private val COLORES_ALEGRES = listOf(
    Color(0xFFE53935), Color(0xFFFDD835), Color(0xFF1E88E5),
    Color(0xFF43A047), Color(0xFFEC407A), Color(0xFFFB8C00)
)

// Capa de sirope: cubre la parte de arriba de la bola y acaba en gotas.
private val SIROPE_CAPA by lazy {
    svg("M-19.5 -5 C-21 -16 -12 -21.5 0 -21.5 C12 -21.5 21 -16 19.5 -5 Q18 -1 16.5 -5 Q15 4 13 -4 Q10 0 7.5 -6 Q5 6 2.5 -5 Q0 -1 -3 -6 Q-5.5 3 -8 -5 Q-11 -1 -13.5 -5 Q-16 5 -17.5 -4 Q-18.5 -2 -19.5 -5 Z")
}
// Hilo en zigzag para el 2.º y 3.º sirope (si todos fueran capa, solo se vería el último).
private val SIROPE_HILO by lazy { svg("M-16 -8 L-10 -16 L-5 -6 L1 -17 L6 -7 L12 -15 L16 -8") }

// Posiciones fijas (no aleatorias): con Random el dibujo "temblaría" en cada recomposición.
private val PUNTOS_VIRUTAS = listOf(
    Triple(-12f, -12f, 30f), Triple(-5f, -17f, 100f), Triple(3f, -14f, 160f), Triple(10f, -16f, 60f),
    Triple(15f, -9f, 130f), Triple(-16f, -4f, 80f), Triple(-8f, -7f, 150f), Triple(1f, -6f, 20f),
    Triple(8f, -8f, 110f), Triple(13f, -2f, 40f), Triple(-3f, -11f, 70f), Triple(6f, -19f, 0f)
)
private val PUNTOS_TROZOS = listOf(
    Offset(-11f, -13f), Offset(-2f, -17f), Offset(8f, -14f), Offset(14f, -6f),
    Offset(-15f, -4f), Offset(3f, -8f), Offset(-6f, -6f)
)
private val PUNTOS_CONFITES = listOf(
    Offset(-10f, -14f), Offset(0f, -18f), Offset(10f, -13f), Offset(-14f, -4f),
    Offset(5f, -7f), Offset(14f, -3f), Offset(-4f, -8f)
)
private val PUNTOS_FRESA = listOf(Offset(-9f, -15f), Offset(7f, -17f), Offset(13f, -6f))
private val PEPITAS_FRESA = listOf(Offset(-1.5f, 0f), Offset(1.5f, 1f), Offset(0f, 2.5f))
private val PEPITAS_GALLETA = listOf(Offset(-3f, -2f), Offset(2f, -4f), Offset(3f, 2f), Offset(-2f, 3f), Offset(0f, 0f))

/** Variantes impares en espejo: dos toppings de la misma forma (galleta + pistacho) no se pisan. */
private fun Offset.variante(v: Int): Offset = if (v % 2 == 1) Offset(-x, y + 2f) else this

/**
 * Pinta los toppings sobre una bola. Se ordenan por Decoracion (siropes debajo)
 * y se agrupan por forma para saber qué número de variante es cada uno.
 */
private fun DrawScope.dibujarToppings(toppings: List<Topping>, esLaDeArriba: Boolean) {
    toppings
        .sortedBy { it.decoracion.ordinal }
        .groupBy { it.decoracion }
        .forEach { (decoracion, lista) ->
            lista.forEachIndexed { v, t ->
                val color = Color(t.color)
                when (decoracion) {
                    Decoracion.SIROPE -> sirope(color, v)
                    Decoracion.NATA -> if (esLaDeArriba) nata()
                    Decoracion.VIRUTAS -> virutas()
                    Decoracion.CONFITES -> confites()
                    Decoracion.TROZOS -> trozos(color, v)
                    Decoracion.FRUTA -> fresas(color)
                    Decoracion.RODAJAS -> rodajas(color, v)
                    Decoracion.BARRITA -> if (esLaDeArriba) barrita(color, v)
                    Decoracion.GALLETA -> if (esLaDeArriba) galleta(color, v)
                }
            }
        }
}

private fun DrawScope.sirope(color: Color, v: Int) {
    if (v == 0) {
        drawPath(SIROPE_CAPA, color)
        // Contorno un poco más oscuro: sin él, el sirope blanco no se ve sobre la nata.
        drawPath(SIROPE_CAPA, lerp(color, Color.Black, 0.2f), style = Stroke(0.6f))
        drawOval(Color.White.copy(alpha = 0.35f), Offset(-10f, -19f), Size(7f, 3f))
    } else {
        // Cada hilo extra un poco más abajo que el anterior.
        translate(0f, (v - 1) * 6f) {
            drawPath(SIROPE_HILO, color, style = Stroke(2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

private fun DrawScope.virutas() {
    PUNTOS_VIRUTAS.forEachIndexed { i, (x, y, angulo) ->
        val p = Offset(x, y)
        // rotate con pivot = el propio punto: cada palito gira sobre sí mismo.
        rotate(angulo, pivot = p) {
            drawLine(
                COLORES_ALEGRES[i % COLORES_ALEGRES.size],
                p - Offset(2f, 0f), p + Offset(2f, 0f),
                strokeWidth = 1.6f, cap = StrokeCap.Round
            )
        }
    }
}

private fun DrawScope.confites() {
    PUNTOS_CONFITES.forEachIndexed { i, p ->
        drawCircle(COLORES_ALEGRES[i % COLORES_ALEGRES.size], 2.6f, p)
        drawCircle(Color.White.copy(alpha = 0.6f), 0.8f, p + Offset(-0.9f, -0.9f))  // brillo
    }
}

private fun DrawScope.trozos(color: Color, v: Int) {
    val borde = lerp(color, Color.Black, 0.3f)
    PUNTOS_TROZOS.forEachIndexed { i, base ->
        val p = base.variante(v)
        rotate(i * 47f + v * 20f, pivot = p) {
            drawRect(color, p - Offset(2.3f, 1.7f), Size(4.6f, 3.4f))
            drawRect(borde, p - Offset(2.3f, 1.7f), Size(4.6f, 3.4f), style = Stroke(0.5f))
        }
    }
}

private fun DrawScope.fresas(color: Color) {
    PUNTOS_FRESA.forEach { p ->
        drawOval(color, p - Offset(3.5f, 3f), Size(7f, 8f))
        drawRect(Color(0xFF43A047), p - Offset(2.5f, 4.2f), Size(5f, 1.6f))      // hojitas
        PEPITAS_FRESA.forEach { drawCircle(Color(0xFFFFEB3B), 0.5f, p + it) }
    }
}

/** Dos barritas tipo Kit Kat clavadas e inclinadas. v impar = al otro lado. */
private fun DrawScope.barrita(color: Color, v: Int) {
    val ranura = lerp(color, Color.Black, 0.35f)
    val signo = if (v % 2 == 1) -1f else 1f
    rotate(12f * signo, pivot = Offset(6f * signo, -12f)) {
        for (k in 0..1) {
            val x = (3f + k * 6f) * signo - 2.5f
            drawRoundRect(color, Offset(x, -36f), Size(5f, 24f), CornerRadius(1.2f))
            drawLine(ranura, Offset(x + 2.5f, -34f), Offset(x + 2.5f, -14f), strokeWidth = 0.6f)
        }
    }
}

/** Galleta redonda clavada. Las pepitas contrastan: claras en la Oreo, oscuras en la Chips Ahoy. */
private fun DrawScope.galleta(color: Color, v: Int) {
    val c = Offset(-8f, -23f).let { if (v % 2 == 1) Offset(-it.x, it.y) else it }
    val pepita = if (color.luminance() < 0.3f) lerp(color, Color.White, 0.35f) else lerp(color, Color.Black, 0.55f)
    drawCircle(color, 8f, c)
    drawCircle(lerp(color, Color.Black, 0.3f), 8f, c, style = Stroke(0.8f))
    PEPITAS_GALLETA.forEach { drawCircle(pepita, 1.2f, c + it) }
}

/** Copete de nata montada encima de la bola de arriba: óvalos blancos apilados, de ancho a estrecho. */
private fun DrawScope.nata() {
    val sombra = Color(0xFFE0E0E0)
    listOf(Triple(-11f, -25f, 22f), Triple(-8f, -30f, 16f), Triple(-5f, -34f, 10f)).forEach { (x, y, ancho) ->
        drawOval(Color.White, Offset(x, y), Size(ancho, 7f))
        drawOval(sombra, Offset(x, y), Size(ancho, 7f), style = Stroke(0.6f))
    }
}

private val PUNTOS_RODAJAS = listOf(Offset(-10f, -14f), Offset(4f, -17f), Offset(13f, -7f))

/** Rodajas de fruta: piel, pulpa más clara y un anillo de pepitas (kiwi, plátano). */
private fun DrawScope.rodajas(color: Color, v: Int) {
    val pulpa = lerp(color, Color.White, 0.45f)
    val pepitas = lerp(color, Color.Black, 0.7f)
    PUNTOS_RODAJAS.forEach { base ->
        val p = base.variante(v)
        drawCircle(color, 4.2f, p)
        drawCircle(pulpa, 2.4f, p)
        // 6 pepitas en círculo: ángulo k * 60º (PI / 3 radianes).
        for (k in 0 until 6) {
            val a = k * PI / 3
            drawCircle(pepitas, 0.45f, p + Offset((cos(a) * 1.6).toFloat(), (sin(a) * 1.6).toFloat()))
        }
    }
}

// ------------------------------------------------------------
//  Relleno de la crepe salada (asoma por encima del crepe)
// ------------------------------------------------------------

private val LONCHA by lazy { svg("M18 96 Q24 70 36 80 Q44 64 52 78 Q62 64 70 80 Q80 72 84 96 Z") }
private val CUNAS by lazy { svg("M24 96 L34 62 L46 96 Z M52 96 L66 64 L78 96 Z") }
private val AGUJEROS_QUESO = listOf(
    Offset(34f, 82f) to 2.5f, Offset(31f, 90f) to 1.5f, Offset(66f, 80f) to 2.2f, Offset(63f, 89f) to 1.6f
)

private fun DrawScope.dibujarRellenos(rellenos: List<Relleno>) {
    // Ordenados por forma: la loncha detrás y las cuñas delante.
    rellenos.sortedBy { it.forma.ordinal }.forEach { r ->
        val color = Color(r.color)
        val borde = lerp(color, Color.Black, 0.25f)
        when (r.forma) {
            FormaRelleno.LONCHA -> {
                drawPath(LONCHA, color)
                drawPath(LONCHA, borde, style = Stroke(1f))
            }
            FormaRelleno.CUNA -> {
                drawPath(CUNAS, color)
                drawPath(CUNAS, borde, style = Stroke(1f))
                AGUJEROS_QUESO.forEach { (p, radio) -> drawCircle(lerp(color, Color.White, 0.5f), radio, p) }
            }
        }
    }
}

// ------------------------------------------------------------
//  Café (mismo viewBox 100 x 150 que las bebidas)
// ------------------------------------------------------------

private val TAZA by lazy { svg("M22 84 L78 84 L73 126 Q71 134 63 134 L37 134 Q29 134 27 126 Z") }
private val VASITO by lazy { svg("M30 70 L70 70 L66 136 L34 136 Z") }
private val VAPOR by lazy { svg("M40 72 Q35 62 40 54 Q45 46 40 36 M58 72 Q53 62 58 54 Q63 46 58 36") }
private val COLOR_TAZA = Color(0xFFFAFAFA)
private val COLOR_PLATO = Color(0xFFECEFF1)
private val COLOR_LECHE_CONDENSADA = Color(0xFFFFF3D6)
private val COLOR_ESPUMA = Color(0xFFF1E3D3)

/** Cubitos de hielo (batido con hielo y café con hielo). */
private fun DrawScope.cubitos() {
    CUBITOS.forEach { (p, angulo) ->
        rotate(angulo, pivot = p) {
            drawRoundRect(Color.White, p - Offset(6f, 6f), Size(12f, 12f), CornerRadius(2f), alpha = 0.55f)
            drawRoundRect(Color.White, p - Offset(6f, 6f), Size(12f, 12f), CornerRadius(2f), alpha = 0.9f, style = Stroke(1f))
        }
    }
}

/**
 * Café: el recipiente y lo de encima dependen de [AdornoCafe]; el color del líquido, del café.
 * Así 11 cafés se dibujan con 4 recipientes y unos pocos adornos.
 */
@Composable
fun CafeDibujo(cafe: Cafe, modifier: Modifier = Modifier) {
    val liquido = Color(cafe.colorLiquido)
    Canvas(modifier) {
        enViewBox(VB_ANCHO, VB_ALTO) {
            when (cafe.adorno) {
                AdornoCafe.HIELO -> {
                    // Vaso alto con cubitos, como el batido con hielo pero sin nata.
                    drawPath(VASO_LIQUIDO, liquido)
                    cubitos()
                    drawPath(VASO, Color.Gray, style = Stroke(2f))
                    drawLine(Color.White, Offset(31f, 40f), Offset(37f, 136f), strokeWidth = 3f, alpha = 0.6f, cap = StrokeCap.Round)
                }
                AdornoCafe.CAPAS -> {
                    // Bombón: vasito de cristal, leche condensada abajo y café arriba.
                    // clipPath: las capas son rectángulos recortados con la forma del vaso.
                    clipPath(VASITO) {
                        drawRect(liquido, Offset(30f, 84f), Size(40f, 52f))
                        drawRect(COLOR_LECHE_CONDENSADA, Offset(30f, 112f), Size(40f, 24f))
                    }
                    drawPath(VASITO, Color.Gray, style = Stroke(2f))
                }
                else -> {
                    // Taza: plato, asa (detrás del cuerpo), cuerpo y superficie del café.
                    drawOval(COLOR_PLATO, Offset(8f, 128f), Size(84f, 14f))
                    drawArc(
                        color = Color(0xFFBDBDBD), startAngle = -90f, sweepAngle = 180f, useCenter = false,
                        topLeft = Offset(66f, 92f), size = Size(20f, 24f), style = Stroke(5f)
                    )
                    drawPath(TAZA, COLOR_TAZA)
                    drawPath(TAZA, Color(0xFFBDBDBD), style = Stroke(1.5f))
                    drawOval(liquido, Offset(24f, 80f), Size(52f, 9f))
                    when (cafe.adorno) {
                        AdornoCafe.ESPUMA -> {
                            drawOval(COLOR_ESPUMA, Offset(26f, 79f), Size(48f, 9f))
                            drawOval(COLOR_ESPUMA, Offset(32f, 75f), Size(36f, 8f))
                            // Cacao espolvoreado.
                            listOf(Offset(42f, 79f), Offset(50f, 77f), Offset(57f, 80f)).forEach {
                                drawCircle(Color(0xFF6D4C41), 0.9f, it)
                            }
                        }
                        AdornoCafe.NATA -> {
                            // Copete de nata: óvalos de ancho a estrecho.
                            listOf(Triple(28f, 76f, 44f), Triple(33f, 69f, 34f), Triple(39f, 63f, 22f), Triple(45f, 58f, 10f))
                                .forEach { (x, y, ancho) ->
                                    drawOval(Color.White, Offset(x, y), Size(ancho, 9f))
                                    drawOval(Color(0xFFE0E0E0), Offset(x, y), Size(ancho, 9f), style = Stroke(0.6f))
                                }
                        }
                        AdornoCafe.BOLA_VAINILLA -> dibujarBola(Offset(50f, 70f), Color(0xFFF3E5AB))
                        else -> drawPath(VAPOR, Color.Gray, alpha = 0.45f, style = Stroke(2f, cap = StrokeCap.Round))
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------
//  Composables públicos
// ------------------------------------------------------------

/**
 * Escala de "entrada" de una bola: arranca en 0 y rebota hasta 1.
 * remember + LaunchedEffect(Unit): se anima UNA vez, al aparecer la bola.
 */
@Composable
private fun escalaEntrada(): Float {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        anim.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    return anim.value
}

/**
 * Helado completo: recipiente + una bola por color.
 * @param recipiente null = aún sin elegir -> se dibuja un cono "fantasma".
 * @param colores    un color por bola (de abajo arriba).
 */
@Composable
fun HeladoDibujo(
    recipiente: Recipiente?,
    colores: List<Color>,
    modifier: Modifier = Modifier,
    toppings: List<Topping> = emptyList(),
    rellenos: List<Relleno> = emptyList()   // solo crepe salada
) {
    // Una animación por bola. key(i): cada bola tiene su propio estado; si se quita
    // la bola 3 y se vuelve a poner, su estado se crea de nuevo y vuelve a rebotar.
    val animados = List(colores.size) { i ->
        key(i) { animateColorAsState(colores[i], tween(400), label = "colorBola").value }
    }
    val escalas = List(colores.size) { i -> key(i) { escalaEntrada() } }

    Canvas(modifier) {
        // Lienzo algo más alto que el de las bebidas y todo bajado MARGEN_SUP.
        enViewBox(VB_ANCHO, VB_ALTO + MARGEN_SUP) { translate(0f, MARGEN_SUP) {
            val posiciones = posicionesBolas(recipiente, animados.size)
            // Se dibujan de abajo arriba: la de encima tapa el goteo de la de abajo.
            // Los toppings van en todas las bolas; las piezas grandes solo en la última (la de arriba).
            fun bolas() = posiciones.forEachIndexed { i, p ->
                dibujarBola(p, animados[i], escalas[i], toppings, esLaDeArriba = i == posiciones.lastIndex)
            }

            // El ORDEN de las capas es lo que hace que la bola parezca "dentro" o "encima":
            when (recipiente) {
                null -> { conoCuerpo(alpha = 0.25f); conoBorde(alpha = 0.25f); bolas() }
                Recipiente.CONO -> { conoCuerpo(); bolas(); conoBorde() }      // el borde tapa la base de la bola
                Recipiente.TARRINA -> { cuchara(); bolas(); tarrina() }        // la tarrina tapa la parte de abajo
                Recipiente.CREPE -> { dibujarRellenos(rellenos); bolas(); crepe() } // el crepe envuelve bolas o relleno
                Recipiente.GOFRE -> { gofre(); bolas() }                       // las bolas se apoyan encima
            }
        } }
    }
}

/** Atajo: dibuja un Helado del pedido (las bolas sin sabor todavía salen en gris). */
@Composable
fun HeladoDibujo(helado: Helado, modifier: Modifier = Modifier) {
    val colores = List(helado.bolas) { i ->
        helado.sabores.getOrNull(i)?.let { Color(it.color) } ?: COLOR_SIN_SABOR
    }
    HeladoDibujo(helado.recipiente, colores, modifier, helado.toppings)
}

/**
 * Vaso de batido o granizado. El color del líquido se anima al cambiar de sabor.
 * @param colorSabor null = sin sabor elegido -> color por defecto del tipo.
 * @param conHielo   dibuja cubitos dentro del batido.
 */
@Composable
fun BebidaDibujo(
    tipo: TipoBebida,
    colorSabor: Color?,
    modifier: Modifier = Modifier,
    conHielo: Boolean = false
) {
    val color by animateColorAsState(
        colorSabor ?: Color(tipo.colorPorDefecto), tween(400), label = "colorBebida"
    )
    Canvas(modifier) {
        enViewBox(VB_ANCHO, VB_ALTO) {
            // Pajita primero: el líquido la tapa y solo asoma por arriba.
            drawLine(COLOR_PAJITA, Offset(56f, 70f), Offset(72f, 6f), strokeWidth = 5f, cap = StrokeCap.Round)
            when (tipo) {
                TipoBebida.BATIDO -> {
                    drawPath(VASO_LIQUIDO, color)
                    // Cubitos: cuadrados redondeados blancos semitransparentes y girados.
                    if (conHielo) cubitos()
                    // Nata montada: tres círculos blancos solapados + cereza.
                    drawCircle(Color.White, 10f, Offset(36f, 46f))
                    drawCircle(Color.White, 10f, Offset(64f, 46f))
                    drawCircle(Color.White, 12f, Offset(50f, 40f))
                    drawCircle(Color(0xFFD32F2F), 4.5f, Offset(52f, 26f))
                }
                TipoBebida.GRANIZADO -> {
                    // Algo transparente para que parezca hielo, con cristalitos blancos.
                    drawPath(VASO_LIQUIDO, color, alpha = 0.85f)
                    CRISTALES_HIELO.forEach { drawRect(Color.White, it, Size(4f, 4f), alpha = 0.7f) }
                }
            }
            // Vaso encima de todo: contorno + reflejo.
            drawPath(VASO, Color.Gray, style = Stroke(2f))
            drawLine(Color.White, Offset(31f, 40f), Offset(37f, 136f), strokeWidth = 3f, alpha = 0.6f, cap = StrokeCap.Round)
        }
    }
}

/** Muestra de un topping sobre una bola neutra (tarjetas del paso Toppings). Lienzo 50 x 60. */
@Composable
fun ToppingDibujo(topping: Topping, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        enViewBox(50f, 60f) {
            dibujarBola(Offset(25f, 39f), COLOR_BOLA_MUESTRA, toppings = listOf(topping), esLaDeArriba = true)
        }
    }
}

/**
 * Dibuja cualquier producto del pedido. when EXHAUSTIVO sobre la sealed class (sin else):
 * si se añade un subtipo de Producto, esto no compila hasta darle su dibujo.
 * @param producto null = aún no se ha elegido nada -> cono "fantasma" con una bola gris.
 */
@Composable
fun DibujoProducto(producto: Producto?, modifier: Modifier = Modifier) {
    when (producto) {
        null -> HeladoDibujo(null, listOf(COLOR_SIN_SABOR), modifier)
        // Smart cast: dentro de cada rama, producto ya es de ese subtipo.
        is Helado -> HeladoDibujo(producto, modifier)
        is CrepeSalada -> HeladoDibujo(Recipiente.CREPE, emptyList(), modifier, rellenos = producto.rellenos)
        is Bebida -> BebidaDibujo(
            producto.tipo,
            producto.sabor?.let { Color(it.color) },
            modifier,
            conHielo = producto.conHielo
        )
        is Cafe -> CafeDibujo(producto, modifier)
    }
}

/** Bola suelta (tarjetas de sabor, paso de bolas). Lienzo de 44 x 44 en vez de 100 x 150. */
@Composable
fun BolaHelado(color: Color, tam: Dp = 48.dp) {
    val animado by animateColorAsState(color, label = "bolaSuelta")
    Canvas(Modifier.size(tam)) {
        enViewBox(44f, 44f) { dibujarBola(Offset(22f, 21f), animado) }
    }
}

/**
 * Panel "Tu pedido": el producto que se está montando, en grande y en vivo,
 * y debajo miniaturas de lo que ya está en el carrito.
 * Como lee el estado, cada clic en un sabor/topping/recipiente lo redibuja.
 * @param producto null = aún no se ha elegido nada.
 */
@Composable
fun PanelPedido(producto: Producto?, carrito: List<Producto>, modifier: Modifier = Modifier) {
    Card(modifier.padding(12.dp)) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Tu pedido", style = MaterialTheme.typography.titleMedium)
            DibujoProducto(
                producto,
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
            if (carrito.isNotEmpty()) {
                Text("Ya en tu pedido (" + carrito.size + ")", style = MaterialTheme.typography.labelLarge)
                // horizontalScroll: con muchos productos la tira se desliza en vez de cortarse.
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    carrito.forEach { DibujoProducto(it, Modifier.size(width = 34.dp, height = 51.dp)) }
                }
            }
        }
    }
}
