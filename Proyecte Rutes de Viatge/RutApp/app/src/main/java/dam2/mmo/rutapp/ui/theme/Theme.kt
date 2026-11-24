package dam2.mmo.rutapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import dam2.mmo.rutapp.model.ThemeFamily

// Solo fijamos los roles principales; el resto los completa Material 3 con sus valores por defecto.
private val GreenLight = lightColorScheme(
    primary = GreenPrimaryLight, onPrimary = GreenOnPrimaryLight,
    primaryContainer = GreenPrimaryContainerLight, onPrimaryContainer = GreenOnPrimaryContainerLight,
    secondary = GreenSecondaryLight, secondaryContainer = GreenSecondaryContainerLight,
    tertiary = GreenTertiaryLight, background = GreenBackgroundLight, surface = GreenSurfaceLight,
)
private val GreenDark = darkColorScheme(
    primary = GreenPrimaryDark, onPrimary = GreenOnPrimaryDark,
    primaryContainer = GreenPrimaryContainerDark, onPrimaryContainer = GreenOnPrimaryContainerDark,
    secondary = GreenSecondaryDark, secondaryContainer = GreenSecondaryContainerDark,
    tertiary = GreenTertiaryDark, background = GreenBackgroundDark, surface = GreenSurfaceDark,
)
private val AlpineLight = lightColorScheme(
    primary = AlpinePrimaryLight, onPrimary = AlpineOnPrimaryLight,
    primaryContainer = AlpinePrimaryContainerLight, onPrimaryContainer = AlpineOnPrimaryContainerLight,
    secondary = AlpineSecondaryLight, secondaryContainer = AlpineSecondaryContainerLight,
    tertiary = AlpineTertiaryLight, background = AlpineBackgroundLight, surface = AlpineSurfaceLight,
)
private val AlpineDark = darkColorScheme(
    primary = AlpinePrimaryDark, onPrimary = AlpineOnPrimaryDark,
    primaryContainer = AlpinePrimaryContainerDark, onPrimaryContainer = AlpineOnPrimaryContainerDark,
    secondary = AlpineSecondaryDark, secondaryContainer = AlpineSecondaryContainerDark,
    tertiary = AlpineTertiaryDark, background = AlpineBackgroundDark, surface = AlpineSurfaceDark,
)

/**
 * Tema de la app. Ya no usa "dynamic color" (colores del fondo de pantalla del móvil):
 * el usuario elige familia (Verde montaña / Alpino) y modo claro/oscuro en Configuración.
 */
@Composable
fun RutAppTheme(
    family: ThemeFamily = ThemeFamily.VERDE_MONTANA,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = when (family) {
        ThemeFamily.VERDE_MONTANA -> if (darkTheme) GreenDark else GreenLight
        ThemeFamily.ALPINO -> if (darkTheme) AlpineDark else AlpineLight
    }
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
