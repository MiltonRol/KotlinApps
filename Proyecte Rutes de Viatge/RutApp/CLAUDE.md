# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Qué es

**RutApp**: práctica de DAM2 "Diari de Viatges / Crònica de Ruta", adaptada a **senderismo y alpinismo en Europa**. App Android (Jetpack Compose + MVVM): primera página = mapa de exploración (cimas, refugios, senderos marcados, pulsación larga) con el formulario en una hoja inferior → ruta a pie real (OpenRouteService) → mapa con la ruta resaltada y la previsión meteorológica superpuesta (Open-Meteo) → postal/crónica. Histórico en almacenamiento interno (JSON), exportación por SAF y compartir con otras apps (texto + GPX).

El enunciado y los apuntes de referencia están en la carpeta padre (`../*.docx`, en catalán): `ProjecteRutesDeViatge.docx` (requisitos y criterios de evaluación), `FormularisCompose.docx` (patrón de formulario), `Storage-InternExtern.docx` (filesDir vs SAF), `Git-GitHub-VSCode-Android-IA.docx`. Para leerlos: `unzip -p ../<f>.docx word/document.xml` y quitar etiquetas.

## Comandos (desde `RutApp/`)

```
./gradlew assembleDebug                 # compilar APK debug
./gradlew installDebug                  # instalar en emulador/dispositivo (AVDs: Pixel_10_Pro, Pixel_Tablet)
./gradlew testDebugUnitTest             # tests JVM (app/src/test)
./gradlew testDebugUnitTest --tests "dam2.mmo.rutapp.GeoUtilsTest"   # una clase de test
./gradlew connectedAndroidTest          # tests instrumentados (emulador arrancado)
./gradlew lint
```

**Clave API**: `local.properties` debe tener `ORS_API_KEY=...` (gratis en openrouteservice.org). `app/build.gradle.kts` la lee y la expone como `BuildConfig.ORS_API_KEY`; sin ella la app muestra `RouteError.MISSING_API_KEY`. Nunca ponerla en código ni en ficheros versionados. Open-Meteo no necesita clave.

Dependencias en `gradle/libs.versions.toml` (Ktor 3.3.3 + OkHttp, kotlinx.serialization 1.9.0, Navigation 2.9.8, osmdroid 6.1.20, AppCompat 1.7.1). Kotlin 2.2.10 / AGP 9.4.1 (Kotlin integrado en AGP, no hay plugin `kotlin-android`). Añadir siempre vía catálogo.

## Arquitectura

Paquete `dam2.mmo.rutapp`. Flujo de dependencias: `RutApplication` crea **un** `di/AppContainer` (un solo `HttpClient`, repositorios) → los ViewModels lo reciben por su `Factory` (`APPLICATION_KEY`).

