package dam2.mmo.app.ui

import androidx.lifecycle.ViewModel
import dam2.mmo.app.model.Bebida
import dam2.mmo.app.model.Cafe
import dam2.mmo.app.model.Catalogo
import dam2.mmo.app.model.CrepeSalada
import dam2.mmo.app.model.EstiloCrepe
import dam2.mmo.app.model.Helado
import dam2.mmo.app.model.Producto
import dam2.mmo.app.model.Recipiente
import dam2.mmo.app.model.Relleno
import dam2.mmo.app.model.Sabor
import dam2.mmo.app.model.SaborBebida
import dam2.mmo.app.model.TipoBebida
import dam2.mmo.app.model.Topping
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Todas las pantallas posibles. El ORDEN real lo decide [HeladoUiState.ruta],
 * porque cada tipo de producto pasa por pantallas distintas.
 */
enum class Paso(val titulo: String) {
    PRODUCTO("¿Qué te apetece?"),
    ESTILO_CREPE("¿Cómo quieres tu crepe?"),
    RELLENO("Elige el relleno"),
    BOLAS("¿Cuántas bolas?"),
    SABORES("Elige tus sabores"),
    TOPPINGS("Añade toppings"),
    SABOR_BEBIDA("Personaliza tu bebida"),
    CARRITO("Tu pedido"),
    CONFIRMADO("¡Gracias!")
}

/**
 * TODO lo que la pantalla necesita para dibujarse, en un solo objeto inmutable.
 * Las propiedades calculadas viven aquí y no en la vista: la vista solo "pinta".
 */
data class HeladoUiState(
    val paso: Paso = Paso.PRODUCTO,
    val producto: Producto? = null,              // el que se está montando; null = aún nada
    val carrito: List<Producto> = emptyList(),   // los ya terminados
    val numeroPedido: Int = 0                    // último número de pedido pagado
) {
    /**
     * Secuencia de pasos según el TIPO de producto. when exhaustivo sobre la sealed class:
     * si mañana se añade un subtipo de Producto, esto no compila hasta darle su ruta.
     * "val p = producto" -> copia local para que el smart cast (p.recipiente) sea seguro.
     */
    val ruta: List<Paso>
        get() = when (val p = producto) {
            null -> RUTA_HELADO   // nada elegido aún: solo afecta al "Paso X de N"
            is Helado -> if (p.recipiente == Recipiente.CREPE) RUTA_CREPE_DULCE else RUTA_HELADO
            is CrepeSalada -> RUTA_CREPE_SALADA
            is Bebida -> RUTA_BEBIDA
            is Cafe -> RUTA_CAFE
        }

    /** Paso al que lleva "Siguiente" (null si no hay). La vista lo usa para el texto del botón. */
    val siguientePaso: Paso?
        get() = ruta.getOrNull(ruta.indexOf(paso) + 1)

    /** Lo ya añadido + lo que se está montando. Gracias a la sealed class, cada uno sabe su precio. */
    val totalCent: Int
        get() = carrito.sumOf { it.precioCent } + (producto?.precioCent ?: 0)

    /** true en los pasos donde se está montando un producto (se enseña el panel en vivo). */
    val montando: Boolean
        get() = paso != Paso.CARRITO && paso != Paso.CONFIRMADO

    /** El botón "Siguiente" solo se activa si el paso actual está completo. */
    val puedeAvanzar: Boolean
        get() {
            val p = producto
            // "p is Helado && p.sabores..." -> tras el is, smart cast dentro del mismo &&.
            return when (paso) {
                Paso.PRODUCTO -> p != null
                Paso.ESTILO_CREPE -> p is Helado || p is CrepeSalada   // "Dulce" sale ya marcada
                Paso.BOLAS, Paso.TOPPINGS -> true                       // mínimo 1 bola; toppings opcionales
                Paso.SABORES -> p is Helado && p.sabores.isNotEmpty()
                Paso.RELLENO -> p is CrepeSalada && p.rellenos.isNotEmpty()
                // Hay sabor, o ese tipo no tiene sabores en el catálogo (no bloquear).
                Paso.SABOR_BEBIDA -> p is Bebida && (p.sabor != null || Catalogo.saboresBebida(p.tipo).isEmpty())
                Paso.CARRITO -> carrito.isNotEmpty()                    // no se paga un pedido vacío
                Paso.CONFIRMADO -> false
            }
        }

    /**
     * PRODUCTO: solo si ya hay algo en el carrito (para volver a él).
     * CARRITO: no; para corregir se quita el producto y se añade otro.
     */
    val puedeRetroceder: Boolean
        get() = when (paso) {
            Paso.PRODUCTO -> carrito.isNotEmpty()
            Paso.CARRITO, Paso.CONFIRMADO -> false
            else -> true
        }

    // companion object: las rutas son constantes, no hace falta una por cada estado.
    private companion object {
        val RUTA_HELADO = listOf(
            Paso.PRODUCTO, Paso.BOLAS, Paso.SABORES, Paso.TOPPINGS, Paso.CARRITO, Paso.CONFIRMADO
        )
        val RUTA_CREPE_DULCE = listOf(
            Paso.PRODUCTO, Paso.ESTILO_CREPE, Paso.BOLAS, Paso.SABORES, Paso.TOPPINGS,
            Paso.CARRITO, Paso.CONFIRMADO
        )
        val RUTA_CREPE_SALADA = listOf(
            Paso.PRODUCTO, Paso.ESTILO_CREPE, Paso.RELLENO, Paso.CARRITO, Paso.CONFIRMADO
        )
        val RUTA_BEBIDA = listOf(
            Paso.PRODUCTO, Paso.SABOR_BEBIDA, Paso.CARRITO, Paso.CONFIRMADO
        )
        // El café no tiene opciones: de la primera pantalla va directo al carrito.
        val RUTA_CAFE = listOf(Paso.PRODUCTO, Paso.CARRITO, Paso.CONFIRMADO)
    }
}

