package dam2.mmo.juegoparejas

import androidx.annotation.DrawableRes

// =====================================================================
//  MODEL · Kotlin puro: aquí van los DATOS y las REGLAS del juego.
//  No importes nada de androidx.compose: el modelo no sabe que existe una UI.
//  (@DrawableRes es solo una anotación que comprueba que el Int es un drawable.)
//
//  DECISIÓN DE DISEÑO: modelo INMUTABLE.
//  Ninguna función cambia el objeto actual; todas devuelven un ModelGame NUEVO.
//  ¿Por qué? Compose solo recompone cuando cambia la REFERENCIA del estado.
//  Si hicieras carta.bocaArriba = true sobre la misma lista, la pantalla no
//  se enteraría. Con copy() siempre hay un objeto nuevo y Compose lo detecta.
// =====================================================================

/**
 * Una carta del tablero.
 *
 * Es una data class porque así tienes copy() gratis para crear la versión
 * modificada: carta.copy(bocaArriba = true).
 * Los campos son val (inmutables), coherente con la decisión de arriba.
 */
data class Carta(
    @DrawableRes
    val imagen: Int,    // la cara: R.drawable.chiquito, R.drawable.eugenio...
    val bocaArriba: Boolean = false, // true = se ve la cara; false = se ve back.png
    val emparejada: Boolean = false, // true = ya acertada; validar() no debe volver a taparla

){val girada: Boolean get() = bocaArriba && !emparejada}

/**
 * Estado completo de una partida: la lista de 6 cartas en el orden del tablero.
 * La posición en la lista (0..5) es lo que la View pasará como "index".
 *
 * Es una data class para poder hacer copy(cartas = nuevaLista) en cada jugada.
 */
data class ModelGame(
    val cartas: List<Carta> = emptyList(),
) {

    /**
     * Cartas boca arriba que TODAVÍA NO están emparejadas, es decir, las que
     * el jugador está intentando emparejar ahora mismo (0, 1 o 2).
     * Te sirve para limitar a 2 cartas y para saber si se puede validar.
     */
    fun cartasGiradas(): List<Carta> =
        // TODO("Fase 1: devuelve las cartas que están boca arriba Y no emparejadas")
        //  Pista: filter { ... } con las dos condiciones unidas por &&.

        cartas.filter{it.girada == true }


    /**
     * Devuelve un modelo NUEVO con la carta de la posición [index] boca arriba.
     *
     * ¿Las comprobaciones van aquí o en el ViewModel? Recomendación: AQUÍ.
     * Son reglas del juego, y así el ViewModel solo delega. Además podrás
     * probarlas con un test unitario sin arrancar Android.
     */
    fun girarCarta(index: Int): ModelGame {
        // TODO("Fase 1: implementa el giro respetando las reglas")
        //  1. Si la carta ya está boca arriba o emparejada  -> return this (no cambia nada)
        //  2. Si ya hay 2 cartas giradas (usa cartasGiradas()) -> return this
        //  3. Si no, crea una lista nueva donde SOLO la carta [index] cambia:
        //       cartas.mapIndexed { i, carta -> if (i == index) ... else carta }
        //     y devuelve copy(cartas = esaListaNueva)
        //  Trampa a evitar: no uses cartas[index].bocaArriba = true (es val y además
        //  rompería la inmutabilidad).
        if (cartas[index].bocaArriba == true || cartas[index].emparejada == true) return this
        else {
            val newCarta = cartas.mapIndexed[index]
        }

    }

    /**
     * Se llama al pulsar VALIDATE. Devuelve un modelo NUEVO:
     *  - si las 2 cartas giradas tienen la misma imagen -> se marcan emparejadas
     *  - si son distintas -> se vuelven a tapar (bocaArriba = false)
     */
    fun validar(): ModelGame {
        // TODO("Fase 1: implementa la validación")
        //  1. Si cartasGiradas().size != 2 -> return this (validar con 0 o 1 no hace nada)
        //  2. Compara las imágenes de las dos cartas giradas.
        //  3. Recorre TODAS las cartas con map { } y modifica solo las que estén
        //     giradas (boca arriba y no emparejadas):
        //       - iguales   -> carta.copy(emparejada = true)
        //       - distintas -> carta.copy(bocaArriba = false)
        //     Las demás se devuelven tal cual.
        //  Pregunta para pensar: ¿por qué no basta con comparar por índice y hay
        //  que comparar por imagen?
        val giradas = cartasGiradas()

        if (giradas.size != 2) return this
        val sonParejas = (giradas[0].imagen == giradas[1].imagen)
        val nuevas = cartas.map{carta ->
            if (carta.girada == true){
                if (sonParejas) carta.copy(emparejada = true)
                else carta.copy(bocaArriba = false)
            }else carta
        }

        return  copy(cartas = nuevas)

    }

    /** true cuando todas las cartas están emparejadas: fin de la partida. */
    fun juegoTerminado(): Boolean {
        // TODO("Fase 1: comprueba si TODAS las cartas están emparejadas")
        //  Pista: all { ... }. Ojo con la lista vacía: emptyList().all { } devuelve true.
        //  ¿Te afecta? Piensa qué pasa si alguien crea ModelGame() sin cartas.
        TODO("juegoTerminado")
    }

    // companion object = lo que en Java sería "static". Lo usamos como "fábrica"
    // para crear partidas sin tener que instanciar antes un ModelGame.
    companion object {

        // Las 4 caras disponibles en res/drawable. Solo necesitamos 3 (6 cartas = 3 parejas).
        // Están aquí y no "hardcodeadas" dentro de la función para poder pasar
        // otras imágenes desde un test.
        val CARAS_DISPONIBLES = listOf(
            R.drawable.chiquito,
            R.drawable.eugenio,
            R.drawable.faemino,
            R.drawable.rubianes,
        )

        /**
         * Crea una partida nueva: 3 imágenes, cada una 2 veces, barajadas y boca abajo.
         * Uso desde el ViewModel: ModelGame.nuevaPartida()
         *
         * @param caras imágenes entre las que elegir (por defecto, las 4 de drawable)
         * @param parejas cuántas parejas hay (3 para 6 cartas, como en el enunciado)
         */
        fun nuevaPartida(
            caras: List<Int> = CARAS_DISPONIBLES,
            parejas: Int = 3,
        ): ModelGame {
            // TODO("Fase 1: genera la lista de cartas y devuelve ModelGame(cartas = ...)")
            //  1. Elige [parejas] imágenes de [caras]. Fácil: take(parejas).
            //     Extra: shuffled().take(parejas) para que cambien en cada partida.
            //  2. Duplica cada imagen. Opciones: lista + lista, o flatMap { listOf(it, it) }.
            //  3. Baraja con shuffled().
            //  4. Convierte cada Int en Carta: map { Carta(imagen = it) }.
            //  Todo encadenado cabe en 3-4 líneas.
            TODO("nuevaPartida")
        }
    }
}
