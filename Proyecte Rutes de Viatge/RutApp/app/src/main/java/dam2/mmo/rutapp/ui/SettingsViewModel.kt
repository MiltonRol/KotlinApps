package dam2.mmo.rutapp.ui

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dam2.mmo.rutapp.RutApplication
import dam2.mmo.rutapp.data.SettingsRepository
import dam2.mmo.rutapp.model.AppLanguage
import dam2.mmo.rutapp.model.AppSettings
import dam2.mmo.rutapp.model.DarkMode
import dam2.mmo.rutapp.model.ThemeFamily
import kotlinx.coroutines.flow.StateFlow

/** ViewModel de Configuración: tema, modo claro/oscuro e idioma. */
class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settings

    fun setThemeFamily(family: ThemeFamily) = repository.setThemeFamily(family)

    fun setDarkMode(mode: DarkMode) = repository.setDarkMode(mode)

    /** Idioma activo de la app (no el del sistema). */
    fun currentLanguage(): AppLanguage =
        AppLanguage.fromTags(AppCompatDelegate.getApplicationLocales().toLanguageTags())

    /**
     * Cambia el idioma SOLO de esta app. AppCompat recrea la Activity con los recursos nuevos
     * (values-ca/, values-en/...) y lo recuerda entre reinicios (servicio autoStoreLocales del manifest).
     * Los ViewModels sobreviven a la recreación: el formulario a medio rellenar no se pierde.
     */
    fun setLanguage(language: AppLanguage) {
        val locales = if (language.tag.isEmpty()) {
            LocaleListCompat.getEmptyLocaleList()      // vacío = volver al idioma del sistema
        } else {
            LocaleListCompat.forLanguageTags(language.tag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as RutApplication
                SettingsViewModel(app.container.settingsRepository)
            }
        }
    }
}
