package dam2.mmo.ollamachat.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import dam2.mmo.ollamachat.R

/**
 * Las 5 paletas disponibles. Cada una lleva su esquema claro y su esquema oscuro → 10 temas.
 *
 * Es un enum (y no una lista de pares) porque:
 *  - el ViewModel guarda UN valor (PaletaColor.VERD) en el estado, no dos ColorScheme sueltos;
 *  - `entries` da la lista para pintar el menú sin repetir los nombres a mano;
 *  - `nom` es un id de string → el nombre de la paleta se traduce con el idioma.
 */
enum class PaletaColor(
    @StringRes val nom: Int,
    val clar: ColorScheme,
    val fosc: ColorScheme
) {
    BLAU(R.string.paleta_blau, blauClar, blauFosc),
    VERD(R.string.paleta_verd, verdClar, verdFosc),
    AMBRE(R.string.paleta_ambre, ambreClar, ambreFosc),
    VIOLETA(R.string.paleta_violeta, violetaClar, violetaFosc),
    TURQUESA(R.string.paleta_turquesa, turquesaClar, turquesaFosc)
}

/**
 * Tema propio de la app (sustituye a ExamnMiltonTheme de la plantilla).
 *
 * Recibe `fosc` ya decidido (y no lo calcula con isSystemInDarkTheme() aquí dentro)
 * porque el usuario puede forzar claro u oscuro desde los ajustes: quien llama
 * resuelve «sistema / clar / fosc» y aquí solo se elige el esquema.
 *
 * Se ha QUITADO el color dinámico (dynamicLightColorScheme) de la plantilla:
 * en Android 12+ habría sustituido estas paletas por los colores del fondo de pantalla,
 * así que el selector de temas no haría nada y perderíamos el contraste AAA comprobado.
 */
@Composable
fun AppTheme(
    paleta: PaletaColor,
    fosc: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (fosc) paleta.fosc else paleta.clar,
        // Typography (Type.kt) usa tamaños en sp → respeta el tamaño de letra del sistema
        // (accesibilidad: el usuario con baja visión puede ampliarlo en los ajustes de Android).
        typography = Typography,
        content = content
    )
}
