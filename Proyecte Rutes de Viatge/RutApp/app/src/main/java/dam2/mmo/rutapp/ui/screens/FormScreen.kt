@file:OptIn(ExperimentalMaterial3Api::class)

package dam2.mmo.rutapp.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dam2.mmo.rutapp.R
import dam2.mmo.rutapp.domain.DateUtils
import dam2.mmo.rutapp.model.Difficulty
import dam2.mmo.rutapp.model.HikingTrail
import dam2.mmo.rutapp.model.PickedPlace
import dam2.mmo.rutapp.model.PoiType
import dam2.mmo.rutapp.model.RouteType
import dam2.mmo.rutapp.ui.ExploreViewModel
import dam2.mmo.rutapp.ui.PendingPick
import dam2.mmo.rutapp.ui.TravelDiaryUiState
import dam2.mmo.rutapp.ui.TravelDiaryViewModel
import dam2.mmo.rutapp.ui.labelRes
import dam2.mmo.rutapp.ui.map.ExploreMap
import dam2.mmo.rutapp.ui.map.LocationHelper
import dam2.mmo.rutapp.ui.messageRes
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Pantalla 1: MAPA a pantalla completa para descubrir rutas + FORMULARIO en una hoja inferior deslizable
 * (BottomSheetScaffold, estilo Google Maps). En la parte visible de la hoja (peek) están inicio, destino
 * y el botón de calcular; deslizando hacia arriba aparece el resto del formulario.
 *
 * Dos ViewModels: TravelDiaryViewModel (formulario y ruta) y ExploreViewModel (lo que se ve en el mapa).
 * Esta Vista hace de "pegamento": cuando el usuario elige un lugar en el mapa, lo pasa al formulario.
 */
@Composable
fun FormScreen(
    viewModel: TravelDiaryViewModel,
    exploreViewModel: ExploreViewModel,
    onRouteCalculated: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val explore by exploreViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDatePicker by rememberSaveable { mutableStateOf(false) }

    // Navegación disparada por estado (ver TravelDiaryUiState.navigateToMap)
    LaunchedEffect(state.navigateToMap) {
        if (state.navigateToMap) {
            onRouteCalculated()
            viewModel.onMapNavigationHandled()
        }
    }

    // --- Ubicación: centrar el mapa en el usuario ---
    // Se hace en la Vista porque pedir permisos necesita la Activity (launcher), igual que CreateDocument.
    fun centerOnUser() {
        scope.launch { LocationHelper.currentLocation(context)?.let { exploreViewModel.centerOn(it) } }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) centerOnUser()   // si lo deniega, el mapa se queda en el Pirineo (centro por defecto)
    }
    LaunchedEffect(Unit) {
        // Solo la primera vez que se abre la pantalla en esta sesión (no cada vez que se vuelve del mapa)
        if (!explore.locationAsked) {
            exploreViewModel.markLocationAsked()
            if (LocationHelper.hasPermission(context)) centerOnUser()
            else permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
    fun onMyLocationClick() {
        if (LocationHelper.hasPermission(context)) centerOnUser()
        else permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    val sheetState = rememberBottomSheetScaffoldState()

    BottomSheetScaffold(
        scaffoldState = sheetState,
        sheetPeekHeight = 196.dp,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.form_title)) },
                actions = {
                    IconButton(onClick = onOpenHistory) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = stringResource(R.string.history_title))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                },
            )
        },
        sheetContent = {
            FormSheetContent(
                state = state,
                viewModel = viewModel,
                onOpenDatePicker = { showDatePicker = true },
            )
        },
    ) { innerPadding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            ExploreMap(
                initialCenter = explore.center,
                initialZoom = explore.zoom,
                cameraRequest = explore.cameraRequest,
                pois = explore.pois,
                highlightedTrail = explore.highlightedTrail,
                start = state.startCoords,
                destination = state.destinationCoords,
                startLabel = stringResource(R.string.marker_start),
                destinationLabel = stringResource(R.string.marker_destination),
                onViewportChanged = exploreViewModel::onViewportChanged,
                onPoiClick = exploreViewModel::onPoiClicked,
                onLongPress = exploreViewModel::onLongPress,
                modifier = Modifier.fillMaxSize(),
            )

            // --- Avisos sobre el mapa (arriba) ---
            Column(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = 28.dp, start = 12.dp, end = 64.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (explore.isLoading || explore.isResolving) LinearProgressIndicator(Modifier.fillMaxWidth())
                val notice = when {
                    explore.zoomTooLow -> stringResource(R.string.explore_zoom_in)
                    explore.poisUnavailable -> stringResource(R.string.explore_pois_unavailable)
                    else -> stringResource(R.string.explore_hint)
                }
                MapNotice(notice)
            }

            // --- Botones flotantes (derecha) ---
            Column(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 28.dp, end = 12.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SmallFloatingActionButton(onClick = ::onMyLocationClick) {
                    Icon(Icons.Filled.LocationOn, contentDescription = stringResource(R.string.action_my_location))
                }
            }
            AssistChip(
                onClick = { exploreViewModel.showTrailList(true) },
                label = { Text(stringResource(R.string.action_trails_here, explore.trails.size)) },
                // Siempre activo: si estuviera desactivado, el toque "atravesaría" el chip y movería el mapa.
                // Sin senderos, el diálogo ya explica que no hay ninguno.
                colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 84.dp),
            )
        }
    }

    // --- Diálogos ---
    if (showDatePicker) {
        RouteDatePickerDialog(
            initialIso = state.date,
            onDismiss = { showDatePicker = false },
            onConfirm = { millis ->
                viewModel.onDateSelected(millis)
                showDatePicker = false
            },
        )
    }

    if (explore.showTrailList) {
        TrailListDialog(
            trails = explore.trails,
            onSelect = exploreViewModel::onTrailSelected,
            onDismiss = { exploreViewModel.showTrailList(false) },
        )
    }

    explore.pending?.let { pending ->
        PickDialog(
            pending = pending,
            onUseAsStart = { place ->
                viewModel.onStartPicked(place)
                exploreViewModel.clearPending()
            },
            onUseAsDestination = { place ->
                viewModel.onDestinationPicked(place)
                exploreViewModel.clearPending()
            },
            onFollowTrail = { pick, trailName ->
                viewModel.onTrailPicked(pick, trailName)
                exploreViewModel.clearPending()
                scope.launch { sheetState.bottomSheetState.expand() }  // enseñar el formulario ya relleno
            },
            onDismiss = exploreViewModel::clearPending,
        )
    }
}

