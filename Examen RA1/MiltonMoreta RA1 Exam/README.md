# OllamaChat: chat con un servidor Ollama (MVVM + Compose + StateFlow)

App Android del **examen práctico RA1 de DAM2**: se escribe una pregunta, se envía a un servidor
**Ollama** propio con `POST /api/generate` y la respuesta aparece en un chat.

| Pensando | Respuesta | Ajustes |
|---|---|---|
| ![Pensant](docs/capturas/01_pensant.png) | ![Resposta](docs/capturas/02_resposta.png) | ![Ajustos](docs/capturas/03_ajustos.png) |

| Validación del servidor | Tema Verd oscuro en inglés |
|---|---|
| ![Servidor](docs/capturas/04_servidor_validacio.png) | ![Verd fosc](docs/capturas/05_verd_fosc_angles.png) |

## Requisitos del enunciado

| # | Requisito | Dónde está |
|---|---|---|
| 1 | Proyecto Compose, permiso `INTERNET`, `usesCleartextTraffic="true"` | `AndroidManifest.xml` |
| 2 | Campo de pregunta, botón «Pregunta» y zona de respuesta | `ui/PantallaChat.kt` |
| 3 | `POST /api/generate` fuera del hilo principal (`Dispatchers.IO`) | `data/OllamaRepository.kt` |
| 4 | Leer el campo `response` del JSON | `RespostaGenerate` en `OllamaRepository.kt` |
| 5 | Estado en un `ViewModel` con `StateFlow`; la UI solo lo muestra | `ui/OllamaViewModel.kt`, `ui/OllamaUiState.kt` |
| 6 | «Pensant...», botón deshabilitado y mensaje de error sin cerrar la app | `PantallaChat.kt` + `OllamaViewModel.preguntar()` |
| Opcional | Historial de preguntas y respuestas con `LazyColumn` | `CaixaXat` en `PantallaChat.kt` |

## Extras

- **3 idiomas**: catalán (por defecto), castellano e inglés, cambiables dentro de la app.
- **10 temas**: 5 paletas (Blau, Verd, Ambre, Violeta, Turquesa) × claro/oscuro, o según el sistema.
- **Accesibilidad**: contraste WCAG **AAA** (≥ 7:1) en los 10 temas; el color nunca es la única pista.
- **Servidor configurable** en Ajustos, con filtro y validación antes de conectar.
- **Preferencias guardadas** con DataStore (sobreviven a cerrar la app).
- **33 tests unitarios** (repositorio, validador del servidor y ViewModel).

## Tecnologías

| Pieza | Versión | Para qué |
|---|---|---|
| Kotlin | 2.5.0 | Lenguaje |
| AGP | 9.5.3 | Plugin de Android (Kotlin integrado) |
| Compose BOM | 2026.08.00 | UI con Material 3 |
| Lifecycle | 2.11.1 | `ViewModel`, `viewModel { }`, `collectAsStateWithLifecycle()` |
| Ktor Client (CIO) | 3.6.2 | Petición HTTP a Ollama + ContentNegotiation JSON |
| kotlinx.serialization | (con Ktor) | `@Serializable` para la petición y la respuesta |
| DataStore Preferences | 1.3.0 | Guardar idioma, tema y servidor |
| JUnit 4 + ktor-client-mock + coroutines-test | — | Tests sin red ni emulador |

> Compose BOM 2026.08 es el más nuevo que compila con la plataforma `android-37.0`.
> Los BOM 2026.11+ (Compose 1.13) exigen instalar `android-37.1` en el SDK Manager.

## Cómo ejecutarlo

1. **Ollama en el PC** con un modelo descargado:
   ```bash
   ollama list                     # el modelo configurado es qwen2.5-coder:latest
   ```
   Comprueba que responde abriendo `http://localhost:11434` en el navegador: «Ollama is running».
2. **Abrir el proyecto** en Android Studio y pulsar **Run** con el emulador (o un móvil por USB).
3. Escribir una pregunta y pulsar **Pregunta**.

### Por qué funciona `localhost`

Dentro del emulador, `localhost` es **el propio emulador**, no el PC. La tarea Gradle
`adbReverseOllama` (en `app/build.gradle.kts`) ejecuta antes de cada build:

```bash
adb reverse tcp:11434 tcp:11434
```

Así, lo que la app envía a `localhost:11434` del dispositivo sale por `localhost:11434` del PC.
Ollama no tiene que abrirse a la red (no hace falta `OLLAMA_HOST=0.0.0.0`).

> Si reinicias el emulador el túnel se pierde: vuelve a pulsar **Run**
> (o ejecuta el comando a mano).
>
> **10.0.2.2 no se usa**: comprobado en el emulador, las apps salen por la red wifi virtual
> y desde ahí `10.0.2.2:11434` da *timeout* (desde `adb shell` sí conecta).

