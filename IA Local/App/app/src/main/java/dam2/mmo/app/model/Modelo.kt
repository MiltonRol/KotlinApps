package dam2.mmo.app.model

// ============================================================
//  MODELO: datos puros de la heladería.
//  No importa nada de Android ni de Compose -> se puede testear
//  con JUnit normal y reutilizar si mañana cambia la UI.
// ============================================================

/**
 * Tipos de recipiente. Es un enum porque son un conjunto CERRADO y fijo:
 * el when sobre un enum es exhaustivo y el compilador avisa si falta uno.
 *
 * @param precioCent suplemento del recipiente en CÉNTIMOS (ver nota en [Producto]).
 * @param maxBolas   cuántas bolas caben: un crepe o un gofre no aguantan 3 bolas.
 *
 * El dibujo de cada recipiente NO está aquí (sería acoplar el modelo a la UI):
 * vive en ui/screens/Dibujos.kt y se elige con un when sobre este enum.
 */
enum class Recipiente(
    val nombre: String,
    val precioCent: Int,
    val maxBolas: Int
) {
    CONO("Cono", 50, 3),
    TARRINA("Tarrina", 0, 3),
    CREPE("Crepe", 150, 2),
    GOFRE("Gofre", 200, 2)
}

/**
 * Un sabor de helado.
 * @param color ARGB como Long (0xFFRRGGBB). Se guarda como Long y NO como
 *              androidx.compose.ui.graphics.Color para que el modelo no dependa de Compose;
 *              la vista lo convierte con Color(sabor.color).
 */
data class Sabor(val id: String, val nombre: String, val color: Long)

/**
 * Cómo se dibuja un topping encima de la bola. El ORDEN importa: se pintan en este
 * orden, así los siropes quedan debajo y las piezas grandes (barrita, galleta) encima.
 */
enum class Decoracion {
    SIROPE,    // capa que gotea (el 2.º y 3.º sirope van como hilo en zigzag)
    NATA,      // copete de nata montada, solo en la bola de arriba
    VIRUTAS,   // palitos de colores
    CONFITES,  // bolitas de colores (Lacasitos)
    TROZOS,    // trocitos del color del topping (galleta, pistacho)
    FRUTA,     // mitades de fresa
    RODAJAS,   // rodajas de fruta con pepitas (plátano, kiwi)
    BARRITA,   // barrita clavada (Kit Kat), solo en la bola de arriba
    GALLETA    // galleta entera clavada (Oreo, Chips Ahoy), solo en la bola de arriba
}

/**
 * Un topping (extra) con su precio en céntimos.
 * @param decoracion forma con la que se dibuja sobre la bola.
 * @param color      color principal (Long ARGB). Se ignora en VIRUTAS, CONFITES y NATA.
 */
data class Topping(
    val id: String,
    val nombre: String,
    val decoracion: Decoracion,
    val color: Long,
    val precioCent: Int
)

/**
 * Opciones de la pantalla "¿Cómo quieres tu crepe?".
 * NO se guarda en el producto: lo dice su TIPO (Helado con CREPE = dulce, CrepeSalada = salada).
 */
enum class EstiloCrepe(val nombre: String, val descripcion: String) {
    DULCE("Dulce", "Con helado y toppings"),
    SALADA("Salada", "Sin helado: jamón y/o queso")
}

/** Forma del relleno salado al dibujarlo asomando por la crepe. */
enum class FormaRelleno { LONCHA, CUNA }

/** Relleno de la crepe salada (jamón, queso). */
data class Relleno(
    val id: String,
    val nombre: String,
    val forma: FormaRelleno,
    val color: Long,
    val precioCent: Int
)

/**
 * Tipos de bebida.
 * @param colorPorDefecto color del líquido mientras no hay sabor elegido.
 * @param preguntaHielo   si se ofrece "con / sin hielo". El granizado ya ES hielo:
 *        no tiene sentido preguntarlo. Va en el enum y no en un if de la vista
 *        para que la regla esté en un único sitio.
 */
enum class TipoBebida(
    val nombre: String,
    val precioCent: Int,
    val colorPorDefecto: Long,
    val preguntaHielo: Boolean
) {
    BATIDO("Batido", 300, 0xFFF8E1C8, preguntaHielo = true),         // crema
    GRANIZADO("Granizado", 250, 0xFFB3E5FC, preguntaHielo = false)   // hielo azulado
}

