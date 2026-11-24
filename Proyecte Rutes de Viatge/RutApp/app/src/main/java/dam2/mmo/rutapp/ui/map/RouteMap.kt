package dam2.mmo.rutapp.ui.map

import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dam2.mmo.rutapp.domain.GeoUtils
import dam2.mmo.rutapp.domain.WeatherRisk
import dam2.mmo.rutapp.model.RiskLevel
import dam2.mmo.rutapp.model.TrackPoint
import dam2.mmo.rutapp.model.WeatherSample
import dam2.mmo.rutapp.ui.WeatherCodes
import dam2.mmo.rutapp.ui.color
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.ScaleBarOverlay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Mapa topográfico (OpenTopoMap) con:
 *  1) la ruta resaltada: una línea oscura ancha de "borde" + encima tramos coloreados por riesgo,
 *  2) un marcador por punto de previsión con emoji + temperatura (pulsarlo llama a onSampleClick).
 *
 * osmdroid es una View clásica: la metemos en Compose con AndroidView.
 */
@Composable
fun RouteMap(
    track: List<TrackPoint>,
    samples: List<WeatherSample>,
    onSampleClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // rememberUpdatedState: los listeners de los marcadores se crean una vez; así siempre llaman al lambda más reciente.
    val currentOnSampleClick = rememberUpdatedState(onSampleClick)

    // La MapView se crea UNA vez (remember) y se reutiliza en cada recomposición.
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.OpenTopo)     // curvas de nivel: lo útil para montaña
            setMultiTouchControls(true)                   // zoom con dos dedos
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
            minZoomLevel = 4.0
            maxZoomLevel = 17.0                           // OpenTopoMap no tiene más detalle
        }
    }

    // La MapView necesita saber cuándo la pantalla se pausa/reanuda (para parar descargas y sensores)
    // y liberarse al salir (onDetach), o tendríamos fugas de memoria.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    // Dibujar capas solo cuando cambian los datos (no en cada recomposición, que reharía el zoom).
    LaunchedEffect(mapView, track, samples) {
        mapView.overlays.clear()
        if (track.isEmpty()) return@LaunchedEffect

        val geoPoints = track.map { GeoPoint(it.lat, it.lon) }
        val density = context.resources.displayMetrics.density

        // 1a) "Borde" oscuro debajo: hace que la ruta destaque sobre cualquier color del mapa
        mapView.overlays += Polyline(mapView).apply {
            setPoints(geoPoints)
            outlinePaint.color = android.graphics.Color.argb(200, 20, 20, 20)
            outlinePaint.strokeWidth = 10 * density
            outlinePaint.strokeCap = Paint.Cap.ROUND
            infoWindow = null                           // sin globo al pulsar la línea
        }

        // 1b) Tramos coloreados: cada punto del track toma el riesgo de la muestra de tiempo más cercana (en km)
        val cum = GeoUtils.cumulativeKm(track)
        fun riskAt(km: Double): RiskLevel =
            samples.minByOrNull { abs(it.distanceKm - km) }?.risk ?: RiskLevel.SIN_DATOS

        var segmentStart = 0
        var segmentRisk = riskAt(cum[0])
        for (i in 1 until track.size) {
            val risk = riskAt(cum[i])
            if (risk != segmentRisk || i == track.lastIndex) {
                // El tramo termina en i (comparte punto con el siguiente para que no queden huecos)
                mapView.overlays += Polyline(mapView).apply {
                    setPoints(geoPoints.subList(segmentStart, i + 1))
                    outlinePaint.color = segmentRisk.color().toArgb()
                    outlinePaint.strokeWidth = 6 * density
                    outlinePaint.strokeCap = Paint.Cap.ROUND
                    infoWindow = null
                }
                segmentStart = i
                segmentRisk = risk
            }
        }

        // 2) Marcadores de tiempo
        samples.forEachIndexed { index, sample ->
            val hour = WeatherRisk.representative(sample.hourly)
            val label = "${WeatherCodes.emoji(hour?.weatherCode)} ${hour?.temperature?.roundToInt()?.let { "$it°" } ?: "–"}"
            mapView.overlays += Marker(mapView).apply {
                position = GeoPoint(sample.point.lat, sample.point.lon)
                icon = mapBadge(context, label, sample.risk.color().toArgb())
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)   // el piquito toca el punto exacto
                setOnMarkerClickListener { _, _ ->
                    currentOnSampleClick.value(index)
                    true   // true = evento consumido: no abrir el globo por defecto de osmdroid
                }
            }
        }

        // Atribución obligatoria de los datos del mapa y barra de escala
        mapView.overlays += CopyrightOverlay(context)
        mapView.overlays += ScaleBarOverlay(mapView).apply { setAlignBottom(true) }

        // Encajar la ruta en pantalla. Si la vista aún no tiene tamaño, zoomToBoundingBox no sabría calcular
        // el zoom: esperamos a la primera medición.
        val box = BoundingBox.fromGeoPointsSafe(geoPoints)
        val zoomToRoute = { mapView.zoomToBoundingBox(box, false, (48 * density).toInt()) }
        if (mapView.isLaidOut) zoomToRoute() else mapView.addOnFirstLayoutListener { _, _, _, _, _ -> zoomToRoute() }
        mapView.invalidate()
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}
