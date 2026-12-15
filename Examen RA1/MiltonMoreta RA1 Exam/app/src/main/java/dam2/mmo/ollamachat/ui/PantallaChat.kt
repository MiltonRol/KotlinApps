package dam2.mmo.ollamachat.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dam2.mmo.ollamachat.R
import dam2.mmo.ollamachat.data.Mensaje
import dam2.mmo.ollamachat.ui.theme.AppTheme
import dam2.mmo.ollamachat.ui.theme.PaletaColor

/**
 * CONTENT (sin estado): función pura de su estado. No conoce el ViewModel ni el repositorio.
 * Recibe el UiState y avisa con lambdas → se puede previsualizar con un estado escrito a mano.
 */
@Composable
fun PantallaChat(
    estat: OllamaUiState,
    onPreguntaChange: (String) -> Unit,
    onPreguntar: () -> Unit,
    modifier: Modifier = Modifier
) {
    // imePadding(): al salir el teclado la columna se encoge y el campo queda visible encima.
    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(12.dp)
    ) {
        // weight(1f): la caja del chat ocupa todo el alto que deja libre la fila de abajo.
        CaixaXat(
            estat = estat,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))

        FilaPregunta(
            pregunta = estat.pregunta,
            carregant = estat.carregant,
            potPreguntar = estat.potPreguntar,
            onPreguntaChange = onPreguntaChange,
            onPreguntar = onPreguntar
        )
    }
}

/**
 * El rectángulo con borde que contiene la conversación, una burbuja por línea.
 */
@Composable
private fun CaixaXat(
    estat: OllamaUiState,
    modifier: Modifier = Modifier
) {
    // Estado del scroll: puramente visual → remember aquí, no en el ViewModel.
    val listState = rememberLazyListState()

    // Filas de la lista: 1 por mensaje + pregunta en curso + «Pensant...» + error.
    val totalFiles = estat.historial.size +
        (if (estat.preguntaEnCurs != null) 1 else 0) +
        (if (estat.carregant) 1 else 0) +
        (if (estat.error != null) 1 else 0)

    // Autoscroll a la última fila cada vez que cambia el número de filas.
    // Con la clave totalFiles solo se relanza al cambiar, no en cada tecla.
    LaunchedEffect(totalFiles) {
        if (totalFiles > 0) listState.animateScrollToItem(totalFiles - 1)
    }

    Box(
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .padding(8.dp)
    ) {
        if (totalFiles == 0) {
            Text(
                text = stringResource(R.string.xat_buit),
                // onSurfaceVariant y no un gris con alpha: contraste comprobado (apuntes Material · Énfasis)
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            // itemsIndexed con key = índice: el historial solo crece por el final, así que el índice
            // identifica cada mensaje de forma estable (dos preguntas iguales no chocan).
            itemsIndexed(estat.historial, key = { index, _ -> index }) { _, mensaje ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Bombolla(autor = stringResource(R.string.autor_usuari), text = mensaje.pregunta, tipus = TipusBombolla.USUARI)
                    Bombolla(autor = stringResource(R.string.autor_ollama), text = mensaje.resposta, tipus = TipusBombolla.OLLAMA)
                }
            }

            // La pregunta enviada aparece al momento, antes de tener respuesta.
            estat.preguntaEnCurs?.let { pregunta ->
                item { Bombolla(autor = stringResource(R.string.autor_usuari), text = pregunta, tipus = TipusBombolla.USUARI) }
            }

            // Requisito 6: «Pensant...» mientras espera.
            if (estat.carregant) {
                item {
                    Bombolla(
                        autor = stringResource(R.string.autor_ollama),
                        text = stringResource(R.string.pensant),
                        tipus = TipusBombolla.OLLAMA,
                        enCursiva = true
                    )
                }
            }

            // Requisito 6: el error se muestra en la conversación en vez de cerrar la app.
            // El texto se elige aquí (y no en el ViewModel) para que salga en el idioma actual.
            estat.error?.let { error ->
                item {
                    val text = when (error) {
                        ErrorOllama.SENSE_RESPOSTA -> stringResource(R.string.error_sense_resposta)
                        ErrorOllama.SERVIDOR -> stringResource(R.string.error_servidor)
                    }
                    Bombolla(autor = stringResource(R.string.autor_error), text = text, tipus = TipusBombolla.ERROR)
                }
            }
        }
    }
}

