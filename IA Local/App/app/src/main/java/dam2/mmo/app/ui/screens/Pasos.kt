package dam2.mmo.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import dam2.mmo.app.model.formatearPrecio
import dam2.mmo.app.ui.theme.AppTheme

// Todas las pantallas de paso son STATELESS: reciben datos + lambdas.
// Ventaja: se pueden previsualizar con @Preview sin crear un ViewModel.
// Cada paso recibe el SUBTIPO de Producto que necesita (Helado, Bebida...):
// así solo ve los campos que le tocan y no tiene que comprobar nada.

// GridCells.Adaptive(160.dp) mete tantas columnas como quepan de 160 dp:
// 2 en un móvil, 4-5 en una tablet de quiosco, sin escribir código distinto.
private val celdaMin = 160.dp
private val espacio = 12.dp

/** Título que ocupa toda la fila de una rejilla (para separar secciones). */
@Composable
private fun TituloSeccion(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp)
    )
}

/**
 * Paso 1: el cliente elige QUÉ quiere: helado/crepe (eligiendo recipiente), bebida o café.
 * Una sola LazyVerticalGrid con tres secciones; los títulos usan GridItemSpan(maxLineSpan)
 * para ocupar la fila entera (meter dos grids lazy en un Column con scroll daría error).
 * @param producto el elegido hasta ahora (null = nada).
 */
@Composable
fun PasoProducto(
    producto: Producto?,
    onElegirRecipiente: (Recipiente) -> Unit,
    onElegirBebida: (TipoBebida) -> Unit,
    onElegirCafe: (Cafe) -> Unit
) {
    // Qué tarjeta marcar. when sobre la sealed class con smart cast:
    // dentro de "is Helado ->" Kotlin ya sabe que producto es un Helado.
    val recipienteMarcado = when (producto) {
        is Helado -> producto.recipiente
        is CrepeSalada -> Recipiente.CREPE   // la crepe salada también sale de la tarjeta "Crepe"
        else -> null
    }
    // as? = "conviértelo si se puede; si no, null".
    val bebidaMarcada = (producto as? Bebida)?.tipo

    LazyVerticalGrid(
        columns = GridCells.Adaptive(celdaMin),
        contentPadding = PaddingValues(espacio),
        horizontalArrangement = Arrangement.spacedBy(espacio),
        verticalArrangement = Arrangement.spacedBy(espacio)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { TituloSeccion("Helados") }
        // Recipiente.entries = todos los valores del enum, en orden de declaración.
        items(Recipiente.entries) { r ->
            TarjetaOpcion(
                titulo = r.nombre,
                // "desde" = recipiente + 1 bola, lo mínimo que cuesta un helado.
                subtitulo = "desde " + formatearPrecio(r.precioCent + Helado.PRECIO_BOLA_CENT),
                seleccionada = r == recipienteMarcado,
                onClick = { onElegirRecipiente(r) }
                // Solo el recipiente (lista de colores vacía = sin bolas).
            ) { HeladoDibujo(r, emptyList(), Modifier.size(width = 80.dp, height = 110.dp)) }
        }

        item(span = { GridItemSpan(maxLineSpan) }) { TituloSeccion("Bebidas") }
        items(TipoBebida.entries) { tipo ->
            TarjetaOpcion(
                titulo = tipo.nombre,
                subtitulo = formatearPrecio(tipo.precioCent),
                seleccionada = tipo == bebidaMarcada,
                onClick = { onElegirBebida(tipo) }
            ) { BebidaDibujo(tipo, null, Modifier.size(width = 80.dp, height = 110.dp)) }
        }

        item(span = { GridItemSpan(maxLineSpan) }) { TituloSeccion("Cafés") }
        items(Catalogo.cafes, key = { it.id }) { cafe ->
            TarjetaOpcion(
                titulo = cafe.nombre,
                subtitulo = formatearPrecio(cafe.precioCent),
                // El café del catálogo ES el producto: basta con compararlos.
                seleccionada = cafe == producto,
                onClick = { onElegirCafe(cafe) }
            ) { CafeDibujo(cafe, Modifier.size(width = 80.dp, height = 110.dp)) }
        }
    }
}

/**
 * Paso 2 (crepe): dulce con helado o salada sin helado.
 * El estilo no se guarda en ningún campo: lo dice el TIPO del producto
 * (Helado con CREPE = dulce, CrepeSalada = salada).
 */
