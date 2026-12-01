package dam2.mmo.app.model

/**
 * Catálogo fijo de la tienda. Es un `object` (singleton): solo hay una carta
 * y no tiene estado que cambie, así que no hace falta instanciarlo.
 * Si algún día viniera de una API o de Room, solo cambiaría este archivo
 * (haría de "repositorio") y el ViewModel seguiría igual.
 *
 * Los precios de toppings, rellenos y cafés son orientativos: cámbialos aquí y el resto se adapta.
 */
object Catalogo {

    /** Máximo de toppings por helado o crepe (regla de negocio de la tienda). */
    const val MAX_TOPPINGS = 3

    // El color de cada sabor es el que se usa para pintar la bola y el líquido de la bebida.
    val sabores: List<Sabor> = listOf(
        Sabor("fresa", "Fresa", 0xFFF48FB1),
        Sabor("nata", "Nata", 0xFFFFFDF5),
        Sabor("vainilla", "Vainilla", 0xFFF3E5AB),
        Sabor("chocolate", "Chocolate", 0xFF6B3E26),
        Sabor("caramelo", "Caramelo", 0xFFC68E3F),
        Sabor("leche_merengada", "Leche merengada", 0xFFF5EBDC),
        Sabor("cereza", "Cereza", 0xFFC2185B),
        Sabor("turron", "Turrón", 0xFFD7B98E),
        Sabor("limon", "Limón", 0xFFFFF176),
        Sabor("sandia", "Sandía", 0xFFFF6F61),
        Sabor("pistacho", "Pistacho", 0xFF93C572),
        Sabor("mango", "Mango", 0xFFFFB347)
    )

    // decoracion = forma del dibujo; color = color de esa forma (ver Decoracion en Modelo.kt).
    val toppings: List<Topping> = listOf(
        Topping("galletas", "Galletas", Decoracion.TROZOS, 0xFFD9A066, 60),
        Topping("kitkat", "Kit Kat", Decoracion.BARRITA, 0xFF8D5524, 80),
        Topping("oreo", "Oreo", Decoracion.GALLETA, 0xFF2B2B2B, 80),
        Topping("chips_ahoy", "Chips Ahoy", Decoracion.GALLETA, 0xFFD9A066, 80),
        Topping("pistacho", "Pistacho", Decoracion.TROZOS, 0xFF8BC34A, 70),
        Topping("fresa", "Fresa", Decoracion.FRUTA, 0xFFE53935, 60),
        Topping("sirope_negro", "Sirope chocolate negro", Decoracion.SIROPE, 0xFF3E2723, 50),
        Topping("sirope_blanco", "Sirope chocolate blanco", Decoracion.SIROPE, 0xFFFFF8E1, 50),
        Topping("sirope_leche", "Sirope chocolate con leche", Decoracion.SIROPE, 0xFF7B4A2E, 50),
        Topping("caramelo", "Caramelo", Decoracion.SIROPE, 0xFFD4892B, 50),
        Topping("virutas", "Virutas de colores", Decoracion.VIRUTAS, 0xFFFFFFFF, 40),
        Topping("lacasitos", "Lacasitos", Decoracion.CONFITES, 0xFFFFFFFF, 70)
    )

    // Carta propia de las crepes dulces. Ids con prefijo "crepe_" para no confundirlos
    // con los del helado (la data class compara por todos los campos).
    val toppingsCrepe: List<Topping> = listOf(
        Topping("crepe_fresa", "Fresa", Decoracion.FRUTA, 0xFFE53935, 60),
        Topping("crepe_platano", "Plátano", Decoracion.RODAJAS, 0xFFFFF59D, 50),
        Topping("crepe_kiwi", "Kiwi", Decoracion.RODAJAS, 0xFF8BC34A, 60),
        Topping("crepe_nata", "Nata", Decoracion.NATA, 0xFFFFFFFF, 50),
        Topping("crepe_caramelo", "Caramelo", Decoracion.SIROPE, 0xFFD4892B, 50),
        Topping("crepe_choco_blanco", "Chocolate blanco", Decoracion.SIROPE, 0xFFFFF8E1, 50),
        Topping("crepe_choco_negro", "Chocolate negro", Decoracion.SIROPE, 0xFF3E2723, 50),
        Topping("crepe_choco_leche", "Chocolate con leche", Decoracion.SIROPE, 0xFF7B4A2E, 50),
        Topping("crepe_sirope_fresa", "Sirope de fresa", Decoracion.SIROPE, 0xFFD81B60, 50),
        Topping("crepe_dulce_leche", "Dulce de leche", Decoracion.SIROPE, 0xFFB5651D, 60),
        Topping("crepe_miel", "Miel", Decoracion.SIROPE, 0xFFFFB300, 40)
    )

