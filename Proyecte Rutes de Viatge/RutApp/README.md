# RutApp · Diario de rutas de montaña

App Android (Kotlin + Jetpack Compose) para planificar y documentar **rutas de senderismo y alpinismo por Europa**. Es mi versión del proyecto *"Diari de Viatges / Crònica de Ruta"* de DAM2. En lugar de viajes genéricos, registra rutas de montaña: calcula el camino real a pie, superpone la previsión meteorológica sobre el mapa y guarda la crónica en el almacenamiento interno y en el externo.

## Capturas

| Mapa de exploración (pantalla 1) | Senderos marcados de la zona | Formulario (hoja inferior) |
|:---:|:---:|:---:|
| ![Mapa de exploración](docs/capturas/01_mapa_exploracion.jpg) | ![Senderos de la zona](docs/capturas/02_senderos_zona.jpg) | ![Formulario](docs/capturas/03_formulario.jpg) |

> Las capturas del **mapa con la previsión** y de la **postal** (pantallas 2 y 3) se añadirán cuando la clave de OpenRouteService esté configurada: sin ella no se puede calcular la ruta (ver *Cómo ejecutarla*).

## Funcionalidades

- **Pantalla 1: mapa + formulario.** Mapa topográfico a pantalla completa para descubrir rutas aunque no se conozcan los nombres de los sitios. Se pueden usar:
  - los **senderos marcados** (GR, PR, SL…), dibujados sobre el mapa. Al elegir uno de la lista, se resalta y rellena inicio y destino;
  - las **cimas ⛰️, refugios 🏠 e inicios de sendero 🚩**, que se pueden tocar para usarlos como inicio o destino;
  - la **pulsación larga** en cualquier punto;
  - la **ubicación del usuario** (permiso aproximado).

  El formulario va en una hoja inferior deslizable: nombre, inicio, destino, tipo de actividad (Senderismo/Alpinismo), dificultad (Fácil/Moderada/Exigente), presupuesto, fecha, "en solitario" y notas. Se valida en tiempo real.
- **Pantalla 2: mapa de la ruta.** El camino real a pie (OpenRouteService, perfil *foot-hiking*) aparece resaltado y **coloreado por tramos según el riesgo meteorológico** (verde, ámbar o rojo). Lleva marcadores con el tiempo de varios puntos: inicio, destino, punto más alto e intermedios. Al tocar un marcador se ve el detalle por horas: temperatura, lluvia, viento y rachas, isoterma de 0 °C, nieve, visibilidad, nubes, UV, y salida y puesta del sol.
- **Pantalla 3: postal / crónica.** Tarjeta visual con el destino destacado, una insignia según la dificultad, distancia, desnivel, presupuesto, tiempo y relato. Desde aquí se puede:
  - **exportar** la crónica (`.md`) o el track (`.gpx`) a la carpeta que elija el usuario;
  - **compartir** el texto o el GPX con otras apps (WhatsApp, correo, Wikiloc, Komoot…).
- **Histórico** de rutas guardado en el móvil, que se carga al abrir la app.
- **Configuración**:
  - dos temas, *Verde montaña* y *Alpino*, cada uno en claro, oscuro o el del sistema;
  - idioma **catalán, castellano o inglés**, independiente del idioma del móvil.

## Cómo ejecutarla

