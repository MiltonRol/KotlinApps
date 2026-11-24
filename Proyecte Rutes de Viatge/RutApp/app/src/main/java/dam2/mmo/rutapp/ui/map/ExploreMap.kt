package dam2.mmo.rutapp.ui.map

import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dam2.mmo.rutapp.data.remote.WaymarkedTrailsApi
import dam2.mmo.rutapp.domain.GeoUtils
import dam2.mmo.rutapp.model.MapViewport
import dam2.mmo.rutapp.model.Poi
import dam2.mmo.rutapp.model.PoiType
import dam2.mmo.rutapp.model.TrackPoint
import dam2.mmo.rutapp.ui.CameraRequest
import org.osmdroid.events.DelayedMapListener
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.TilesOverlay

/**
 * Mapa de la primera página para descubrir rutas sin saber nombres:
 *  - capa de senderos marcados de Waymarked Trails (teselas transparentes encima del topográfico),
 *  - marcadores de cimas, refugios e inicios de sendero (pulsables),
 *  - pulsación larga en cualquier punto,
 *  - banderas de inicio/destino elegidos y el sendero elegido resaltado.
 */
@Composable
fun ExploreMap(
    initialCenter: TrackPoint,
    initialZoom: Double,
    cameraRequest: CameraRequest?,
    pois: List<Poi>,
    highlightedTrail: List<List<TrackPoint>>,
    start: TrackPoint?,
    destination: TrackPoint?,
    startLabel: String,
    destinationLabel: String,
    onViewportChanged: (MapViewport) -> Unit,
    onPoiClick: (Poi) -> Unit,
    onLongPress: (TrackPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // Los listeners de osmdroid se crean una vez; rememberUpdatedState hace que llamen siempre al lambda actual
    val currentOnViewport = rememberUpdatedState(onViewportChanged)
    val currentOnPoiClick = rememberUpdatedState(onPoiClick)
    val currentOnLongPress = rememberUpdatedState(onLongPress)

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.OpenTopo)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)
            minZoomLevel = 4.0
            maxZoomLevel = 17.0
            controller.setZoom(initialZoom)
            controller.setCenter(GeoPoint(initialCenter.lat, initialCenter.lon))
        }
    }

    // Capa de senderos: es OTRO proveedor de teselas dibujado encima del mapa base.
    // Fondo transparente mientras carga; si no, taparía el mapa con cuadros grises.
    val trailsOverlay = remember {
        val source = XYTileSource("WaymarkedHiking", 1, 17, 256, ".png", arrayOf(WaymarkedTrailsApi.TILE_URL))
        TilesOverlay(MapTileProviderBasic(context, source), context).apply {
            loadingBackgroundColor = Color.TRANSPARENT
            loadingLineColor = Color.TRANSPARENT
        }
    }

    // Capa invisible que recibe la pulsación larga. Va la PRIMERA de la lista: osmdroid reparte los toques
    // de la última capa a la primera, así los marcadores (encima) tienen prioridad.
    val eventsOverlay = remember {
        MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?) = false
            override fun longPressHelper(p: GeoPoint?): Boolean {
                p?.let { currentOnLongPress.value(TrackPoint(it.latitude, it.longitude)) }
                return true
            }
        })
    }

    // Un icono por tipo, creado una vez y compartido por todos los marcadores (no 250 bitmaps iguales)
    val poiIcons = remember {
        mapOf(
            PoiType.CIMA to mapBadge(context, "⛰️", 0xFF6D4C41.toInt()),
            PoiType.REFUGIO to mapBadge(context, "🏠", 0xFF1565C0.toInt()),
            PoiType.INICIO_SENDERO to mapBadge(context, "🚩", 0xFF2E7D32.toInt()),
        )
    }

    // Ciclo de vida (igual que RouteMap) + aviso de la zona visible
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        fun report(): Boolean {
            val box = mapView.boundingBox
            val c = mapView.mapCenter
            currentOnViewport.value(
                MapViewport(box.latSouth, box.lonWest, box.latNorth, box.lonEast, mapView.zoomLevelDouble, TrackPoint(c.latitude, c.longitude)),
            )
            return true
        }
        // DelayedMapListener: espera 600 ms sin movimiento antes de avisar. Sin él, arrastrar el mapa
        // lanzaría decenas de peticiones por segundo.
        val mapListener = DelayedMapListener(object : MapListener {
            override fun onScroll(event: ScrollEvent?) = report()
            override fun onZoom(event: ZoomEvent?) = report()
        }, 600)
        mapView.addMapListener(mapListener)
        // Primera carga: en cuanto la vista tiene tamaño ya se puede calcular la zona visible
        if (mapView.isLaidOut) report() else mapView.addOnFirstLayoutListener { _, _, _, _, _ -> report() }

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
            mapView.removeMapListener(mapListener)
            mapView.onDetach()
        }
    }

    // Mover la cámara cuando el ViewModel lo pide (p. ej. al obtener la ubicación).
    // Solo se anima si el salto es corto: en saltos largos (otro país) la animación de osmdroid
    // se queda a medio camino con un zoom intermedio, así que ahí movemos de golpe.
    LaunchedEffect(cameraRequest?.id) {
        val request = cameraRequest ?: return@LaunchedEffect
        val target = GeoPoint(request.center.lat, request.center.lon)
        val current = TrackPoint(mapView.mapCenter.latitude, mapView.mapCenter.longitude)
        if (GeoUtils.haversineKm(current, request.center) < MAX_ANIMATED_JUMP_KM) {
            mapView.controller.animateTo(target, request.zoom, 800L)
        } else {
            mapView.controller.setZoom(request.zoom)
            mapView.controller.setCenter(target)
        }
    }

    // Redibujar capas cuando cambian los datos
    LaunchedEffect(pois, highlightedTrail, start, destination, startLabel, destinationLabel) {
        val density = context.resources.displayMetrics.density
        mapView.overlays.clear()
        mapView.overlays += eventsOverlay
        mapView.overlays += trailsOverlay

        // Sendero elegido: línea gruesa discontinua para distinguirla de la capa de senderos
        highlightedTrail.forEach { line ->
            mapView.overlays += Polyline(mapView).apply {
                setPoints(line.map { GeoPoint(it.lat, it.lon) })
                outlinePaint.color = 0xFFD81B60.toInt()
                outlinePaint.strokeWidth = 7 * density
                outlinePaint.strokeCap = Paint.Cap.ROUND
                outlinePaint.pathEffect = DashPathEffect(floatArrayOf(18 * density, 10 * density), 0f)
                infoWindow = null
            }
        }

        pois.forEach { poi ->
            mapView.overlays += Marker(mapView).apply {
                position = GeoPoint(poi.point.lat, poi.point.lon)
                icon = poiIcons.getValue(poi.type)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                setOnMarkerClickListener { _, _ ->
                    currentOnPoiClick.value(poi)
                    true
                }
            }
        }

        // Banderas de inicio y destino (encima de todo)
        listOf(start to "🟢 $startLabel", destination to "🏁 $destinationLabel").forEach { (point, label) ->
            if (point != null) {
                mapView.overlays += Marker(mapView).apply {
                    position = GeoPoint(point.lat, point.lon)
                    icon = mapBadge(context, label, 0xFF212121.toInt())
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    setOnMarkerClickListener { _, _ -> true }
                }
            }
        }

        // Atribución ARRIBA: la parte de abajo del mapa queda tapada por la hoja del formulario.
        // (Sin barra de escala aquí: arriba se solapaba con la atribución y abajo no se vería.)
        mapView.overlays += CopyrightOverlay(context).apply { setAlignBottom(false) }
        mapView.invalidate()
    }

    AndroidView(factory = { mapView }, modifier = modifier)
}

/** Distancia máxima (km) para mover la cámara con animación. */
private const val MAX_ANIMATED_JUMP_KM = 50.0
