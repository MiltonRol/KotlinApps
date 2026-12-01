# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Proyecto

App Android (Jetpack Compose + Material 3) de **pantalla de autoservicio para una heladería**. En la primera pantalla el cliente elige producto: un helado (cono, tarrina, gofre → bolas → sabores → toppings), una crepe (dulce: con helado y su propia carta de toppings; salada: jamón y/o queso), una bebida (batido, granizado → hielo/sabor) o un café (va directo al pedido). Cada producto terminado va al **carrito**; desde ahí se añaden más, se quitan o se paga. Módulo único `:app`, paquete `dam2.mmo.app`. Código, comentarios y textos de UI en **español**.

## Comandos (Git Bash, desde esta carpeta)

```bash
./gradlew assembleDebug                 # compilar el APK debug (verificación habitual)
./gradlew installDebug                  # instalar en emulador/dispositivo conectado
./gradlew testDebugUnitTest             # tests JVM (app/src/test)
./gradlew testDebugUnitTest --tests "dam2.mmo.app.ExampleUnitTest"   # un solo test
./gradlew connectedDebugAndroidTest     # tests instrumentados (requiere emulador)
```

Versiones en `gradle/libs.versions.toml` (AGP 9.4, Kotlin 2.2, compileSdk/targetSdk 37, minSdk 24). Las dependencias nuevas se añaden allí y se referencian como `libs.xxx` en `app/build.gradle.kts`.

## Arquitectura (MVVM)

- **`model/`** — datos puros, sin imports de Android/Compose. `Producto` es una **sealed class** con cuatro subtipos inmutables: `Helado` (recipiente + bolas + sabores + toppings; la crepe dulce es un `Helado` con `Recipiente.CREPE`), `CrepeSalada` (rellenos), `Bebida` (tipo, sabor, hielo) y `Cafe` (la propia entrada del catálogo es el producto). Cada uno calcula su `precioCent`. **Todos los precios son `Int` en céntimos**; para mostrarlos, `formatearPrecio()`. Los colores son `Long` ARGB (la vista hace `Color(long)`). Cada `Topping` lleva una `Decoracion` (forma del dibujo; el orden del enum es el orden de pintado) y un color. `TipoBebida.preguntaHielo` decide si se ofrece con/sin hielo (batido sí, granizado no). `Catalogo` (object) es la carta fija y hace de "repositorio"; los sabores de batido se derivan de los del helado (sin pistacho), los granizados tienen carta propia y las crepes tienen su carta de toppings (`Catalogo.toppingsPara`).
- **`ui/HeladoViewModel.kt`** — `enum Paso` (todas las pantallas) y `HeladoUiState` con `producto: Producto?` (el que se monta; `null` = aún nada), `carrito: List<Producto>` y `numeroPedido`, más propiedades calculadas: `ruta` (`RUTA_HELADO`, `RUTA_CREPE_DULCE`, `RUTA_CREPE_SALADA`, `RUTA_BEBIDA`, `RUTA_CAFE`; todas acaban en `CARRITO → CONFIRMADO`; `siguiente()`/`atras()` navegan por ella), `siguientePaso`, `totalCent`, `montando`, `puedeAvanzar`, `puedeRetroceder`. `siguiente()` mete el producto en el carrito al llegar a `CARRITO` y paga desde ahí. Las acciones son `_uiState.update { copy(...) }` **sin efectos secundarios** dentro (`update` puede reejecutar la lambda), por eso el contador de pedidos vive en el estado y `nuevoPedido()` lo conserva. Las acciones que editan el producto pasan por `actualizar<T>()` (inline + reified), que solo aplica el cambio si el producto actual es del subtipo `T`. Todas las reglas de negocio están aquí o en el modelo, no en la vista.
- **`ui/screens/`** — `HeladeriaApp.kt` es el **único archivo que toca el ViewModel** (`viewModel()` + `collectAsState()`, `when` exhaustivo sobre `Paso` en `ContenidoPaso`). Los composables de `Pasos.kt` son stateless (datos + lambdas) y reutilizan `TarjetaOpcion` de `Componentes.kt`. Rejillas con `LazyVerticalGrid(GridCells.Adaptive(160.dp))`; no anidar listas lazy dentro de columnas con scroll (usar `GridItemSpan(maxLineSpan)` para títulos de sección).
- **Dibujos (`ui/screens/Dibujos.kt`)** — recipientes, bolas, toppings y bebidas se pintan en `Canvas` a partir de strings de path SVG (`PathParser`, parseados una vez con `by lazy`) en un viewBox lógico de 100×150 (`enViewBox`), de modo que los colores salen del estado (`animateColorAsState`). El orden de las capas en `HeladoDibujo` decide si las bolas quedan dentro o encima del recipiente. `dibujarBola` pinta también los toppings en coordenadas locales de la bola (centro 0,0, radio 20); barritas y galletas solo en la bola de arriba. Posiciones fijas, nunca aleatorias (temblarían al recomponer). `PanelPedido` (oculto en CARRITO y CONFIRMADO) muestra el producto en vivo y miniaturas del carrito (al lado en anchos ≥ 600 dp, arriba en móvil).

**Añadir un paso nuevo:** valor en `Paso`, meterlo en las `RUTA_*` que toque, caso en `puedeAvanzar` y en el `when` de `ContenidoPaso`, y su composable en `Pasos.kt`.
**Añadir un topping con una forma nueva:** valor en `Decoracion` (en su posición de pintado) y su rama en `dibujarToppings`.
**Añadir un tipo de producto:** subclase de `Producto` en `Modelo.kt`; el compilador marca cada `when` exhaustivo que hay que completar (`ruta`, `DibujoProducto`, `titulo`/`detalle`).

## Pendiente

- Los precios de los toppings son orientativos.
- Los tests de `app/src/test` y `app/src/androidTest` son los de ejemplo de la plantilla.
