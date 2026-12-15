package dam2.mmo.ollamachat.ui

import androidx.annotation.StringRes
import dam2.mmo.ollamachat.R

/**
 * Idiomas disponibles. CATALA es el predeterminado (lo fija UiState).
 *
 * @param etiqueta etiqueta BCP 47 que entiende Locale.forLanguageTag(): elige la carpeta de recursos.
 *   - "ca" → no existe values-ca → cae a `values`, que está en catalán (idioma base de la app).
 *   - "es" → values-es · "en" → values-en
 * @param nomPropi el nombre del idioma ESCRITO EN ESE IDIOMA y sin traducir.
 *   Buena práctica de accesibilidad: si alguien pone por error un idioma que no entiende,
 *   tiene que poder reconocer el suyo («English») para volver atrás.
 */
enum class Idioma(val etiqueta: String, val nomPropi: String) {
    CATALA("ca", "Català"),
    CASTELLA("es", "Castellano"),
    ANGLES("en", "English")
}

/**
 * Cómo se elige entre el esquema claro y el oscuro de la paleta.
 * SISTEMA respeta el ajuste de Android (lo más cómodo por defecto);
 * CLAR / FOSC lo fuerzan desde la app.
 */
enum class ModeTema(@StringRes val nom: Int) {
    SISTEMA(R.string.mode_sistema),
    CLAR(R.string.mode_clar),
    FOSC(R.string.mode_fosc)
}
