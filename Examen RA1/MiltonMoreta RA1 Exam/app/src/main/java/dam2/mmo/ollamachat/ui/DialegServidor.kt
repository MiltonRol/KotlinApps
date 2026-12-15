package dam2.mmo.ollamachat.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dam2.mmo.ollamachat.R
import dam2.mmo.ollamachat.data.ConfigOllama
import dam2.mmo.ollamachat.data.ServidorOllama
import dam2.mmo.ollamachat.ui.theme.AppTheme
import dam2.mmo.ollamachat.ui.theme.PaletaColor

/**
 * Diálogo para elegir la dirección (IP o nombre) y el puerto del servidor Ollama.
 *
 * Estado: lo que se está escribiendo es un BORRADOR. Solo afecta a este diálogo y si se cancela
 * se tira → `rememberSaveable` aquí (sobrevive al giro), NO en el ViewModel
 * (apuntes MVVM · «Qué estado va en el ViewModel»). Al pulsar «Desa» sube con onDesar.
 *
 * Protección en dos niveles ANTES de conectar (reglas en ServidorOllama):
 *  1. Filtro en cada tecla: los caracteres imposibles ni siquiera entran en el campo.
 *  2. Validación: con un error, el campo lo dice ESCRITO (no solo en rojo) y «Desa» se deshabilita.
 *
 * @param hostActual / portActual valores guardados ("" = por defecto) para empezar a editar.
 */
@Composable
fun DialegServidor(
    hostActual: String,
    portActual: String,
    onDesar: (host: String, port: String) -> Unit,
    onTancar: () -> Unit
) {
    var host by rememberSaveable { mutableStateOf(hostActual) }
    var port by rememberSaveable { mutableStateOf(portActual) }

    // Se recalcula en cada recomposición (cada tecla): validar es barato y así el aviso es inmediato.
    val validacio = ServidorOllama.validar(host, port)

    AlertDialog(
        onDismissRequest = onTancar,
        title = { Text(stringResource(R.string.servidor_titol)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // ── Dirección ──
                OutlinedTextField(
                    value = host,
                    // FILTRO: lo que no puede formar parte de una dirección no entra.
                    onValueChange = { host = ServidorOllama.filtrarHost(it) },
                    label = { Text(stringResource(R.string.servidor_host)) },
                    // El placeholder enseña el valor por defecto: vacío = localhost.
                    placeholder = { Text(ConfigOllama.HOST_PER_DEFECTE) },
                    singleLine = true,
                    isError = validacio.errorHost != null,
                    supportingText = {
                        // El error se ESCRIBE (no solo color rojo): válido con daltonismo y para TalkBack.
                        Text(
                            text = if (validacio.errorHost != null) stringResource(R.string.servidor_error_host)
                            else stringResource(R.string.servidor_host_ajuda),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    },
                    // KeyboardType.Uri: teclado con «.» y «/» a mano, sin autocorrección.
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next)
                )

                // ── Puerto ──
                OutlinedTextField(
                    value = port,
                    // FILTRO: solo dígitos y como máximo 5.
                    onValueChange = { port = ServidorOllama.filtrarPort(it) },
                    label = { Text(stringResource(R.string.servidor_port)) },
                    placeholder = { Text(ConfigOllama.PORT_PER_DEFECTE.toString()) },
                    singleLine = true,
                    isError = validacio.errorPort != null,
                    supportingText = {
                        Text(
                            text = if (validacio.errorPort != null) stringResource(R.string.servidor_error_port)
                            else stringResource(R.string.servidor_port_ajuda),
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done)
                )

                // Vista previa de la URL que se usará (solo si es válida: no se enseña una URL rota).
                if (validacio.esValid) {
                    Text(
                        text = stringResource(R.string.servidor_es_connectara, ServidorOllama.urlBase(host, port)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Recordatorio práctico: una IP de la red necesita que Ollama escuche fuera de localhost.
                Text(
                    text = stringResource(R.string.servidor_nota),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            // Deshabilitado con cualquier error → imposible guardar (y luego conectar) un valor inválido.
            TextButton(onClick = { onDesar(host, port) }, enabled = validacio.esValid) {
                Text(stringResource(R.string.desar))
            }
        },
        dismissButton = {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                // «Per defecte» vacía los campos (= localhost:11434); aún hay que pulsar «Desa».
                TextButton(onClick = { host = ""; port = "" }) {
                    Text(stringResource(R.string.per_defecte))
                }
                TextButton(onClick = onTancar) {
                    Text(stringResource(R.string.cancellar))
                }
            }
        }
    )
}

@Preview(showBackground = true, name = "Diàleg servidor · error")
@Composable
private fun PreviewDialegServidor() {
    AppTheme(paleta = PaletaColor.VIOLETA, fosc = false) {
        DialegServidor(hostActual = "192.168.1.300", portActual = "99999", onDesar = { _, _ -> }, onTancar = {})
    }
}
