package dam2.mmo.ollamachat.data

// MODEL: un intercambio del chat (lo que preguntó el usuario y lo que respondió Ollama).
// Está en la capa de datos porque no sabe nada de pantallas: ni Compose ni colores.
// data class inmutable: el ViewModel nunca la modifica, crea listas nuevas con `historial + mensaje`,
// así StateFlow detecta el cambio (compara con equals) y Compose recompone.
data class Mensaje(
    val pregunta: String,
    val resposta: String
)