/**
 * ViewModel: guarda el estado y contiene TODA la lógica.
 * Sobrevive a la rotación de pantalla, así que el cliente no pierde el pedido.
 *
 * Todas las acciones usan update { copy(...) } SIN efectos secundarios dentro:
 * update puede repetir la lambda si otro hilo cambió el estado a la vez, y un
 * contador++ dentro se sumaría dos veces. Por eso el nº de pedido vive en el estado.
 */
class HeladoViewModel : ViewModel() {

    // Patrón "backing property": el MutableStateFlow es privado (solo el VM escribe)
    // y hacia fuera se expone de solo lectura con asStateFlow().
    private val _uiState = MutableStateFlow(HeladoUiState())
    val uiState: StateFlow<HeladoUiState> = _uiState.asStateFlow()

    /**
     * Cambia el producto actual SOLO si es del subtipo T (Helado, Bebida, CrepeSalada).
     * - inline + reified: así dentro se puede preguntar "p is T". Sin reified no se podría,
     *   porque los tipos genéricos se borran al compilar (type erasure).
     * - Si el producto no es T (no debería pasar: la ruta lo impide), el estado no cambia.
     * Evita repetir el mismo "if (p is X) ... else s" en cada acción.
     */
    private inline fun <reified T : Producto> actualizar(cambio: (T) -> T) =
        _uiState.update { s ->
            val p = s.producto
            if (p is T) s.copy(producto = cambio(p)) else s
        }

    // --------------------------------------------------------
    //  Primera pantalla: helado/crepe, bebida o café
    // --------------------------------------------------------

    fun elegirRecipiente(recipiente: Recipiente) = _uiState.update { s ->
        val actual = s.producto
        // Tipo explícito ": Producto" para que las ramas (Helado, CrepeSalada) encajen.
        val nuevo: Producto = when {
            // Vuelve a pulsar "Crepe" teniendo una crepe salada: se conserva tal cual.
            actual is CrepeSalada && recipiente == Recipiente.CREPE -> actual
            // Ya era un helado: cambia el recipiente conservando lo que sigue siendo válido.
            actual is Helado -> {
                val bolas = actual.bolas.coerceAtMost(recipiente.maxBolas)
                actual.copy(
                    recipiente = recipiente,
                    bolas = bolas,
                    sabores = actual.sabores.take(bolas),
                    // Solo los toppings que existen en la carta del nuevo recipiente
                    // (las crepes tienen su propia carta).
                    toppings = actual.toppings.filter { it in Catalogo.toppingsPara(recipiente) }
                )
            }
            // Venía de nada, de una bebida o de un café: helado nuevo.
            // Una crepe empieza como DULCE (Helado con CREPE); en el paso siguiente puede ser salada.
            else -> Helado(recipiente)
        }
        s.copy(producto = nuevo)
    }

    fun elegirBebida(tipo: TipoBebida) = _uiState.update { s ->
        val actual = s.producto
        // Mismo tipo: se conserva (sabor, hielo). Si no: bebida nueva, sin arrastrar nada.
        if (actual is Bebida && actual.tipo == tipo) s else s.copy(producto = Bebida(tipo))
    }

    /** El café del catálogo ES el producto (Cafe hereda de Producto): se guarda tal cual. */
    fun elegirCafe(cafe: Cafe) = _uiState.update { s ->
        s.copy(producto = cafe)
    }

    // --------------------------------------------------------
    //  Crepe
    // --------------------------------------------------------

    /**
     * Dulce = Helado con CREPE; salada = CrepeSalada. Cambiar de estilo es cambiar
     * de SUBTIPO: no quedan campos de uno "colgando" en el otro.
     */
    fun elegirEstiloCrepe(estilo: EstiloCrepe) = _uiState.update { s ->
        val actual = s.producto
        val nuevo: Producto = when (estilo) {
            EstiloCrepe.DULCE ->
                if (actual is Helado && actual.recipiente == Recipiente.CREPE) actual else Helado(Recipiente.CREPE)
            EstiloCrepe.SALADA ->
                if (actual is CrepeSalada) actual else CrepeSalada()
        }
        s.copy(producto = nuevo)
    }

