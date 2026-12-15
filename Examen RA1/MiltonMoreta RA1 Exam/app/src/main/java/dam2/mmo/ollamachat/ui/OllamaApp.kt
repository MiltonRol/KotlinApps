package dam2.mmo.ollamachat.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import dam2.mmo.ollamachat.R
import dam2.mmo.ollamachat.data.DataStorePreferencies
import dam2.mmo.ollamachat.data.OllamaRepository
import dam2.mmo.ollamachat.ui.theme.AppTheme
import dam2.mmo.ollamachat.ui.theme.PaletaColor

/**
 * SCREEN (con estado): el ÚNICO composable que conoce al ViewModel (apuntes MVVM · View).
 * Recoge el estado, aplica idioma y tema, y pasa datos hacia abajo y eventos hacia arriba.
 */
@Composable
fun OllamaApp() {
    // applicationContext y no la Activity: el ViewModel vive más que la Activity (sobrevive al giro);
    // si guardara la Activity la mantendría en memoria después de destruirse (fuga de memoria).
    val appContext = LocalContext.current.applicationContext

    // viewModel { } crea el ViewModel la primera vez y devuelve EL MISMO en cada recomposición
    // y tras girar la pantalla. La lambda solo se ejecuta esa primera vez: ahí se le pasan
    // sus dependencias (como en los apuntes: viewModel { WeatherViewModel(WeatherRepository(client)) }).
    val viewModel: OllamaViewModel = viewModel {
        OllamaViewModel(
            repositori = OllamaRepository(),
            preferencies = DataStorePreferencies(appContext)
        )
    }

    // collectAsStateWithLifecycle (Android): como collectAsState, pero deja de recoger
    // cuando la app pasa a segundo plano (consejo de los apuntes MVVM para Android).
    val estat by viewModel.estat.collectAsStateWithLifecycle()

    // Hasta que DataStore no ha leído las preferencias no se pinta nada (unos milisegundos):
    // se ve el fondo de la ventana (themes.xml) en lugar de un destello del tema por defecto.
    if (!estat.preferenciesCarregades) return

    // Resolver «sistema / clar / fosc» → Boolean. isSystemInDarkTheme() es composable:
    // si el usuario cambia el modo de Android con la app abierta, se recompone solo.
    val fosc = when (estat.modeTema) {
        ModeTema.SISTEMA -> isSystemInDarkTheme()
        ModeTema.CLAR -> false
        ModeTema.FOSC -> true
    }

    // Iconos de las barras del sistema (hora, batería...): enableEdgeToEdge() los pinta según el
    // modo del SISTEMA, no según los colores de la app → iconos negros sobre una barra azul oscuro
    // (fallo visto en el emulador). Se decide por la LUMINANCIA real del color que hay debajo:
    //  - barra de estado: encima de la TopAppBar (primaryContainer de la paleta elegida);
    //  - barra de navegación: encima del fondo (surface), que sí sigue el modo claro/oscuro.
    // luminance() < 0.5 → color oscuro → iconos claros.
    val esquema = if (fosc) estat.paleta.fosc else estat.paleta.clar
    val barraEstatFosca = esquema.primaryContainer.luminance() < 0.5f
    val activity = LocalActivity.current as? ComponentActivity
    LaunchedEffect(fosc, barraEstatFosca) {
        activity?.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ) { barraEstatFosca },
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ) { fosc }
        )
    }

    // Orden de los envoltorios: primero el idioma (afecta a los textos de TODO lo de dentro),
    // después el tema (colores), después la pantalla.
    ProveedorIdioma(idioma = estat.idioma) {
        AppTheme(paleta = estat.paleta, fosc = fosc) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                topBar = {
                    BarraSuperior(
                        estat = estat,
                        onIdioma = viewModel::canviarIdioma,
                        onPaleta = viewModel::canviarPaleta,
                        onMode = viewModel::canviarModeTema,
                        // El resultado (Boolean) no se usa aquí: el diálogo solo deja pulsar «Desa» si es válido.
                        onServidor = { host, port -> viewModel.desarServidor(host, port) }
                    )
                }
            ) { innerPadding ->
                // Referencias a función (viewModel::preguntar): el Content no sabe que hay un ViewModel.
                PantallaChat(
                    estat = estat,
                    onPreguntaChange = viewModel::canviarPregunta,
                    onPreguntar = viewModel::preguntar,
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }
}