@Composable
fun PasoEstiloCrepe(producto: Producto?, onElegir: (EstiloCrepe) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(celdaMin),
        contentPadding = PaddingValues(espacio),
        horizontalArrangement = Arrangement.spacedBy(espacio),
        verticalArrangement = Arrangement.spacedBy(espacio)
    ) {
        items(EstiloCrepe.entries) { estilo ->
            TarjetaOpcion(
                titulo = estilo.nombre,
                subtitulo = estilo.descripcion,
                seleccionada = when (estilo) {
                    EstiloCrepe.DULCE -> producto is Helado
                    EstiloCrepe.SALADA -> producto is CrepeSalada
                },
                onClick = { onElegir(estilo) }
            ) {
                val tam = Modifier.size(width = 80.dp, height = 110.dp)
                when (estilo) {
                    EstiloCrepe.DULCE -> HeladoDibujo(Recipiente.CREPE, listOf(Color(Catalogo.sabores.first().color)), tam)
                    EstiloCrepe.SALADA -> HeladoDibujo(Recipiente.CREPE, emptyList(), tam, rellenos = Catalogo.rellenos)
                }
            }
        }
    }
}

/** Paso 3 (crepe salada): jamón, queso o los dos (mínimo uno). */
@Composable
fun PasoRelleno(crepe: CrepeSalada, onAlternar: (Relleno) -> Unit) {
    Column {
        Text(
            "Elige uno o los dos",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = espacio, top = espacio)
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(celdaMin),
            contentPadding = PaddingValues(espacio),
            horizontalArrangement = Arrangement.spacedBy(espacio),
            verticalArrangement = Arrangement.spacedBy(espacio)
        ) {
            items(Catalogo.rellenos, key = { it.id }) { r ->
                TarjetaOpcion(
                    titulo = r.nombre,
                    subtitulo = "+ " + formatearPrecio(r.precioCent),
                    seleccionada = r in crepe.rellenos,
                    onClick = { onAlternar(r) }
                ) {
                    HeladoDibujo(
                        Recipiente.CREPE, emptyList(),
                        Modifier.size(width = 80.dp, height = 110.dp),
                        rellenos = listOf(r)
                    )
                }
            }
        }
    }
}

/** Bolas (helado y crepe dulce): selector de cantidad con botones − / +. */
@Composable
fun PasoBolas(helado: Helado, onCambiar: (Int) -> Unit) {
    // helado.recipiente ya no es nullable: un Helado siempre tiene recipiente.
    val max = helado.recipiente.maxBolas
    val nombreRecipiente = helado.recipiente.nombre.lowercase()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Los límites se reflejan desactivando botones (además el VM hace coerceIn).
            Button(
                onClick = { onCambiar(-1) },
                enabled = helado.bolas > 1,
                modifier = Modifier.size(80.dp)
            ) { Text("−", fontSize = 32.sp) }

            Text(
                helado.bolas.toString(),
                fontSize = 72.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 32.dp)
            )

            Button(
                onClick = { onCambiar(+1) },
                enabled = helado.bolas < max,
                modifier = Modifier.size(80.dp)
            ) { Text("+", fontSize = 32.sp) }
        }
        Spacer(Modifier.height(16.dp))
        // Las bolas aparecen/desaparecen en el panel "Tu pedido" (dibujo en vivo).
        Text(
            "Máximo $max bolas en $nombreRecipiente · " +
                    formatearPrecio(Helado.PRECIO_BOLA_CENT) + " cada bola",
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

/** Sabores (helado y crepe dulce): uno por bola como máximo. */
@Composable
fun PasoSabores(helado: Helado, onAlternar: (Sabor) -> Unit) {
    val lleno = helado.sabores.size >= helado.bolas
    Column {
        // Contador visible: el cliente entiende por qué no puede marcar más.
        Text(
            "Sabores elegidos: ${helado.sabores.size} de ${helado.bolas}",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = espacio, top = espacio)
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(celdaMin),
            contentPadding = PaddingValues(espacio),
            horizontalArrangement = Arrangement.spacedBy(espacio),
            verticalArrangement = Arrangement.spacedBy(espacio)
        ) {
            // key = id estable: si la lista cambiara, Compose reutiliza bien cada celda.
            items(Catalogo.sabores, key = { it.id }) { sabor ->
                val elegido = sabor in helado.sabores
                TarjetaOpcion(
                    titulo = sabor.nombre,
                    seleccionada = elegido,
                    // Se puede pulsar si ya está elegido (para quitarlo) o si queda hueco.
                    habilitada = elegido || !lleno,
                    onClick = { onAlternar(sabor) }
                ) { BolaHelado(Color(sabor.color), 56.dp) }
            }
        }
    }
}