/** Sabor de una bebida. Clase aparte de [Sabor] porque no tienen por qué coincidir. */
data class SaborBebida(val id: String, val nombre: String, val color: Long)

/** Lo que lleva el café por encima o cómo se sirve: decide el dibujo. */
enum class AdornoCafe {
    NINGUNO,        // taza con vapor
    ESPUMA,         // espuma de leche (cappuccino)
    NATA,           // copete de nata (vienés, irlandés...)
    CAPAS,          // vasito con leche condensada abajo (bombón)
    HIELO,          // vaso alto con cubitos
    BOLA_VAINILLA   // bola de helado encima
}

// ============================================================
//  PRODUCTOS (sealed class)
// ============================================================

/**
 * Un producto del pedido. Es una SEALED CLASS: sus únicos subtipos posibles son los de
 * este archivo (Helado, CrepeSalada, Bebida, Cafe) y el compilador lo sabe. Ventajas:
 *  - Cada subtipo lleva SOLO sus campos: una bebida no tiene "bolas", un café no tiene "hielo".
 *    Antes había una sola clase con todo opcional y era posible un "helado con hielo".
 *  - when (producto) { is Helado -> ...; is Bebida -> ... } es EXHAUSTIVO sin else:
 *    si se añade un subtipo nuevo, no compila hasta tratarlo en todos los when.
 *  - Dentro de "is Helado ->" hay smart cast: se usa producto.bolas sin convertir nada.
 * (Con sealed interface funcionaría igual; la diferencia es que una interfaz permite
 *  que un subtipo herede además de otra clase, cosa que aquí no hace falta.)
 *
 * Todos los subtipos son data class INMUTABLES: se cambian con copy(...), así StateFlow
 * detecta un objeto nuevo y Compose recompone.
 *
 * Los precios van en CÉNTIMOS (Int) y no en Double porque 0.1 + 0.2 != 0.3 en coma flotante;
 * con dinero eso acaba dando totales como 4,4999999 €.
 */
sealed class Producto {
    /** Cada subtipo calcula su precio a su manera (abstract = obligatorio sobrescribirlo). */
    abstract val precioCent: Int
}

/**
 * Helado en cono, tarrina o gofre... o CREPE DULCE (un helado servido en crepe:
 * mismos campos y mismos pasos, solo cambia el recipiente y la carta de toppings).
 * @param sabores como máximo tantos como bolas (lo controla el ViewModel).
 */
data class Helado(
    val recipiente: Recipiente,
    val bolas: Int = 1,
    val sabores: List<Sabor> = emptyList(),
    val toppings: List<Topping> = emptyList()
) : Producto() {
    // get() = calculado al vuelo: nunca puede quedar desincronizado con los campos.
    override val precioCent: Int
        get() = recipiente.precioCent + bolas * PRECIO_BOLA_CENT + toppings.sumOf { it.precioCent }

    companion object {
        /** Precio de cada bola (1,50 €), igual para todos los sabores. */
        const val PRECIO_BOLA_CENT = 150
    }
}

/** Crepe SALADA: sin helado, con jamón y/o queso. Se cobra la crepe + cada relleno. */
data class CrepeSalada(val rellenos: List<Relleno> = emptyList()) : Producto() {
    override val precioCent: Int
        get() = Recipiente.CREPE.precioCent + rellenos.sumOf { it.precioCent }
}

/**
 * Batido o granizado.
 * @param sabor    null mientras no se ha elegido.
 * @param conHielo solo tiene sentido si tipo.preguntaHielo (el ViewModel lo respeta).
 */
data class Bebida(
    val tipo: TipoBebida,
    val sabor: SaborBebida? = null,
    val conHielo: Boolean = false
) : Producto() {
    override val precioCent: Int
        get() = tipo.precioCent
}

/**
 * Un café de la carta. No tiene opciones, así que la propia entrada del catálogo
 * ES el producto: hereda de Producto y el precio es directamente un campo
 * (override val en el constructor en vez de un get() calculado).
 */
data class Cafe(
    val id: String,
    val nombre: String,
    val colorLiquido: Long,
    val adorno: AdornoCafe,
    override val precioCent: Int
) : Producto()

/** Pasa céntimos a texto "3,50 €". %02d rellena con cero: 5 céntimos -> "0,05 €". */
fun formatearPrecio(cent: Int): String = "%d,%02d €".format(cent / 100, cent % 100)