/**
 * Barra superior con el título y el menú de ajustes.
 * TopAppBar es experimental en Material 3 → @OptIn.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BarraSuperior(
    estat: OllamaUiState,
    onIdioma: (Idioma) -> Unit,
    onPaleta: (PaletaColor) -> Unit,
    onMode: (ModeTema) -> Unit,
    onServidor: (String, String) -> Unit
) {
    TopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        // primaryContainer / onPrimaryContainer: pareja con contraste AAA comprobado en Color.kt
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        actions = {
            MenuAjustos(estat, onIdioma, onPaleta, onMode, onServidor)
        }
    )
}

/**
 * Botón «Ajustos» + menú desplegable con cuatro grupos: idioma, paleta, modo y servidor.
 *
 * Botón de TEXTO y no un icono de engranaje: se entiende sin conocer el símbolo, y no hace
 * falta añadir la librería de iconos (material3 ya no la incluye).
 */
@Composable
private fun MenuAjustos(
    estat: OllamaUiState,
    onIdioma: (Idioma) -> Unit,
    onPaleta: (PaletaColor) -> Unit,
    onMode: (ModeTema) -> Unit,
    onServidor: (String, String) -> Unit
) {
    // ¿Menú abierto? ¿Diálogo del servidor abierto? Estado de UI puro: si se pierde no importa
    // y nadie más lo usa → remember, NO va al ViewModel (apuntes MVVM · «Qué estado va en el ViewModel»).
    var obert by remember { mutableStateOf(false) }
    var dialegServidor by remember { mutableStateOf(false) }

    if (dialegServidor) {
        DialegServidor(
            hostActual = estat.hostServidor,
            portActual = estat.portServidor,
            onDesar = { host, port ->
                onServidor(host, port)
                dialegServidor = false
            },
            onTancar = { dialegServidor = false }
        )
    }

    Box {
        TextButton(onClick = { obert = true }) {
            Text(
                text = stringResource(R.string.ajustos),
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }

        DropdownMenu(expanded = obert, onDismissRequest = { obert = false }) {
            // ── Idioma ──
            TitolSeccio(stringResource(R.string.ajustos_idioma))
            // entries: todos los valores del enum, sin escribir la lista a mano.
            Idioma.entries.forEach { idioma ->
                OpcioRadio(
                    text = idioma.nomPropi, // sin traducir a propósito (ver Preferencies.kt)
                    seleccionat = idioma == estat.idioma,
                    onClick = { onIdioma(idioma) }
                )
            }

            HorizontalDivider()

            // ── Paleta de color ──
            TitolSeccio(stringResource(R.string.ajustos_paleta))
            PaletaColor.entries.forEach { paleta ->
                OpcioRadio(
                    text = stringResource(paleta.nom),
                    seleccionat = paleta == estat.paleta,
                    onClick = { onPaleta(paleta) },
                    // Muestra del color: ayuda, pero NO es la única pista (lleva nombre y radio).
                    mostra = {
                        Box(
                            Modifier
                                .size(20.dp)
                                .background(paleta.clar.primary, CircleShape)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                    }
                )
            }

            HorizontalDivider()

            // ── Modo claro / oscuro ──
            TitolSeccio(stringResource(R.string.ajustos_mode))
            ModeTema.entries.forEach { mode ->
                OpcioRadio(
                    text = stringResource(mode.nom),
                    seleccionat = mode == estat.modeTema,
                    onClick = { onMode(mode) }
                )
            }

            HorizontalDivider()

            // ── Servidor Ollama ──
            // Muestra la dirección ACTUAL («localhost:11434») y al tocarla abre el diálogo para editarla.
            TitolSeccio(stringResource(R.string.ajustos_servidor))
            DropdownMenuItem(
                text = { Text(estat.adrecaServidor) },
                onClick = {
                    obert = false          // se cierra el menú para que el diálogo quede solo
                    dialegServidor = true
                }
            )
        }
    }
}

/** Título de un grupo del menú. semantics { heading() }: TalkBack permite saltar de título en título. */
@Composable
private fun TitolSeccio(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { heading() }
    )
}

/**
 * Una opción del menú con RadioButton.
 * El radio marca la selección con FORMA (círculo relleno), no solo con color → válido para daltonismo.
 * onClick = null en el RadioButton: el clic lo gestiona toda la fila (objetivo táctil más grande).
 */
@Composable
private fun OpcioRadio(
    text: String,
    seleccionat: Boolean,
    onClick: () -> Unit,
    mostra: (@Composable () -> Unit)? = null
) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        leadingIcon = { RadioButton(selected = seleccionat, onClick = null) },
        trailingIcon = mostra
    )
}
