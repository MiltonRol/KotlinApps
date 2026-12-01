package dam2.mmo.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Tarjeta genérica de opción (recipiente, sabor, topping, bebida...).
 * Es SIN ESTADO (stateless): recibe si está seleccionada y avisa del clic con onClick.
 * Quien decide qué pasa al pulsar es el ViewModel (state hoisting).
 *
 * @param icono slot composable: cada pantalla pone lo que quiera (emoji, bola de color...).
 */
@Composable
fun TarjetaOpcion(
    titulo: String,
    seleccionada: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitulo: String? = null,
    habilitada: Boolean = true,
    icono: @Composable () -> Unit
) {
    // Colores según estado: el seleccionado resalta con el color primario del tema.
    val colores = if (seleccionada) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    } else {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    }
    Card(
        colors = colores,
        // Borde grueso al seleccionar: en una pantalla táctil grande se ve de lejos.
        border = if (seleccionada) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 140.dp)            // botones grandes: dedos, no ratón
            .alpha(if (habilitada) 1f else 0.4f) // desactivada = semitransparente
            .clickable(enabled = habilitada, onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            icono()
            Text(
                titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            if (subtitulo != null) {
                Text(subtitulo, style = MaterialTheme.typography.bodyMedium)
            }
            if (seleccionada) Text("✔", color = MaterialTheme.colorScheme.primary)
        }
    }
}


// BolaHelado se ha movido a Dibujos.kt (ahora es un dibujo vectorial, no un círculo).
