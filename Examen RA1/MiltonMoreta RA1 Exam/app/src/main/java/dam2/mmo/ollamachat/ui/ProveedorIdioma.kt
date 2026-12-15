package dam2.mmo.ollamachat.ui

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import java.util.Locale

/**
 * Hace que TODO lo que hay dentro de `content` lea los textos en `idioma`,
 * sin depender del idioma del móvil y sin reiniciar la Activity.
 *
 * Cómo funciona:
 * stringResource(R.string.x) busca el texto en los Resources que hay en el CompositionLocal.
 * Aquí creamos unos Resources con otra Configuration (otro Locale) y los "inyectamos" con
 * CompositionLocalProvider. Android elige la carpeta igual que en los apuntes
 * (Compose Resource · Translating): values-es → values (de lo más específico a lo menos).
 *
 * Alternativa descartada: AppCompatDelegate.setApplicationLocales(). Es la vía "oficial",
 * pero obliga a añadir AppCompat, a usar AppCompatActivity y recrea la Activity en cada cambio.
 * Con este proveedor el idioma es solo un dato más del UiState y cambia al instante.
 */
@Composable
fun ProveedorIdioma(
    idioma: Idioma,
    content: @Composable () -> Unit
) {
    val contextBase = LocalContext.current
    val configBase = LocalConfiguration.current

    // remember con claves: solo se recrean los Resources si cambia el idioma o la configuración
    // del sistema (girar la pantalla, modo oscuro...), no en cada recomposición.
    val contextLocalitzat: Context = remember(idioma, configBase, contextBase) {
        val locale = Locale.forLanguageTag(idioma.etiqueta)
        // Copia de la configuración actual (tamaño de letra, orientación...) cambiando solo el idioma.
        val config = Configuration(configBase).apply {
            setLocale(locale)
            setLayoutDirection(locale) // por si algún día se añade un idioma RTL (árabe, hebreo)
        }
        val recursos = contextBase.createConfigurationContext(config).resources

        // ContextWrapper y no el contexto de createConfigurationContext directamente:
        // así LocalContext sigue "envolviendo" a la Activity (algunas piezas de Compose
        // la buscan subiendo por los ContextWrapper) y solo cambian los Resources.
        object : ContextWrapper(contextBase) {
            override fun getResources(): Resources = recursos
        }
    }

    CompositionLocalProvider(
        LocalContext provides contextLocalitzat,
        LocalConfiguration provides contextLocalitzat.resources.configuration,
        // stringResource() de las versiones recientes de Compose lee LocalResources
        LocalResources provides contextLocalitzat.resources,
        content = content
    )
}