- `model/`: datos inmutables `@Serializable` sin Android (`RouteEntry`, `TrackPoint`, `WeatherSample`, `HourlyWeather`, enums). `RouteEntry` guarda también track y previsión, para reabrir desde el histórico sin llamar a las APIs.
- `domain/`: lógica pura testeable en JVM: `GeoUtils` (haversine, km acumulados, elección de ≤8 puntos de previsión: inicio, destino, punto más alto e intermedios), `WeatherRisk` (umbrales → `RiskLevel` evaluando el peor valor en horas de luz), `DateUtils` (sin java.time porque minSdk 24; todo en UTC como el DatePicker; previsión limitada a 16 días).
- `data/remote/`: `OrsApi` (geocode limitado a la bbox de Europa + directions `foot-hiking/geojson` con `elevation`), `OpenMeteoApi`. `data/RouteRepository` orquesta y traduce errores HTTP a `RouteError`. `data/StorageRepository`: histórico `filesDir/diari_viatges.json` (con `Mutex`), `writeToUri` (SAF), ficheros para compartir en `cacheDir/shared` vía `FileProvider`. `data/SettingsRepository`: tema en SharedPreferences.
- `ui/`: `TravelDiaryViewModel` **único y compartido** por Formulario, Mapa, Postal e Histórico (se crea en `AppNavHost` fuera de los destinos, así su dueño es la Activity); así viajan los datos entre pantallas, no por argumentos. Estado único `TravelDiaryUiState`; errores como `@StringRes Int`; la navegación al mapa tras calcular es un flag de estado (`navigateToMap`) que consume `FormScreen`. `Labels.kt` traduce enums a textos y colores (el modelo no conoce `R`).
- **Exploración (primera página)**: `FormScreen` es un `BottomSheetScaffold`: `ui/map/ExploreMap` a pantalla completa y el formulario en la hoja. `ExploreViewModel` (también a nivel de Activity) guarda cámara, marcas y el `PendingPick` (menú "usar como inicio/destino" o "seguir sendero"); la Vista hace de pegamento y llama a `TravelDiaryViewModel.onStartPicked/onDestinationPicked/onTrailPicked`. Un lugar elegido en el mapa lleva coordenadas (`startCoords`/`destinationCoords`) y no se geocodifica; editar el texto las borra. Un sendero elegido añade `viaPoints` (25/50/75 %) para que ORS lo siga. Fuentes: `OverpassApi` (cimas/refugios/trailheads, con 3 servidores de respaldo, solo a zoom ≥ 12, caché por zona en `ExploreRepository`), `WaymarkedTrailsApi` (lista de senderos y trazado; capa de teselas transparente `tile.waymarkedtrails.org/hiking`), `OrsApi.reverseGeocode` (nombre en la pulsación larga; sin clave se usan coordenadas). Ubicación: `LocationHelper` (LocationManager, permiso COARSE pedido en `FormScreen`; si se deniega, el mapa empieza en Núria).
- `ui/navigation/AppNavHost`: rutas tipadas `@Serializable object`. Flujo lineal Form → Map → Postal; Histórico y Configuración desde la TopAppBar. "Generar postal" guarda en el histórico (upsert por id).
- `ui/map/RouteMap`: `MapView` de osmdroid en `AndroidView` (OpenTopoMap), casing oscuro + tramos coloreados por el riesgo de la muestra más cercana en km, marcadores dibujados con Canvas (`WeatherBadge`). Ciclo de vida del MapView enganchado con `LifecycleEventObserver`; `RutApplication` configura el User-Agent y la caché de osmdroid.
- **SAF**: los `rememberLauncherForActivityResult(CreateDocument(...))` viven en `PostalScreen`; la escritura la hace el ViewModel → repositorio en `Dispatchers.IO`.

## Trampas conocidas

- Overpass público va saturado a menudo (502/504/429): es normal ver el aviso "servidor de cimas saturado"; senderos y pulsación larga no dependen de él. No subir la frecuencia de consultas.
- Waymarked Trails trabaja en **Web Mercator** (metros): `GeoUtils.lonToMercatorX/latToMercatorY` y vuelta. Para GR/europeos (`TrailGroup.NAT/INT`) no se descarga el trazado (megas); se usa el itinerario.
- osmdroid: `animateTo` en saltos largos se queda a medias → `ExploreMap` salta sin animar si son > 50 km. `MapEventsOverlay` va el primero de la lista para que los marcadores reciban el toque antes.
- Un chip desactivado deja pasar el toque al `MapView` de debajo: los botones sobre el mapa van siempre activos.

- Open-Meteo devuelve **array** con varias coordenadas y **objeto** con una → se decodifica como `JsonElement`.
- ORS responde `application/geo+json`: está registrado en `ContentNegotiation` además de JSON.
- `AppJson` necesita `encodeDefaults = true` o no se envía `elevation: true` a ORS.
- Coordenadas en GeoJSON: `[lon, lat, ele]`. Formatear números con `Locale.US` (en es/ca saldría coma decimal).
- Idioma propio de la app (es por defecto en `values/`, `values-ca/`, `values-en/`): `AppCompatDelegate.setApplicationLocales`, por eso `MainActivity` es `AppCompatActivity` y el tema XML hereda de `Theme.AppCompat`; el manifest tiene `AppLocalesMetadataHolderService` (autoStoreLocales) y `locales_config.xml`. Al añadir un texto, ponerlo en los **tres** `strings.xml` (apóstrofos catalanes escapados `\'`).
- Temas: `ThemeFamily` (Verde montaña / Alpino) × `DarkMode` en `ui/theme/`; sin dynamic color.

## Entrega (enunciado)

Repo público `Android-DiariViatges-Storage`, commits por funcionalidad (el `.gitignore` del repo está en la carpeta padre). README con MVVM aplicado, capturas, comparativa interno (`filesDir`, se borra al desinstalar) vs externo (SAF, persiste) y conceptos nuevos. Peso: formulario 25 %, MVVM+navegación 25 %, storage interno 20 %, externo 20 %, Git/README 10 %.