/** Toppings (helado y crepe dulce): opcionales. Cada tarjeta enseña el topping sobre una bola. */
@Composable
fun PasoToppings(helado: Helado, onAlternar: (Topping) -> Unit) {
    // La crepe tiene su propia carta de toppings (la decide el catálogo, no la vista).
    val toppings = Catalogo.toppingsPara(helado.recipiente)
    val lleno = helado.toppings.size >= Catalogo.MAX_TOPPINGS
    Column {
        Text(
            "Toppings: ${helado.toppings.size} de ${Catalogo.MAX_TOPPINGS} (opcional)",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = espacio, top = espacio)
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(celdaMin),
            contentPadding = PaddingValues(espacio),
            horizontalArrangement = Arrangement.spacedBy(espacio),
            verticalArrangement = Arrangement.spacedBy(espacio)
        ) {
            items(toppings, key = { it.id }) { t ->
                val elegido = t in helado.toppings
                TarjetaOpcion(
                    titulo = t.nombre,
                    subtitulo = "+ " + formatearPrecio(t.precioCent),
                    seleccionada = elegido,
                    habilitada = elegido || !lleno,
                    onClick = { onAlternar(t) }
                ) { ToppingDibujo(t, Modifier.size(width = 64.dp, height = 76.dp)) }
            }
        }
    }
}

/**
 * Paso 2 (bebida): hielo (solo si el tipo lo pregunta: el batido sí, el granizado no)
 * y sabor. Cada tarjeta es un vasito que enseña cómo quedaría.
 */
@Composable
fun PasoSaborBebida(
    bebida: Bebida,
    onElegirSabor: (SaborBebida) -> Unit,
    onCambiarHielo: (Boolean) -> Unit
) {
    val tipo = bebida.tipo
    val sabores = Catalogo.saboresBebida(tipo)
    // Color actual del vaso para las tarjetas de hielo (así se ve "tu" batido con y sin hielo).
    val colorActual = bebida.sabor?.let { Color(it.color) }
    val vasito = Modifier.size(width = 60.dp, height = 90.dp)

    LazyVerticalGrid(
        columns = GridCells.Adaptive(celdaMin),
        contentPadding = PaddingValues(espacio),
        horizontalArrangement = Arrangement.spacedBy(espacio),
        verticalArrangement = Arrangement.spacedBy(espacio)
    ) {
        // La regla "¿se pregunta el hielo?" viene del modelo (TipoBebida.preguntaHielo).
        if (tipo.preguntaHielo) {
            item(span = { GridItemSpan(maxLineSpan) }) { TituloSeccion("Hielo") }
            item {
                TarjetaOpcion(
                    titulo = "Sin hielo",
                    seleccionada = !bebida.conHielo,
                    onClick = { onCambiarHielo(false) }
                ) { BebidaDibujo(tipo, colorActual, vasito, conHielo = false) }
            }
            item {
                TarjetaOpcion(
                    titulo = "Con hielo",
                    seleccionada = bebida.conHielo,
                    onClick = { onCambiarHielo(true) }
                ) { BebidaDibujo(tipo, colorActual, vasito, conHielo = true) }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { TituloSeccion("Sabor") }
        }

        if (sabores.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) { Text("Sabores próximamente") }
        }
        items(sabores, key = { it.id }) { sabor ->
            TarjetaOpcion(
                titulo = sabor.nombre,
                seleccionada = bebida.sabor == sabor,
                onClick = { onElegirSabor(sabor) }
            ) { BebidaDibujo(tipo, Color(sabor.color), vasito, conHielo = bebida.conHielo) }
        }
    }
}

/**
 * Carrito: lista de productos ya montados, con su dibujo, precio y "Quitar".
 * El total y el botón "Pagar" están en la barra inferior (siempre visibles).
 */
