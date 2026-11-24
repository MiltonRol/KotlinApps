@file:OptIn(ExperimentalMaterial3Api::class)

package dam2.mmo.rutapp.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dam2.mmo.rutapp.R
import dam2.mmo.rutapp.model.AppLanguage
import dam2.mmo.rutapp.model.DarkMode
import dam2.mmo.rutapp.model.ThemeFamily
import dam2.mmo.rutapp.ui.SettingsViewModel
import dam2.mmo.rutapp.ui.labelRes

/** Configuración: tema (Verde montaña / Alpino), modo claro/oscuro e idioma de la app. */
@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onBack: () -> Unit) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    // El idioma no va en un StateFlow: al cambiarlo, AppCompat recrea la Activity y esta pantalla
    // se vuelve a componer desde cero leyendo el valor nuevo.
    val language = remember { viewModel.currentLanguage() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            SettingsSection(stringResource(R.string.settings_theme)) {
                ThemeFamily.entries.forEach { family ->
                    RadioRow(stringResource(family.labelRes()), settings.themeFamily == family) { viewModel.setThemeFamily(family) }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SettingsSection(stringResource(R.string.settings_mode)) {
                DarkMode.entries.forEach { mode ->
                    RadioRow(stringResource(mode.labelRes()), settings.darkMode == mode) { viewModel.setDarkMode(mode) }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SettingsSection(stringResource(R.string.settings_language)) {
                AppLanguage.entries.forEach { lang ->
                    // Los nombres de idioma se escriben en su propio idioma (convención habitual),
                    // excepto "Sistema", que sí se traduce.
                    val label = when (lang) {
                        AppLanguage.SISTEMA -> stringResource(R.string.language_system)
                        AppLanguage.CATALA -> "Català"
                        AppLanguage.CASTELLANO -> "Castellano"
                        AppLanguage.ENGLISH -> "English"
                    }
                    RadioRow(label, language == lang) { if (lang != language) viewModel.setLanguage(lang) }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp))
    // selectableGroup: TalkBack anuncia las opciones como un grupo de radio ("1 de 3")
    Column(Modifier.selectableGroup()) { content() }
}

/** Fila entera pulsable con un RadioButton (más fácil de tocar que el círculo solo). */
@Composable
private fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text, modifier = Modifier.padding(start = 12.dp))
    }
}