/** Quién "habla" en una burbuja: decide lado, colores y forma. */
private enum class TipusBombolla { USUARI, OLLAMA, ERROR }

/**
 * Una burbuja con su recuadro.
 *
 * Accesibilidad (daltonismo / baja visión): el tipo se distingue por TRES pistas que no son color:
 * la etiqueta escrita (Tu / Ollama / ⚠ Error), el lado (derecha / izquierda) y la esquina recortada.
 * Los colores son parejas container/onContainer del tema → contraste AAA comprobado.
 */
@Composable
private fun Bombolla(
    autor: String,
    text: String,
    tipus: TipusBombolla,
    enCursiva: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val esUsuari = tipus == TipusBombolla.USUARI

    val (fons, color) = when (tipus) {
        TipusBombolla.USUARI -> colors.primaryContainer to colors.onPrimaryContainer
        TipusBombolla.OLLAMA -> colors.surfaceVariant to colors.onSurfaceVariant
        TipusBombolla.ERROR -> colors.errorContainer to colors.onErrorContainer
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            color = fons,
            contentColor = color,
            // La esquina "pegada" al lado de quien habla, casi recta (estilo chat).
            shape = if (esUsuari)
                RoundedCornerShape(12.dp, 12.dp, 2.dp, 12.dp)
            else
                RoundedCornerShape(12.dp, 12.dp, 12.dp, 2.dp),
            border = BorderStroke(1.dp, colors.outline),
            modifier = Modifier
                .align(if (esUsuari) Alignment.CenterEnd else Alignment.CenterStart)
                // Ancho máximo: una respuesta larga salta de línea; una corta se queda pequeña.
                .widthIn(max = 300.dp)
                // liveRegion en errores: TalkBack lo lee en voz alta en cuanto aparece.
                .then(
                    if (tipus == TipusBombolla.ERROR)
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    else Modifier
                )
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = autor,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyLarge, // sp → crece con el tamaño de letra del sistema
                    fontStyle = if (enCursiva) FontStyle.Italic else FontStyle.Normal
                )
            }
        }
    }
}

/**
 * Fila inferior: campo con su recuadro a la izquierda y botón a su derecha.
 */
@Composable
private fun FilaPregunta(
    pregunta: String,
    carregant: Boolean,
    potPreguntar: Boolean,
    onPreguntaChange: (String) -> Unit,
    onPreguntar: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        // OutlinedTextField ya trae su recuadro. weight(1f): todo el ancho menos el del botón.
        OutlinedTextField(
            value = pregunta,
            onValueChange = onPreguntaChange,
            placeholder = { Text(stringResource(R.string.camp_placeholder)) },
            shape = RoundedCornerShape(12.dp),
            maxLines = 4,
            enabled = !carregant,
            modifier = Modifier.weight(1f)
        )

        Spacer(Modifier.width(8.dp))

        // Requisito 6: deshabilitado mientras carga (y con el campo vacío).
        // potPreguntar es un dato derivado del UiState: la regla vive en un solo sitio.
        Button(onClick = onPreguntar, enabled = potPreguntar) {
            Text(stringResource(R.string.boto_preguntar))
        }
    }
}

// ── PREVIEWS ────────────────────────────────────────────────────────────────
// Sin ViewModel: basta con un OllamaUiState escrito a mano (apuntes MVVM · Previews).

@Preview(showBackground = true, heightDp = 600, name = "Carregant · Blau clar")
@Composable
private fun PreviewCarregant() {
    AppTheme(paleta = PaletaColor.BLAU, fosc = false) {
        Surface {
            PantallaChat(
                estat = OllamaUiState(
                    historial = listOf(
                        Mensaje("Què és una abella reina?", "Una abella reina és la femella fèrtil del rusc..."),
                        Mensaje("Quant viu?", "Pot viure entre 2 i 5 anys.")
                    ),
                    preguntaEnCurs = "I els abellots?",
                    carregant = true
                ),
                onPreguntaChange = {},
                onPreguntar = {}
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 400, name = "Error · Ambre fosc")
@Composable
private fun PreviewError() {
    AppTheme(paleta = PaletaColor.AMBRE, fosc = true) {
        Surface {
            PantallaChat(
                estat = OllamaUiState(pregunta = "Hola?", error = ErrorOllama.SENSE_RESPOSTA),
                onPreguntaChange = {},
                onPreguntar = {}
            )
        }
    }
}