1. Abrir la carpeta `RutApp/` con Android Studio.
2. Conseguir una clave gratuita en [openrouteservice.org](https://openrouteservice.org/dev/#/signup) y añadirla a `local.properties`:
   ```properties
   ORS_API_KEY=tu_clave
   ```
   `local.properties` está en el `.gitignore`, así que la clave **no se sube a GitHub**. Gradle la convierte en `BuildConfig.ORS_API_KEY`.
3. Ejecutar en un emulador o en un móvil (minSdk 24). Desde la terminal:
   ```bash
   ./gradlew installDebug        # instalar
   ./gradlew testDebugUnitTest   # tests de la lógica (GeoUtils, WeatherRisk, DateUtils)
   ```

Open-Meteo, Waymarked Trails, Overpass y los mapas de OpenTopoMap no necesitan clave.

## Arquitectura MVVM

La app separa **qué datos hay** (Model), **qué se hace con ellos** (ViewModel) y **cómo se ven** (View). Cada capa solo habla con la de al lado:

```mermaid
flowchart LR
    subgraph View["View (Compose)"]
        FS[FormScreen<br/>mapa + formulario]
        MS[MapScreen]
        PS[PostalScreen]
        HS[HistoryScreen]
    end
    subgraph VM["ViewModel"]
        TVM[TravelDiaryViewModel<br/>StateFlow&lt;TravelDiaryUiState&gt;]
        EVM[ExploreViewModel]
    end
    subgraph Data["Model / datos"]
        RR[RouteRepository<br/>ORS + Open-Meteo]
        ER[ExploreRepository<br/>Overpass + Waymarked Trails]
        SR[StorageRepository<br/>filesDir + SAF]
    end
    FS -- eventos --> TVM
    FS -- eventos --> EVM
    MS & PS & HS -- eventos --> TVM
    TVM -- estado --> FS & MS & PS & HS
    EVM -- estado --> FS
    TVM --> RR & SR
    EVM --> ER
```

- **Model** (`model/`): `data class` **inmutables** y `@Serializable`. Por ejemplo, `RouteEntry`, que es la ruta del enunciado ampliada con el track, el desnivel y la previsión, o `TrackPoint` y `WeatherSample`. No conocen Android ni Compose.
- **ViewModel** (`ui/TravelDiaryViewModel.kt`): guarda el estado en un `MutableStateFlow` **privado** y lo expone como `StateFlow` de solo lectura con `.asStateFlow()`. Cada cambio crea una copia nueva con `.update { it.copy(...) }`; nunca se modifica el objeto. Aquí están las reglas de validación (`requiredError`, `budgetError`, `isFormValid`) y las llamadas a los repositorios dentro de `viewModelScope`.
- **View** (`ui/screens/`): los composables solo **leen** el estado con `collectAsStateWithLifecycle()` y **avisan** al ViewModel (`onRouteNameChanged`, `calculateRoute`…). No guardan datos del formulario en `remember`, así que se conservan al girar la pantalla.
- **Repositorios** (`data/`): esconden de dónde vienen los datos (HTTP, ficheros). Los crea una sola vez el `AppContainer`, y los ViewModels los reciben por el constructor mediante una `Factory`.

**Paso de datos entre pantallas:** el `TravelDiaryViewModel` se crea a nivel de Activity, en `AppNavHost`, y lo **comparten** Formulario, Mapa, Postal e Histórico. Así la ruta, con miles de puntos, no viaja en los argumentos de navegación. Las rutas de navegación son objetos `@Serializable` (Navigation Compose con rutas tipadas).

## Almacenamiento interno vs externo

| | **Interno**: `context.filesDir` | **Externo**: Storage Access Framework |
|---|---|---|
| Qué guarda RutApp | El histórico `diari_viatges.json` | La crónica `.md` y el track `.gpx` exportados |
| Dónde | `/data/data/dam2.mmo.rutapp/files/` | La carpeta que elija el usuario (Documentos, Descargas…) |
| Quién lo ve | Solo la app. Ni el usuario ni otras apps | El usuario (app Archivos) y cualquier app |
| Permisos | Ninguno | Ninguno: el usuario elige el sitio en el selector del sistema y la app solo recibe una `Uri` |
| Código | `File(context.filesDir, …).writeText(json)` | `rememberLauncherForActivityResult(CreateDocument("text/plain"))` → `contentResolver.openOutputStream(uri)` |
| **Si se desinstala la app** | **Se borra** junto con la app | **Se queda** en el móvil |

**En pocas palabras:** el interno es el "cajón privado" de la app, perfecto para el histórico, que solo tiene sentido dentro de ella. El externo es para lo que el usuario quiere **llevarse**: una crónica o un GPX que debe seguir ahí aunque borre la app.

RutApp usa además un tercer sitio: **`cacheDir/shared/`** para el `.gpx` temporal de "Compartir". Se expone con `FileProvider`, porque compartir un `file://` directo lanza `FileUriExposedException`, y Android puede limpiarlo solo.

Detalles de implementación (`data/StorageRepository.kt`):
- Todo se ejecuta con `withContext(Dispatchers.IO)` para no bloquear la interfaz.
- Un `Mutex` evita que dos guardados seguidos escriban el JSON a la vez.
- Los *streams* se cierran con `.use { }`, aunque haya error.
- El *launcher* de `CreateDocument` vive en la Vista (`PostalScreen`), porque necesita la Activity, pero la escritura la hace el ViewModel con el repositorio.

## Conceptos nuevos

| Concepto | Dónde | Para qué |
|---|---|---|
| `OutlinedTextField` con `isError` + `supportingText` | `FormScreen.kt` | Mensajes de error en tiempo real (patrón de *FormularisCompose*) |
| `FilterChip` de selección única | `FormScreen.kt` (`ChipRow`) | Tipo de actividad y dificultad |
| `DatePickerDialog` + `SelectableDates` | `FormScreen.kt` | Fecha limitada a los 16 días con previsión |
| `Switch` en una fila `toggleable` | `FormScreen.kt` | "Ruta hecha en solitario"; se puede tocar toda la fila |
| `BottomSheetScaffold` | `FormScreen.kt` | Formulario deslizable sobre el mapa |
| `ActivityResultContracts.CreateDocument` | `PostalScreen.kt` | Exportar con SAF |
| `Intent.ACTION_SEND` + `FileProvider` | `PostalScreen.kt`, `StorageRepository.kt` | Compartir texto y GPX con otras apps |
| `RequestPermission` + `LocationManager` | `FormScreen.kt`, `LocationHelper.kt` | Centrar el mapa en el usuario |
| Serialización JSON (`kotlinx.serialization`) | `model/`, `AppJson` | Histórico en `filesDir` y respuestas de las APIs |
| Cliente HTTP Ktor | `data/remote/` | Llamadas a OpenRouteService, Open-Meteo, Overpass y Waymarked Trails |
| Corrutinas (`async`, `withContext`, `Mutex`) | Repositorios | Geocodificar inicio y destino en paralelo y E/S fuera del hilo principal |
| osmdroid dentro de Compose (`AndroidView`) | `ui/map/` | Mapas de OpenStreetMap sin clave, capas y marcadores |
| Navigation Compose con rutas tipadas | `ui/navigation/AppNavHost.kt` | Formulario → Mapa → Postal |
| `AppCompatDelegate.setApplicationLocales` | `SettingsViewModel.kt` | Idioma propio de la app (`values/`, `values-ca/`, `values-en/`) |

Todo el código está comentado en castellano: qué hace cada bloque y por qué se ha hecho así.

## APIs y atribuciones

- Rutas a pie y geocodificación: **[openrouteservice.org](https://openrouteservice.org)**, con datos © OpenStreetMap.
- Previsión meteorológica: **[Open-Meteo.com](https://open-meteo.com)** (CC BY 4.0).
- Senderos marcados: **[Waymarked Trails](https://hiking.waymarkedtrails.org)** (datos © OpenStreetMap, CC BY-SA).
- Cimas y refugios: **[Overpass API](https://overpass-api.de)** (OpenStreetMap).
- Mapa base: **© OpenStreetMap contributors, SRTM · OpenTopoMap** (CC BY-SA).

## Limitaciones conocidas

- La previsión solo llega a **16 días**. Por eso el calendario no deja elegir fechas posteriores.
- Los servidores públicos de **Overpass** se saturan a menudo. Cuando pasa, la app lo avisa y siguen funcionando los senderos y la pulsación larga.
- En los senderos de gran recorrido (GR, europeos) no se descarga el trazado, porque pesa varios megas. Se usan los lugares de su itinerario como inicio y destino.
- La **duración** es la estimación de OpenRouteService y en montaña suele quedarse corta.
- Los **niveles de riesgo** son umbrales orientativos (`domain/WeatherRisk.kt`), no un parte oficial. Antes de salir hay que consultar siempre la previsión oficial de montaña.
