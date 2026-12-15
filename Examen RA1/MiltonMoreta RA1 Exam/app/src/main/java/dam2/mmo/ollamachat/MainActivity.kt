package dam2.mmo.ollamachat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dam2.mmo.ollamachat.ui.OllamaApp

/**
 * La Activity solo arranca Compose. Toda la lógica está repartida en MVVM:
 *   Model     → data/      (Mensaje, ClientHttp, OllamaRepository)
 *   ViewModel → ui/OllamaViewModel.kt + ui/OllamaUiState.kt
 *   View      → ui/OllamaApp.kt (Screen) + ui/PantallaChat.kt (Content)
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dibuja a pantalla completa. OllamaApp vuelve a llamarlo con el modo claro/oscuro
        // elegido en la app para que los iconos de la barra de estado se vean siempre.
        enableEdgeToEdge()
        setContent {
            OllamaApp()
        }
    }
}
