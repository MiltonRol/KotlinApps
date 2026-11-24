@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package dam2.mmo.rutapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dam2.mmo.rutapp.R
import dam2.mmo.rutapp.domain.WeatherRisk
import dam2.mmo.rutapp.model.HourlyWeather
import dam2.mmo.rutapp.model.RiskLevel
import dam2.mmo.rutapp.model.RouteEntry
import dam2.mmo.rutapp.model.WeatherSample
import dam2.mmo.rutapp.ui.TravelDiaryViewModel
import dam2.mmo.rutapp.ui.WeatherCodes
import dam2.mmo.rutapp.ui.color
import dam2.mmo.rutapp.ui.export.ChronicleFormatter
import dam2.mmo.rutapp.ui.labelRes
import kotlin.math.roundToInt

/**
 * Pantalla 2: mapa con la ruta resaltada y la previsión superpuesta + resumen de la ruta.
 * Al pulsar un marcador se abre una hoja inferior con el detalle hora a hora de ese punto.
 */
@Composable
fun MapScreen(
    viewModel: TravelDiaryViewModel,
    onBack: () -> Unit,
    onGeneratePostal: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val route = state.currentRoute
    if (route == null) {
        // Sin ruta (p. ej. el proceso murió en segundo plano): no hay nada que mostrar, volvemos atrás.
        LaunchedEffect(Unit) { onBack() }
        return
    }
    // Índice del marcador pulsado (null = hoja cerrada). rememberSaveable: sobrevive al giro.
    var selectedSample by rememberSaveable { mutableStateOf<Int?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(route.routeName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Button(
                    onClick = onGeneratePostal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) { Text(stringResource(R.string.action_generate_postal)) }
            }
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            RouteSummary(route)
            // weight(1f): el mapa ocupa todo el espacio que sobra entre el resumen y la leyenda
            Box(Modifier.weight(1f).fillMaxWidth()) {
                dam2.mmo.rutapp.ui.map.RouteMap(
                    track = route.track,
                    samples = route.weather,
                    onSampleClick = { selectedSample = it },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            RiskLegend()
            Text(
                stringResource(R.string.map_attribution),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            )
        }
    }

    selectedSample?.let { index ->
        route.weather.getOrNull(index)?.let { sample ->
            ModalBottomSheet(onDismissRequest = { selectedSample = null }) {
                SampleDetail(sample)
            }
        }
    }
}

/** Fila de "chips" con distancia, desnivel, duración y horas de sol. FlowRow salta de línea si no caben. */
@Composable
private fun RouteSummary(route: RouteEntry) {
    val first = route.weather.firstOrNull()
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SummaryChip(stringResource(R.string.summary_distance, route.distanceKm))
        SummaryChip(stringResource(R.string.summary_ascent, route.ascentM.roundToInt(), route.descentM.roundToInt()))
        SummaryChip(stringResource(R.string.summary_duration, ChronicleFormatter.formatDuration(route.durationMin)))
        if (first?.sunrise != null && first.sunset != null) {
            SummaryChip(stringResource(R.string.summary_daylight, WeatherRisk.hhmm(first.sunrise), WeatherRisk.hhmm(first.sunset)))
        }
    }
}

@Composable
private fun SummaryChip(text: String) {
    // AssistChip como "etiqueta" informativa; onClick vacío porque no es una acción
    AssistChip(onClick = {}, label = { Text(text) })
}

/** Leyenda de colores del semáforo de riesgo. */
@Composable
private fun RiskLegend() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(RiskLevel.BAJO, RiskLevel.MEDIO, RiskLevel.ALTO).forEach { risk ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(12.dp)
                        .background(risk.color(), CircleShape),
                )
                Text(
                    stringResource(risk.labelRes()),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(start = 4.dp),
                )
            }
        }
    }
}

/** Contenido de la hoja inferior: datos del punto y lista de horas de luz. */
@Composable
private fun SampleDetail(sample: WeatherSample) {
    val daylight = WeatherRisk.daylightHours(sample.hourly, sample.sunrise, sample.sunset)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.detail_header, sample.distanceKm, (sample.point.ele ?: 0.0).roundToInt()),
            style = MaterialTheme.typography.titleMedium,
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
            Box(Modifier.size(12.dp).background(sample.risk.color(), CircleShape))
            Text(
                stringResource(R.string.detail_risk, stringResource(sample.risk.labelRes())),
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        if (sample.sunrise != null && sample.sunset != null) {
            Text(stringResource(R.string.summary_daylight, WeatherRisk.hhmm(sample.sunrise), WeatherRisk.hhmm(sample.sunset)))
        }
        if (daylight.isEmpty()) {
            Text(stringResource(R.string.detail_no_data), modifier = Modifier.padding(vertical = 16.dp))
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        LazyColumn(Modifier.padding(bottom = 24.dp)) {
            items(daylight, key = { it.time }) { hour -> HourRow(hour) }
        }
    }
}

/** Una hora en dos líneas: lo básico arriba y lo de montaña (isoterma, nieve, visibilidad, UV) abajo. */
@Composable
private fun HourRow(h: HourlyWeather) {
    Column(Modifier.padding(vertical = 6.dp)) {
        Text(
            stringResource(
                R.string.detail_hour_main,
                WeatherRisk.hhmm(h.time),
                WeatherCodes.emoji(h.weatherCode),
                (h.temperature ?: 0.0).roundToInt(),
                h.precipitation ?: 0.0,
                h.precipitationProbability ?: 0,
                (h.windSpeed ?: 0.0).roundToInt(),
                (h.windGusts ?: 0.0).roundToInt(),
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            stringResource(
                R.string.detail_hour_mountain,
                (h.freezingLevel ?: 0.0).roundToInt(),
                h.snowfall ?: 0.0,
                (h.visibility ?: 0.0) / 1000.0,
                h.cloudCover ?: 0,
                h.uvIndex ?: 0.0,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
