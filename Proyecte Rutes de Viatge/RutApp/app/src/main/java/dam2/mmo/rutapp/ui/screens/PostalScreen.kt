@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package dam2.mmo.rutapp.ui.screens

import android.content.ClipData
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dam2.mmo.rutapp.R
import dam2.mmo.rutapp.data.export.GpxBuilder
import dam2.mmo.rutapp.domain.DateUtils
import dam2.mmo.rutapp.domain.WeatherRisk
import dam2.mmo.rutapp.model.RouteEntry
import dam2.mmo.rutapp.ui.TravelDiaryViewModel
import dam2.mmo.rutapp.ui.WeatherCodes
import dam2.mmo.rutapp.ui.badgeColor
import dam2.mmo.rutapp.ui.color
import dam2.mmo.rutapp.ui.export.ChronicleFormatter
import dam2.mmo.rutapp.ui.labelRes
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Pantalla 3: postal / crónica + exportar (almacenamiento externo, SAF) + compartir con otras apps.
 */
@Composable
fun PostalScreen(
    viewModel: TravelDiaryViewModel,
    onBack: () -> Unit,
    onNewRoute: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val route = state.currentRoute
    if (route == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Textos resueltos aquí (en Compose) porque los callbacks de abajo no son @Composable
    val msgExportOk = stringResource(R.string.export_ok)
    val msgExportError = stringResource(R.string.export_error)
    val chooserTitle = stringResource(R.string.share_chooser_title)

    // La crónica se recalcula solo si cambia la ruta (remember con clave)
    val chronicle = remember(route) { ChronicleFormatter.format(context, route) }

    fun showResult(ok: Boolean) {
        scope.launch { snackbarHostState.showSnackbar(if (ok) msgExportOk else msgExportError) }
    }

    // --- Almacenamiento EXTERNO con Storage Access Framework ---
    // El launcher DEBE vivir en la Vista (necesita el ciclo de vida de la Activity). El sistema abre su
    // selector de carpetas; si el usuario guarda, recibimos una Uri y se la pasamos al ViewModel.
    val exportChronicleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain"),   // "text/plain" sirve para .md y .txt
    ) { uri -> uri?.let { viewModel.exportToUri(it, chronicle, ::showResult) } }

    val exportGpxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/gpx+xml"),
    ) { uri -> uri?.let { viewModel.exportToUri(it, GpxBuilder.build(route), ::showResult) } }

    // --- Compartir ---
    fun shareText() {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, route.routeName)
            putExtra(Intent.EXTRA_TEXT, chronicle)
        }
        // createChooser: siempre muestra la lista de apps (WhatsApp, Gmail...) en vez de usar una por defecto
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }

    fun shareGpx() {
        viewModel.prepareGpxShare(
            entry = route,
            onReady = { uri ->
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "application/gpx+xml"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, route.routeName)
                    putExtra(Intent.EXTRA_TEXT, chronicle)
                    // Permiso TEMPORAL de lectura para la app que reciba el fichero.
                    // clipData hace que el permiso atraviese también el selector de apps (chooser).
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    clipData = ClipData.newRawUri(route.routeName, uri)
                }
                context.startActivity(Intent.createChooser(send, chooserTitle))
            },
            onError = { showResult(false) },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.postal_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    IconButton(onClick = ::shareGpx) {
                        Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.action_share_route))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PostalCard(route)

            Button(onClick = { exportChronicleLauncher.launch(GpxBuilder.fileName(route, "md")) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_export_chronicle))
            }
            OutlinedButton(onClick = { exportGpxLauncher.launch(GpxBuilder.fileName(route, "gpx")) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_export_gpx))
            }
            OutlinedButton(onClick = ::shareGpx, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_share_route))
            }
            OutlinedButton(onClick = ::shareText, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_share_text))
            }
            TextButton(onClick = onNewRoute, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.action_new_route))
            }
        }
    }
}

/** Tarjeta visual de viaje: destino destacado, insignias, datos y relato (requisito de PostalScreen). */
@Composable
private fun PostalCard(route: RouteEntry) {
    Card(Modifier.fillMaxWidth()) {
        // Cabecera con el color principal del tema
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(16.dp),
        ) {
            Text(
                DateUtils.isoToDisplay(route.date),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                route.destinationLabel,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                stringResource(R.string.postal_from, route.startLabel),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(route.routeName, style = MaterialTheme.typography.titleLarge)

            // Insignias: dificultad (con su color), tipo y "en solitario"
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Badge(stringResource(route.difficulty.labelRes()), route.difficulty.badgeColor())
                Badge(stringResource(route.routeType.labelRes()), MaterialTheme.colorScheme.secondary)
                if (route.isSolo) Badge(stringResource(R.string.postal_solo), MaterialTheme.colorScheme.tertiary)
            }

            Text(stringResource(R.string.summary_distance, route.distanceKm) + " · " +
                stringResource(R.string.summary_ascent, route.ascentM.roundToInt(), route.descentM.roundToInt()))
            Text(stringResource(R.string.summary_duration, ChronicleFormatter.formatDuration(route.durationMin)))
            Text(stringResource(R.string.postal_budget, route.estimatedBudget))

            // Tira horizontal con el tiempo de cada punto de la ruta
            if (route.weather.isNotEmpty()) {
                Text(stringResource(R.string.chronicle_weather_title), style = MaterialTheme.typography.titleSmall)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    route.weather.forEach { sample ->
                        val h = WeatherRisk.representative(sample.hourly)
                        Column(
                            Modifier
                                .background(sample.risk.color().copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                .padding(8.dp),
                        ) {
                            Text(WeatherCodes.emoji(h?.weatherCode), style = MaterialTheme.typography.titleLarge)
                            Text("${h?.temperature?.roundToInt() ?: "–"}°", fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.postal_km, sample.distanceKm), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            if (route.notes.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(route.notes, fontStyle = FontStyle.Italic)
            }
        }
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text,
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .background(color, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