    /** Carta de toppings según el recipiente: la crepe tiene la suya. */
    fun toppingsPara(recipiente: Recipiente?): List<Topping> =
        if (recipiente == Recipiente.CREPE) toppingsCrepe else toppings

    /** Rellenos de la crepe salada. */
    val rellenos: List<Relleno> = listOf(
        Relleno("jamon", "Jamón", FormaRelleno.LONCHA, 0xFFF4A6A6, 100),
        Relleno("queso", "Queso", FormaRelleno.CUNA, 0xFFFFD54F, 80)
    )

    // ---------------- Bebidas ----------------
    // Batidos: los sabores del helado MENOS el pistacho.
    // Se calcula a partir de [sabores] para no repetir la lista: si se añade un sabor
    // de helado, aparece también en los batidos. map lo convierte a SaborBebida.
    val saboresBatido: List<SaborBebida> = sabores
        .filter { it.id != "pistacho" }
        .map { SaborBebida(it.id, it.nombre, it.color) }

    // Granizados: carta propia y cerrada (no sale de los helados).
    val saboresGranizado: List<SaborBebida> = listOf(
        SaborBebida("frutos_rojos", "Frutos rojos", 0xFFB0204A),
        SaborBebida("limon", "Limón", 0xFFFFF176),
        SaborBebida("sandia", "Sandía", 0xFFFF6F61),
        SaborBebida("pina", "Piña", 0xFFFFCA28),
        SaborBebida("mojito", "Mojito", 0xFFC5E1A5),
        SaborBebida("fresa", "Fresa", 0xFFE57373)
    )

    /** Devuelve los sabores de un tipo. when exhaustivo: un TipoBebida nuevo obliga a tratarlo aquí. */
    fun saboresBebida(tipo: TipoBebida): List<SaborBebida> = when (tipo) {
        TipoBebida.BATIDO -> saboresBatido
        TipoBebida.GRANIZADO -> saboresGranizado
    }

    // ---------------- Cafés ----------------
    val cafes: List<Cafe> = listOf(
        Cafe("solo", "Café solo", 0xFF3E2723, AdornoCafe.NINGUNO, 120),
        Cafe("cortado", "Cortado", 0xFF6D4C41, AdornoCafe.NINGUNO, 130),
        Cafe("con_leche", "Café con leche", 0xFFA1887F, AdornoCafe.NINGUNO, 150),
        Cafe("cappuccino", "Cappuccino", 0xFF8D6E63, AdornoCafe.ESPUMA, 220),
        Cafe("bombon", "Café bombón", 0xFF4E342E, AdornoCafe.CAPAS, 170),
        Cafe("vienes", "Café vienés", 0xFF5D4037, AdornoCafe.NATA, 230),
        Cafe("irlandes", "Café irlandés", 0xFF4E342E, AdornoCafe.NATA, 450),
        Cafe("baileys", "Café con Baileys", 0xFFB08968, AdornoCafe.NATA, 420),
        Cafe("con_hielo", "Café con hielo", 0xFF4E342E, AdornoCafe.HIELO, 160),
        Cafe("con_helado", "Café con helado de vainilla", 0xFF4E342E, AdornoCafe.BOLA_VAINILLA, 300),
        Cafe("carajillo", "Carajillo", 0xFF5D4037, AdornoCafe.NINGUNO, 220)
    )
}
