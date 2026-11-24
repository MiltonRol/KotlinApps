package dam2.mmo.rutapp

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dam2.mmo.rutapp.model.DarkMode
import dam2.mmo.rutapp.ui.SettingsViewModel
import dam2.mmo.rutapp.ui.navigation.AppNavHost
import dam2.mmo.rutapp.ui.theme.RutAppTheme

/**
 * Única Activity. Hereda de AppCompatActivity (y no de ComponentActivity, como la plantilla) porque
 * AppCompatDelegate.setApplicationLocales solo aplica el idioma de la app a Activities de AppCompat
 * en Android < 13.
 */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // ViewModel de ajustes a nivel de Activity: lo comparten el tema (aquí) y la pantalla de Configuración.
            val settingsViewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
            val settings by settingsViewModel.settings.collectAsStateWithLifecycle()

            val darkTheme = when (settings.darkMode) {
                DarkMode.SISTEMA -> isSystemInDarkTheme()
                DarkMode.CLARO -> false
                DarkMode.OSCURO -> true
            }

            // Edge-to-edge con iconos de la barra de estado acordes al tema ELEGIDO (no al del sistema):
            // si el usuario fuerza oscuro con el móvil en claro, los iconos deben ser blancos.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                )
                onDispose { }
            }

            RutAppTheme(family = settings.themeFamily, darkTheme = darkTheme) {
                AppNavHost(settingsViewModel = settingsViewModel)
            }
        }
    }
}
