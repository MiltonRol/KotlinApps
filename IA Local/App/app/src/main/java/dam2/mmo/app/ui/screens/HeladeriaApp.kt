package dam2.mmo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import dam2.mmo.app.model.Bebida
import dam2.mmo.app.model.CrepeSalada
import dam2.mmo.app.model.Helado
import dam2.mmo.app.model.formatearPrecio
import dam2.mmo.app.ui.HeladoUiState
import dam2.mmo.app.ui.HeladoViewModel
import dam2.mmo.app.ui.Paso

/**
 * Pantalla raíz. Este archivo es el ÚNICO que conoce el ViewModel:
 * lee el estado y reparte datos + lambdas hacia abajo (state hoisting).
 *
 * viewModel() como parámetro por defecto: en la app real lo crea/recupera
 * ligado a la Activity; en un test se podría pasar uno propio.
 */
@Composable
fun HeladeriaApp(vm: HeladoViewModel = viewModel()) {
    // collectAsState convierte el StateFlow en State de Compose:
    // cada vez que el VM emite un UiState nuevo, se recompone lo que lo lee.
    val estado by vm.uiState.collectAsState()

    Scaffold(
        topBar = { Cabecera(estado) },
        bottomBar = {
            // En la pantalla de confirmación no hay navegación: solo "Nuevo pedido".
            if (estado.paso != Paso.CONFIRMADO) {
                BarraInferior(
                    estado = estado,
                    onAtras = vm::atras,          // referencia a función: igual que { vm.atras() }
                    onSiguiente = vm::siguiente
                )
            }
        }
    ) { padding ->
        // BoxWithConstraints nos da maxWidth para elegir la distribución:
        // tablet/quiosco (ancho) -> panel a la izquierda; móvil -> panel arriba.
        BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
            // El panel en vivo solo mientras se monta un producto; el carrito y la
            // confirmación ya dibujan los productos ellos mismos.
            val mostrarPanel = estado.montando
            if (maxWidth >= 600.dp) {
                Row(Modifier.fillMaxSize()) {
                    if (mostrarPanel) {
                        PanelPedido(estado.producto, estado.carrito, Modifier.weight(0.35f).fillMaxHeight())
                    }
                    Box(Modifier.weight(0.65f).fillMaxHeight()) { ContenidoPaso(estado, vm) }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    if (mostrarPanel) {
                        PanelPedido(estado.producto, estado.carrito, Modifier.fillMaxWidth().height(230.dp))
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) { ContenidoPaso(estado, vm) }
                }
            }
        }
    }
}

/**
 * Elige la pantalla del paso actual. Privada y en este archivo: sigue siendo
 * HeladeriaApp.kt el único sitio que toca el ViewModel.
 */
@Composable
private fun ContenidoPaso(estado: HeladoUiState, vm: HeladoViewModel) {
    // p es un val LOCAL: dentro de cada "if (p is X)" Kotlin hace smart cast a X y se
    // le puede pasar al paso que pide ese subtipo. La ruta ya garantiza el tipo correcto;
    // el if es solo una red de seguridad (si no cuadrara, no se pinta nada).
    val p = estado.producto
    // when exhaustivo sobre el enum: si se añade un Paso nuevo, no compila hasta tratarlo.
    when (estado.paso) {
        Paso.PRODUCTO -> PasoProducto(p, vm::elegirRecipiente, vm::elegirBebida, vm::elegirCafe)
        Paso.ESTILO_CREPE -> PasoEstiloCrepe(p, vm::elegirEstiloCrepe)
        Paso.RELLENO -> if (p is CrepeSalada) PasoRelleno(p, vm::alternarRelleno)
        Paso.BOLAS -> if (p is Helado) PasoBolas(p, vm::cambiarBolas)
        Paso.SABORES -> if (p is Helado) PasoSabores(p, vm::alternarSabor)
        Paso.TOPPINGS -> if (p is Helado) PasoToppings(p, vm::alternarTopping)
        Paso.SABOR_BEBIDA -> if (p is Bebida) PasoSaborBebida(p, vm::elegirSaborBebida, vm::cambiarHielo)
        Paso.CARRITO -> PasoCarrito(estado.carrito, vm::quitarDelCarrito, vm::anadirOtro)
        Paso.CONFIRMADO -> PasoConfirmado(estado.carrito, estado.numeroPedido, vm::nuevoPedido)
    }
}

/** Título del paso + barra de progreso mientras se monta un producto. */
@Composable
private fun Cabecera(estado: HeladoUiState) {
    val paso = estado.paso
    // Pasos de montaje = la ruta sin CARRITO ni CONFIRMADO (helado: 4, bebida: 2).
    val total = estado.ruta.size - 2
    val posicion = estado.ruta.indexOf(paso) + 1
    Surface(color = MaterialTheme.colorScheme.primaryContainer) {
        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()   // edge-to-edge: no meterse bajo la barra de estado
                .padding(16.dp)
        ) {
            Text("🍨 Heladería · " + paso.titulo, style = MaterialTheme.typography.headlineSmall)
            if (estado.montando) {
                Text("Paso $posicion de $total", style = MaterialTheme.typography.bodyMedium)
                // Versión con lambda: el progreso se lee en la fase de dibujo, sin recomponer.
                LinearProgressIndicator(
                    progress = { posicion / total.toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }
    }
}

/** Botones Atrás / Siguiente con el total del pedido siempre visible en medio. */
@Composable
private fun BarraInferior(
    estado: HeladoUiState,
    onAtras: () -> Unit,
    onSiguiente: () -> Unit
) {
    // Los textos dependen de a dónde lleva cada botón: así el cliente sabe qué va a pasar.
    val textoAtras = if (estado.paso == Paso.PRODUCTO) "← Mi pedido" else "← Atrás"
    val textoSiguiente = when {
        estado.paso == Paso.CARRITO -> "Pagar ✔"
        estado.siguientePaso == Paso.CARRITO -> "Añadir ✚"
        else -> "Siguiente →"
    }
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Si no se puede retroceder, se oculta el botón (un botón gris confunde en un quiosco).
            if (estado.puedeRetroceder) {
                OutlinedButton(onClick = onAtras, modifier = Modifier.height(64.dp)) {
                    Text(textoAtras, fontSize = 16.sp)
                }
            } else {
                Spacer(Modifier.width(1.dp))  // mantiene el total en su sitio con SpaceBetween
            }

            Text(
                formatearPrecio(estado.totalCent),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Button(
                onClick = onSiguiente,
                enabled = estado.puedeAvanzar,
                modifier = Modifier.height(64.dp)
            ) { Text(textoSiguiente, fontSize = 16.sp) }
        }
    }
}