### Otro servidor

**Ajustes → Servidor Ollama**: dirección (IP o nombre) y puerto.
Campos vacíos = `localhost:11434` (valores fijos en `ConfigOllama`).
Para una IP de la red local, arranca Ollama con `OLLAMA_HOST=0.0.0.0`.

### Tests

```bash
./gradlew :app:testDebugUnitTest
```

### Cómo leer los esquemas

Los nodos **amarillos** son el foco de cada esquema; los **grises** con borde discontinuo
son contexto; los **rojos** son errores o caminos que se evitan.

# Arquitectura MVVM

```mermaid
flowchart TD
    subgraph View
        APP["OllamaApp<br/>(Screen: conoce el ViewModel)"]:::foco
        CHAT["PantallaChat<br/>(Content: sin estado)"]:::foco
        DLG["DialegServidor<br/>(borrador en rememberSaveable)"]:::ctx
    end
    subgraph ViewModel
        VM["OllamaViewModel<br/>_estat: MutableStateFlow"]:::foco
        ST["OllamaUiState<br/>(una foto de la pantalla)"]:::ctx
    end
    subgraph Model
        REPO["OllamaRepository<br/>POST /api/generate"]:::foco
        PREFS["DataStorePreferencies"]:::ctx
        SRV["ServidorOllama<br/>(filtro + validación)"]:::ctx
    end
    OLLAMA[("Ollama<br/>localhost:11434")]:::ctx

    VM -->|"estat.collectAsStateWithLifecycle()"| APP
    APP -->|"estado baja"| CHAT
    CHAT -.->|"onPreguntar / onPreguntaChange suben"| APP
    DLG -.->|"onDesar(host, port)"| APP
    APP -.->|"eventos"| VM
    VM --> ST
    VM -->|"preguntar(prompt, url)"| REPO
    VM <-->|"Flow + guardar"| PREFS
    VM --> SRV
    REPO -->|"Ktor CIO en Dispatchers.IO"| OLLAMA

    classDef foco fill:#fff3c4,stroke:#d4a017,stroke-width:2px,color:#000
    classDef ctx fill:#f2f2f2,stroke:#aaa,stroke-dasharray:4 3,color:#666
```

| Capa | Archivo | Sabe | No sabe |
|---|---|---|---|
| Model | `data/OllamaRepository.kt` | URL, JSON, Ktor | Nada de pantallas |
| Model | `data/PreferenciesRepository.kt` | DataStore | Qué es un enum de UI (guarda texto) |
| Model | `data/ServidorOllama.kt` | Qué es una IP/puerto válido | Android y Compose |
| ViewModel | `ui/OllamaViewModel.kt` | Estado de la pantalla y eventos | `Context`, Compose |
| View | `ui/OllamaApp.kt` | Idioma, tema, barra superior | Ktor, DataStore |
| View | `ui/PantallaChat.kt` | Dibujar un `OllamaUiState` | Que existe un ViewModel |

## Estados de una pregunta

```mermaid
stateDiagram-v2
    [*] --> Llest
    Llest --> Carregant: preguntar()
    Carregant --> Llest: respuesta → historial + Mensaje
    Carregant --> Error: IOException (nadie responde)
    Carregant --> Error: ResponseException (4xx/5xx)
    Error --> Carregant: preguntar() otra vez<br/>(la pregunta vuelve al campo)
```

- **Carregant**: burbuja «Pensant…», campo y botón deshabilitados.
- **Error**: burbuja «⚠ Error» con el texto en el idioma actual; la app **no** se cierra.
- No hay `catch (e: Exception)`: también atraparía la `CancellationException` de una petición cancelada.

## Decisiones importantes

| Decisión | Por qué |
|---|---|
| `stream` sin valor por defecto en `PeticioGenerate` | kotlinx.serialization **no** escribe los valores por defecto: sin `"stream": false` Ollama respondería en trozos (NDJSON). Lo comprueba un test. |
| Un solo `HttpClient` (`object ClientHttp`) | Reutiliza conexiones; uno por petición es varias veces más lento. |
| `expectSuccess = true` | Un 404 (modelo inexistente) falla al momento como `ResponseException`, no como un error de JSON confuso. |
| El error es un `enum`, no un `String` | El ViewModel no conoce `Resources`: la View traduce el error al idioma actual. |
| Idioma con `ProveedorIdioma` (CompositionLocal) | Cambia al instante, sin AppCompat ni recrear la Activity. |
| Sin color dinámico de Android 12 | Sustituiría las paletas accesibles por los colores del fondo de pantalla. |
| Preferencias: DataStore como **fuente única de verdad** | Los eventos solo guardan; el estado llega por el `Flow`. Pantalla y disco no pueden discrepar. |

