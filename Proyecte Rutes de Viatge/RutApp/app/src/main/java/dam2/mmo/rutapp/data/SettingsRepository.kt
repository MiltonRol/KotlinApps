package dam2.mmo.rutapp.data

import android.content.Context
import androidx.core.content.edit
import dam2.mmo.rutapp.model.AppSettings
import dam2.mmo.rutapp.model.DarkMode
import dam2.mmo.rutapp.model.ThemeFamily
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Guarda tema y modo claro/oscuro en SharedPreferences (clave-valor simple; para 2 ajustes no hace falta más).
 * Expone un StateFlow para que el tema de toda la app cambie al momento al tocar Configuración.
 */
class SettingsRepository(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun setThemeFamily(family: ThemeFamily) {
        prefs.edit { putString(KEY_THEME, family.name) }
        _settings.update { it.copy(themeFamily = family) }
    }

    fun setDarkMode(mode: DarkMode) {
        prefs.edit { putString(KEY_DARK, mode.name) }
        _settings.update { it.copy(darkMode = mode) }
    }

    /** runCatching: si el valor guardado ya no existe en el enum (versión antigua), usamos el por defecto. */
    private fun read() = AppSettings(
        themeFamily = runCatching { ThemeFamily.valueOf(prefs.getString(KEY_THEME, null)!!) }
            .getOrDefault(ThemeFamily.VERDE_MONTANA),
        darkMode = runCatching { DarkMode.valueOf(prefs.getString(KEY_DARK, null)!!) }
            .getOrDefault(DarkMode.SISTEMA),
    )

    private companion object {
        const val PREFS_NAME = "ajustes"
        const val KEY_THEME = "theme_family"
        const val KEY_DARK = "dark_mode"
    }
}
