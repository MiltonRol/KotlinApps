package dam2.mmo.rutapp.model

/** Las dos familias de color que se pueden elegir en Configuración. */
enum class ThemeFamily { VERDE_MONTANA, ALPINO }

/** Claro / oscuro: SISTEMA sigue al móvil, los otros dos lo fuerzan. */
enum class DarkMode { SISTEMA, CLARO, OSCURO }

/** Ajustes visuales persistidos en SharedPreferences (el idioma lo guarda AppCompat, ver AppLanguage). */
data class AppSettings(
    val themeFamily: ThemeFamily = ThemeFamily.VERDE_MONTANA,
    val darkMode: DarkMode = DarkMode.SISTEMA,
)

/**
 * Idiomas de la app. tag = etiqueta BCP-47 que entiende AppCompatDelegate.setApplicationLocales.
 * SISTEMA (tag vacío) = usar el idioma del móvil.
 */
enum class AppLanguage(val tag: String) {
    SISTEMA(""), CATALA("ca"), CASTELLANO("es"), ENGLISH("en");

    companion object {
        /** Convierte lo que devuelve AppCompat ("ca", "es-ES"...) en el enum; si no encaja, SISTEMA. */
        fun fromTags(tags: String): AppLanguage =
            entries.firstOrNull { it.tag.isNotEmpty() && tags.startsWith(it.tag) } ?: SISTEMA
    }
}