/** Contenido de la hoja: cabecera (visible plegada) + formulario completo (al desplegar). */
@Composable
private fun FormSheetContent(
    state: TravelDiaryUiState,
    viewModel: TravelDiaryViewModel,
    onOpenDatePicker: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()                       // el teclado no tapa el campo de notas
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // ---- Cabecera: lo que se ve con la hoja plegada ----
        PlaceLine("🟢", state.startPoint.ifBlank { stringResource(R.string.summary_start_none) })
        PlaceLine("🏁", state.destination.ifBlank { stringResource(R.string.summary_destination_none) })

        state.calcError?.let {
            Text(stringResource(it.messageRes()), color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = viewModel::calculateRoute,
            enabled = state.isFormValid && !state.isCalculating,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            if (state.isCalculating) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.action_calculating))
            } else {
                Text(stringResource(R.string.action_calculate))
            }
        }
        if (!state.isFormValid) {
            Text(
                stringResource(R.string.sheet_complete_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(Modifier.padding(vertical = 4.dp))

        // ---- Formulario completo ----
        RequiredTextField(
            value = state.routeName,
            onValueChange = viewModel::onRouteNameChanged,
            label = stringResource(R.string.label_route_name),
            errorRes = state.routeNameError,
        )
        RequiredTextField(
            value = state.startPoint,
            onValueChange = viewModel::onStartPointChanged,
            label = stringResource(R.string.label_start_point),
            errorRes = state.startPointError,
            helper = stringResource(if (state.startCoords != null) R.string.helper_from_map else R.string.helper_place),
        )
        RequiredTextField(
            value = state.destination,
            onValueChange = viewModel::onDestinationChanged,
            label = stringResource(R.string.label_destination),
            errorRes = state.destinationError,
            helper = stringResource(if (state.destinationCoords != null) R.string.helper_from_map else R.string.helper_place),
        )

        SectionTitle(stringResource(R.string.label_route_type))
        ChipRow(
            options = RouteType.entries,
            selected = state.routeType,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::onRouteTypeSelected,
        )

        SectionTitle(stringResource(R.string.label_difficulty))
        ChipRow(
            options = Difficulty.entries,
            selected = state.difficulty,
            label = { stringResource(it.labelRes()) },
            onSelect = viewModel::onDifficultySelected,
        )

        OutlinedTextField(
            value = state.budgetText,
            onValueChange = viewModel::onBudgetChanged,
            label = { Text(stringResource(R.string.label_budget)) },
            suffix = { Text("€") },
            isError = state.budgetError != null,
            supportingText = { state.budgetError?.let { Text(stringResource(it)) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        // Un TextField readOnly no recibe onClick; escuchamos su interactionSource y abrimos el diálogo al soltar.
        val dateInteraction = remember { MutableInteractionSource() }
        LaunchedEffect(dateInteraction) {
            dateInteraction.interactions.collect { if (it is PressInteraction.Release) onOpenDatePicker() }
        }
        OutlinedTextField(
            value = state.date?.let(DateUtils::isoToDisplay) ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.label_date)) },
            trailingIcon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
            supportingText = { Text(stringResource(R.string.helper_date, DateUtils.FORECAST_DAYS)) },
            interactionSource = dateInteraction,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = state.isSolo, onValueChange = viewModel::onSoloChanged, role = Role.Switch)
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.label_solo), modifier = Modifier.weight(1f))
            Switch(checked = state.isSolo, onCheckedChange = null)
        }

        OutlinedTextField(
            value = state.notes,
            onValueChange = viewModel::onNotesChanged,
            label = { Text(stringResource(R.string.label_notes)) },
            minLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            stringResource(R.string.explore_attribution),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlaceLine(icon: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(icon)
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
    }
}