@Composable
fun PasoCarrito(carrito: List<Producto>, onQuitar: (Int) -> Unit, onAnadirOtro: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(espacio)
    ) {
        if (carrito.isEmpty()) {
            Text(
                "Tu pedido está vacío",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 24.dp)
            )
        }
        // weight(1f): la lista ocupa el hueco libre y el botón de abajo queda siempre visible.
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(espacio)) {
            // itemsIndexed: necesitamos la posición para quitar el producto correcto.
            itemsIndexed(carrito) { i, p ->
                LineaCarrito(p, onQuitar = { onQuitar(i) })
            }
        }
        Spacer(Modifier.height(espacio))
        OutlinedButton(
            onClick = onAnadirOtro,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) { Text("+ Añadir otro producto", fontSize = 18.sp) }
    }
}

/** Una tarjeta del carrito: miniatura | descripción | precio + Quitar. */
@Composable
private fun LineaCarrito(producto: Producto, onQuitar: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DibujoProducto(producto, Modifier.size(width = 60.dp, height = 90.dp))
            // weight(1f): el texto se queda el hueco central y empuja el precio a la derecha.
            Column(Modifier.weight(1f)) {
                Text(producto.titulo(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(producto.detalle(), style = MaterialTheme.typography.bodyMedium)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    formatearPrecio(producto.precioCent),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onQuitar) { Text("Quitar") }
            }
        }
    }
}

// Textos de una línea del carrito. Extensiones PRIVADAS de la vista: son texto de
// pantalla, no reglas de negocio, por eso no van en el modelo.
// when (this) exhaustivo + smart cast: en "is Helado ->" se usa recipiente, bolas... directamente.
private fun Producto.titulo(): String = when (this) {
    is Helado -> recipiente.nombre + " · " + bolas + (if (bolas == 1) " bola" else " bolas")
    is CrepeSalada -> "Crepe salada"
    is Bebida -> tipo.nombre
    is Cafe -> nombre
}

private fun Producto.detalle(): String = when (this) {
    is Helado -> {
        val textoSabores = sabores.joinToString { it.nombre }
        if (toppings.isEmpty()) textoSabores
        else textoSabores + " · con " + toppings.joinToString { it.nombre }
    }
    is CrepeSalada -> rellenos.joinToString(" y ") { it.nombre }
    is Bebida -> {
        val textoSabor = sabor?.let { "Sabor " + it.nombre.lowercase() } ?: "Sin sabor"
        // El hielo solo se menciona en las bebidas donde se pregunta.
        val hielo = if (!tipo.preguntaHielo) "" else if (conHielo) " · con hielo" else " · sin hielo"
        textoSabor + hielo
    }
    is Cafe -> "Café"
}

/** Paso final: todos los productos dibujados, número de pedido y botón para el siguiente cliente. */
@Composable
fun PasoConfirmado(carrito: List<Producto>, numeroPedido: Int, onNuevo: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // "Foto" final del pedido; horizontalScroll por si hay muchos productos.
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            carrito.forEach { DibujoProducto(it, Modifier.size(width = 100.dp, height = 150.dp)) }
        }
        Spacer(Modifier.height(16.dp))
        Text("Pedido nº $numeroPedido", style = MaterialTheme.typography.displaySmall)
        Spacer(Modifier.height(8.dp))
        Text("Recoge tu pedido en el mostrador", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(32.dp))
        Button(onClick = onNuevo, modifier = Modifier.height(64.dp)) {
            Text("Nuevo pedido", fontSize = 20.sp)
        }
    }
}

// Preview con un producto de cada subtipo: posible porque PasoCarrito no depende del ViewModel.
@Preview(showBackground = true, widthDp = 600, heightDp = 700)
@Composable
private fun PasoCarritoPreview() {
    AppTheme {
        PasoCarrito(
            carrito = listOf(
                Helado(
                    Recipiente.CONO,
                    bolas = 2,
                    sabores = Catalogo.sabores.take(2),
                    toppings = listOf(Catalogo.toppings[1], Catalogo.toppings[6])
                ),
                CrepeSalada(Catalogo.rellenos),
                Bebida(TipoBebida.BATIDO, Catalogo.saboresBatido.first(), conHielo = true),
                Catalogo.cafes[3]   // un café del catálogo ya es un Producto
            ),
            onQuitar = {},
            onAnadirOtro = {}
        )
    }
}
