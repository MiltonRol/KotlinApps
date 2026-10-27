package dam2.mmo.juegoparejas

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

// =====================================================================
//  VIEW · Solo PINTA el estado y AVISA de los eventos. Cero lógica de juego.
//
//  DECISIÓN DE DISEÑO: partimos la pantalla en dos niveles (state hoisting).
//   1) GameScreen    -> "con estado": es la única que conoce el ViewModel.
//   2) TableroJuego  -> "sin estado": recibe datos + lambdas por parámetro.
//  ¿Por qué? - La @Preview no puede crear un ViewModel real, pero sí puede
//              pasarle a TableroJuego una lista de cartas inventada.
//            - TableroJuego no depende de nada: se puede reutilizar y testear.
//
//  (Si te lo preguntas: el Layout() que tenías es una función interna de
//   Compose para layouts personalizados a bajo nivel, no algo nuestro.)
//
//  Imports: están casi todos los que vas a necesitar. Los que salgan en gris
//  son los que aún no usas; desaparecen cuando escribas el código.
// =====================================================================

/**
 * Pantalla del juego CONECTADA al ViewModel. Es la que llama MainActivity.
 *
 * viewModel() (de lifecycle-viewmodel-compose, Fase 0) crea el GameViewModel la
 * primera vez y luego devuelve SIEMPRE el mismo, incluso si giras la pantalla.
 * Si pusieras GameViewModel() a mano, se crearía uno nuevo en cada recomposición
 * y perderías la partida.
 */
@Composable
fun GameScreen( vm: GameViewModel):GameViewModel = viewModel() {
    // TODO("Fase 3: conectar el ViewModel con TableroJuego")
    //  ⚠ Depende de la Fase 2: el ViewModel tiene que exponer el modelo y los eventos.
    //  Cuando lo tengas, aquí solo va UNA llamada:
    //
    //   TableroJuego(
    //       cartas      = vm.model.cartas,              // el estado baja
    //       terminado   = vm.model.juegoTerminado(),
    //       onCardClick = { index -> vm.onCardClick(index) }, // los eventos suben
    //       onValidate  = { vm.onValidate() },
    //   )
    //
    //  Fíjate en que GameScreen no decide nada: solo hace de "cable".


}

/**
 * Pantalla SIN estado: pinta lo que recibe y avisa con las lambdas.
 *
 * @param cartas las 6 cartas en orden de tablero (el índice 0..5 es la posición)
 * @param terminado true si la partida ha acabado, para mostrar el mensaje de victoria
 * @param onCardClick se llama con el índice de la carta pulsada
 * @param onValidate se llama al pulsar VALIDATE
 * @param modifier convención de Compose: todo composable "público" acepta un
 *                 Modifier para que quien lo llama pueda ajustarlo desde fuera
 */
@Composable
fun TableroJuego(
    cartas: List<Carta>,
    terminado: Boolean,
    onCardClick: (Int) -> Unit,
    onValidate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Box = apila sus hijos uno encima del otro. Lo usamos para poner la
    // imagen de fondo DEBAJO y la columna con el juego ENCIMA.
    Box(modifier = modifier.fillMaxSize()) {


        // TODO("Fase 3.1: imagen de fondo")
        //  Image(painterResource(R.drawable.fondo1), contentDescription = null, ...)
        //  - Modifier.fillMaxSize() para que ocupe toda la pantalla
        //  - contentScale = ContentScale.Crop: recorta en vez de deformar
        //  - contentDescription = null porque es decorativa (accesibilidad)
        //  Prueba fondo1..fondo4 y quédate con el que más se parezca al del PDF.

        Column(
            // safeDrawingPadding(): deja margen para la barra de estado y la de
            // navegación. Hace falta porque en MainActivity activamos
            // enableEdgeToEdge(), así que la app dibuja detrás de ellas.
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {

            // TODO("Fase 3.2: título 'Joc de les Parelles'")
            //  Text(...) con color naranja (Color(0xFFFFA500)) y fontSize ~ 28.sp

            // TODO("Fase 3.3: las 2 filas de 3 cartas")
            //  Pista (igual que en el Trilero):
            //   cartas.chunked(3).forEachIndexed { fila, cartasDeLaFila ->
            //       Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            //           cartasDeLaFila.forEachIndexed { columna, carta ->
            //               val index = ???   // ¿cómo pasas de (fila, columna) a 0..5?
            //               CartaView(carta = carta, onClick = { onCardClick(index) })
            //           }
            //       }
            //   }
            //  Trampa: chunked() te da índices DENTRO de cada trozo (0..2). Si pasas
            //  "columna" directamente, la fila de abajo giraría las cartas de arriba.
            //  Pon un Spacer(Modifier.height(...)) entre filas como en el PDF.

            // TODO("Fase 3.4: botón VALIDATE")
            //  Button(onClick = onValidate) { Text("VALIDATE") }
            //  Fíjate en que pasamos la lambda tal cual: TableroJuego no sabe qué
            //  hace validar, solo avisa hacia arriba.

            // TODO("Fase 3.5: mensaje de victoria")
            //  if (terminado) { Text("...") }
            //  Más adelante puedes cambiarlo por un AlertDialog con "Nueva partida".
        }
    }
}

/**
 * Una sola carta. Muestra back.png o su cara según el estado.
 *
 * Va en su propio composable para que TableroJuego se lea mejor y para no
 * repetir el mismo Image + clickable 6 veces.
 */
@Composable
fun CartaView(
    carta: Carta,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // TODO("Fase 3.6: pintar la carta")
    //  1. Decide qué imagen se ve:
    //       val imagen = if (???) carta.imagen else R.drawable.back
    //     ¿Qué condición? Piensa: una carta emparejada también debe verse.
    //     ¿Te basta con bocaArriba, o necesitas también emparejada?
    //  2. Image(
    //         painter = painterResource(imagen),
    //         contentDescription = ...,                 // p. ej. "Carta"
    //         contentScale = ContentScale.Crop,
    //         modifier = modifier
    //             .size(width = 100.dp, height = 150.dp)  // ajusta a ojo con el PDF
    //             .clickable { onClick() },
    //     )
    //  ¿Debe poder pulsarse una carta emparejada? No hace falta bloquearlo aquí:
    //  el Model ya lo ignora en girarCarta(). La View no decide reglas.
}

// =====================================================================
//  PREVIEW · Usa TableroJuego (sin estado) con datos INVENTADOS.
//  No llamamos a ModelGame.nuevaPartida() porque todavía es un TODO() y
//  la preview reventaría. Además así controlas exactamente qué se ve.
// =====================================================================
@Preview(showBackground = true, widthDp = 360, heightDp = 740)
@Composable
fun TableroJuegoPreview() {
    TableroJuego(
        cartas = listOf(
            Carta(R.drawable.chiquito),                    // tapada
            Carta(R.drawable.chiquito, bocaArriba = true), // girada (como en el PDF)
            Carta(R.drawable.eugenio),
            Carta(R.drawable.eugenio, bocaArriba = true),
            Carta(R.drawable.faemino, bocaArriba = true, emparejada = true),
            Carta(R.drawable.faemino, bocaArriba = true, emparejada = true),
        ),
        terminado = false,
        onCardClick = {}, // en la preview los clics no hacen nada
        onValidate = {},
    )
}