/** Cartelito semitransparente sobre el mapa. */
@Composable
private fun MapNotice(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        shape = MaterialTheme.shapes.small,
        tonalElevation = 2.dp,
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
    }
}

/**
 * Menú "Elegir rol" al tocar algo en el mapa.
 * - Cima / refugio / punto del mapa: usar como inicio o como destino.
 * - Sendero: seguirlo entero (rellena inicio y destino a la vez).
 */
@Composable
private fun PickDialog(
    pending: PendingPick,
    onUseAsStart: (PickedPlace) -> Unit,
    onUseAsDestination: (PickedPlace) -> Unit,
    onFollowTrail: (dam2.mmo.rutapp.model.TrailPick, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val unnamed = stringResource(R.string.poi_unnamed)
    // Para cada tipo calculamos título, subtítulo y el lugar (si se puede usar como inicio/destino)
    val (title, subtitle, place) = when (pending) {
        is PendingPick.PoiPick -> {
            val poi = pending.poi
            val typeLabel = stringResource(poi.type.labelRes())
            val name = poi.name ?: "$typeLabel ($unnamed)"
            val sub = poi.ele?.let { stringResource(R.string.poi_subtitle_ele, typeLabel, it.roundToInt()) } ?: typeLabel
            Triple(name, sub, PickedPlace(name, poi.point))
        }
        is PendingPick.PointPick -> Triple(pending.place.name, stringResource(R.string.pick_point_subtitle), pending.place)
        is PendingPick.TrailChoice -> {
            val trail = pending.trail
            val sub = pending.pick?.let { stringResource(R.string.pick_trail_ends, it.start.name, it.end.name) }
                ?: stringResource(R.string.pick_trail_no_geometry)
            Triple(listOfNotNull(trail.ref, trail.name).distinct().joinToString(" · "), sub, null)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(subtitle) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (place != null) {
                    TextButton(onClick = { onUseAsStart(place) }) { Text(stringResource(R.string.pick_use_as_start)) }
                    TextButton(onClick = { onUseAsDestination(place) }) { Text(stringResource(R.string.pick_use_as_destination)) }
                }
                if (pending is PendingPick.TrailChoice && pending.pick != null) {
                    TextButton(onClick = { onFollowTrail(pending.pick, pending.trail.name) }) { Text(stringResource(R.string.pick_follow_trail)) }
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

/** Lista de senderos marcados que pasan por la zona visible (Waymarked Trails). */
@Composable
private fun TrailListDialog(trails: List<HikingTrail>, onSelect: (HikingTrail) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.trails_title)) },
        text = {
            if (trails.isEmpty()) {
                Text(stringResource(R.string.trails_empty))
            } else {
                // heightIn: la lista puede ser larga; dentro de un diálogo hay que limitar su altura
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(trails, key = { it.id }) { trail ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(trail) }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(trail.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                listOfNotNull(trail.ref, stringResource(trail.group.labelRes())).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** OutlinedTextField obligatorio con el patrón isError + supportingText de FormularisCompose. */
@Composable
private fun RequiredTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    errorRes: Int?,
    helper: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = errorRes != null,
        // Con isError = true, Material pinta supportingText en color de error automáticamente
        supportingText = {
            when {
                errorRes != null -> Text(stringResource(errorRes))
                helper != null -> Text(helper)
            }
        },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
}

/**
 * Fila de FilterChip de selección ÚNICA (genérica: sirve para RouteType y Difficulty).
 * Un FilterChip no sabe que es "único": lo conseguimos marcando solo el que coincide con selected.
 */
@Composable
private fun <T> ChipRow(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val isSelected = option == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                leadingIcon = if (isSelected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
            )
        }
    }
}

/**
 * DatePickerDialog de Material 3 limitado a los días con previsión (hoy .. hoy+15).
 * SelectableDates decide qué días se pueden pulsar: así es imposible elegir una fecha sin datos de Open-Meteo.
 */
@Composable
private fun RouteDatePickerDialog(initialIso: String?, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialIso?.let(DateUtils::isoToMillis) ?: DateUtils.todayUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = DateUtils.isWithinForecast(utcTimeMillis)
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { pickerState.selectedDateMillis?.let(onConfirm) ?: onDismiss() },
                enabled = pickerState.selectedDateMillis != null,
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = pickerState)
    }
}