# Temas y accesibilidad

Los 10 esquemas (`ui/theme/Color.kt`) se generaron con **material-color-utilities**, la librería
que usa por dentro **Material Theme Builder**, a partir de 5 colores fuente y con
**contraste alto** (`contrastLevel = 1.0`).

| Nivel de contraste | Pareja texto/fondo más débil | WCAG |
|---|---|---|
| Estándar (0.0) | 5,47 : 1 | AA |
| **Alto (1.0) — el usado** | **8,96 : 1** | **AAA** |

- Se escriben **los 36 roles** de color: un rol omitido se queda con el color base sin avisar.
- **Daltonismo**: cada burbuja lleva etiqueta escrita («Tu», «Ollama», «⚠ Error»), lado y forma;
  los ajustes marcan la opción con un `RadioButton` (forma, no solo color).
- **Baja visión**: textos en `sp` (siguen el tamaño de letra del sistema), errores leídos por
  TalkBack (`liveRegion`), títulos de sección marcados como `heading()`.
- Los iconos de la barra de estado se eligen por la **luminancia** del color que tienen debajo.

# Idiomas

| Carpeta | Idioma |
|---|---|
| `values/` | **Catalán** (base, conjunto completo, `tools:locale="ca"`) |
| `values-es/` | Castellano |
| `values-en/` | Inglés |

`values` tiene que tener **todos** los nombres: una cadena que solo esté en `values-es`
compila pero revienta en ejecución en los otros idiomas.

# Servidor configurable

```mermaid
flowchart LR
    TECLA["Tecla"]:::ctx --> FILTRE["1. Filtro<br/>filtrarHost / filtrarPort"]:::foco
    FILTRE --> CAMP["Campo"]:::ctx
    CAMP --> VALID{"2. Validación"}:::foco
    VALID -->|"válido"| DESA["«Desa» habilitado"]:::ctx
    VALID -->|"error"| ERR["Error escrito +<br/>«Desa» deshabilitado"]:::bug
    DESA --> VM["ViewModel valida<br/>otra vez y guarda"]:::foco
    VM --> URL["urlServidor<br/>vacío → localhost:11434"]:::ctx

    classDef foco fill:#fff3c4,stroke:#d4a017,stroke-width:2px,color:#000
    classDef ctx fill:#f2f2f2,stroke:#aaa,stroke-dasharray:4 3,color:#666
    classDef bug fill:#ffd6d6,stroke:#c0392b,stroke-width:2px,color:#000
```

| Campo | Filtro (al escribir) | Validación (antes de guardar) |
|---|---|---|
| Dirección | Letras ASCII, dígitos, `.` y `-`; si se pega una URL se queda con la dirección | IPv4 de 4 bloques 0–255, o nombre de host RFC 1123 |
| Puerto | Solo dígitos, máximo 5 | Entre 1 y 65535 |

# Tests

| Clase | Tests | Qué comprueba |
|---|---|---|
| `OllamaRepositoryTest` | 5 | POST correcto con `"stream": false`, lectura de `response`, 404, puerto cerrado y conexión cortada con CIO real |
| `ServidorOllamaTest` | 14 | Filtros y valores límite (0/1, 65535/65536, 255/256, 63/64) |
| `OllamaViewModelTest` | 14 | Preferencias, servidor, pregunta correcta, servidor apagado, 404, pregunta vacía |

# Estructura

```
app/src/main/java/dam2/mmo/ollamachat/
├── MainActivity.kt              → setContent { OllamaApp() }
├── data/
│   ├── ClientHttp.kt            → ConfigOllama + un solo HttpClient
│   ├── Mensaje.kt               → pregunta + respuesta
│   ├── OllamaRepository.kt      → POST /api/generate
│   ├── PreferenciesRepository.kt→ DataStore
│   └── ServidorOllama.kt        → filtro y validación de dirección/puerto
└── ui/
    ├── OllamaApp.kt             → Screen: ViewModel, idioma, tema, ajustes
    ├── PantallaChat.kt          → Content: chat, burbujas, campo y botón
    ├── DialegServidor.kt        → diálogo del servidor
    ├── OllamaViewModel.kt       → estado + eventos
    ├── OllamaUiState.kt         → UiState + ErrorOllama
    ├── Preferencies.kt          → Idioma, ModeTema
    ├── ProveedorIdioma.kt       → cambio de idioma en caliente
    └── theme/                   → Color.kt (10 esquemas), Theme.kt, Type.kt
```