    /** Toggle: jamón, queso o los dos. */
    fun alternarRelleno(relleno: Relleno) = actualizar<CrepeSalada> { c ->
        c.copy(rellenos = if (relleno in c.rellenos) c.rellenos - relleno else c.rellenos + relleno)
    }

    // --------------------------------------------------------
    //  Helado (y crepe dulce)
    // --------------------------------------------------------

    /** delta = +1 o -1 desde los botones. coerceIn evita bajar de 1 o pasar del máximo. */
    fun cambiarBolas(delta: Int) = actualizar<Helado> { h ->
        val bolas = (h.bolas + delta).coerceIn(1, h.recipiente.maxBolas)
        // Si quita una bola, sobra un sabor: quitamos el último elegido.
        h.copy(bolas = bolas, sabores = h.sabores.take(bolas))
    }

    /** Pulsar un sabor lo marca; pulsarlo otra vez lo desmarca (toggle). */
    fun alternarSabor(sabor: Sabor) = actualizar<Helado> { h ->
        val nuevos = when {
            sabor in h.sabores -> h.sabores - sabor
            h.sabores.size < h.bolas -> h.sabores + sabor
            else -> h.sabores  // ya hay un sabor por bola: ignoramos (la vista lo muestra desactivado)
        }
        h.copy(sabores = nuevos)
    }

    /** Igual que los sabores pero con el límite fijo del catálogo. */
    fun alternarTopping(topping: Topping) = actualizar<Helado> { h ->
        val nuevos = when {
            topping in h.toppings -> h.toppings - topping
            h.toppings.size < Catalogo.MAX_TOPPINGS -> h.toppings + topping
            else -> h.toppings
        }
        h.copy(toppings = nuevos)
    }

    // --------------------------------------------------------
    //  Bebida
    // --------------------------------------------------------

    /** Solo un sabor por bebida: elegir otro sustituye al anterior (radio, no checkbox). */
    fun elegirSaborBebida(sabor: SaborBebida) = actualizar<Bebida> { it.copy(sabor = sabor) }

    /** Con / sin hielo. Si el tipo no lo pregunta (granizado), no cambia nada. */
    fun cambiarHielo(conHielo: Boolean) = actualizar<Bebida> { b ->
        if (b.tipo.preguntaHielo) b.copy(conHielo = conHielo) else b
    }

    // --------------------------------------------------------
    //  Carrito
    // --------------------------------------------------------

    /** Desde el carrito: empezar otro producto desde la primera pantalla. */
    fun anadirOtro() = _uiState.update { s ->
        s.copy(paso = Paso.PRODUCTO, producto = null)
    }

    /**
     * Quita por POSICIÓN y no por igualdad: dos helados idénticos son "iguales"
     * para la data class, y carrito - producto quitaría siempre el primero.
     */
    fun quitarDelCarrito(indice: Int) = _uiState.update { s ->
        s.copy(carrito = s.carrito.filterIndexed { i, _ -> i != indice })
    }

    // --------------------------------------------------------
    //  Navegación
    // --------------------------------------------------------

    fun siguiente() = _uiState.update { s ->
        // Doble comprobación: la vista ya desactiva el botón, pero el VM no se fía
        // de la vista (la regla vive en un único sitio).
        if (!s.puedeAvanzar) return@update s

        when (val siguiente = s.siguientePaso) {
            null -> s
            // Último paso del producto -> se mete en el carrito y se deja el borrador vacío.
            Paso.CARRITO -> {
                val p = s.producto ?: return@update s
                s.copy(paso = Paso.CARRITO, carrito = s.carrito + p, producto = null)
            }
            // "Pagar": aquí iría la llamada al TPV / guardar en BD.
            Paso.CONFIRMADO -> s.copy(paso = Paso.CONFIRMADO, numeroPedido = s.numeroPedido + 1)
            else -> s.copy(paso = siguiente)
        }
    }

    fun atras() = _uiState.update { s ->
        if (!s.puedeRetroceder) return@update s
        if (s.paso == Paso.PRODUCTO) {
            // Desde la primera pantalla con algo en el carrito: volver a él descartando el borrador.
            s.copy(paso = Paso.CARRITO, producto = null)
        } else {
            val anterior = s.ruta.getOrNull(s.ruta.indexOf(s.paso) - 1) ?: Paso.PRODUCTO
            s.copy(paso = anterior)
        }
    }

    /** Deja la pantalla lista para el siguiente cliente, conservando la numeración. */
    fun nuevoPedido() = _uiState.update { s ->
        HeladoUiState(numeroPedido = s.numeroPedido)
    }
}
