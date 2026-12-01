package dam2.mmo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dam2.mmo.app.ui.screens.HeladeriaApp
import dam2.mmo.app.ui.theme.AppTheme

/**
 * La Activity solo "enchufa" Compose: aplica el tema y muestra la app.
 * Nada de lógica aquí; vive en HeladoViewModel.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dibuja bajo las barras del sistema; por eso Cabecera/BarraInferior usan
        // statusBarsPadding()/navigationBarsPadding().
        enableEdgeToEdge()
        setContent {
            AppTheme {
                HeladeriaApp()
            }
        }
    }
}
