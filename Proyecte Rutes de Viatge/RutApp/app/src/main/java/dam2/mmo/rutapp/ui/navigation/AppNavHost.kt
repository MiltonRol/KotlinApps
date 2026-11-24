package dam2.mmo.rutapp.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dam2.mmo.rutapp.ui.ExploreViewModel
import dam2.mmo.rutapp.ui.SettingsViewModel
import dam2.mmo.rutapp.ui.TravelDiaryViewModel
import dam2.mmo.rutapp.ui.screens.FormScreen
import dam2.mmo.rutapp.ui.screens.HistoryScreen
import dam2.mmo.rutapp.ui.screens.MapScreen
import dam2.mmo.rutapp.ui.screens.PostalScreen
import dam2.mmo.rutapp.ui.screens.SettingsScreen
import kotlinx.serialization.Serializable

/*
 * Rutas tipadas de Navigation Compose: cada destino es un objeto @Serializable en vez de un String "map".
 * Así un error de escritura en el nombre de la ruta lo detecta el compilador.
 * No llevan argumentos: los datos viajan en el TravelDiaryViewModel compartido.
 */
@Serializable object FormRoute
@Serializable object MapRoute
@Serializable object PostalRoute
@Serializable object HistoryRoute
@Serializable object SettingsRoute

/**
 * Flujo lineal: Formulario -> Mapa+tiempo -> Postal. Histórico y Configuración se abren desde la barra superior.
 */
@Composable
fun AppNavHost(settingsViewModel: SettingsViewModel) {
    val navController = rememberNavController()
    // Creado FUERA de los composable { } de destino -> su dueño es la Activity, así lo comparten todas las pantallas.
    // (Dentro de un destino, cada pantalla tendría su propio ViewModel y no verían la misma ruta.)
    val diaryViewModel: TravelDiaryViewModel = viewModel(factory = TravelDiaryViewModel.Factory)
    // También a nivel de Activity: así el mapa de exploración conserva zona, marcas y cámara al volver atrás
    val exploreViewModel: ExploreViewModel = viewModel(factory = ExploreViewModel.Factory)

    NavHost(navController = navController, startDestination = FormRoute) {
        composable<FormRoute> {
            FormScreen(
                viewModel = diaryViewModel,
                exploreViewModel = exploreViewModel,
                onRouteCalculated = { navController.navigate(MapRoute) },
                onOpenHistory = { navController.navigate(HistoryRoute) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
            )
        }
        composable<MapRoute> {
            MapScreen(
                viewModel = diaryViewModel,
                onBack = { navController.popBackStack() },
                onGeneratePostal = {
                    diaryViewModel.saveCurrentRoute()   // se guarda en filesDir al generar la crónica
                    navController.navigate(PostalRoute)
                },
            )
        }
        composable<PostalRoute> {
            PostalScreen(
                viewModel = diaryViewModel,
                onBack = { navController.popBackStack() },
                onNewRoute = {
                    diaryViewModel.resetForm()
                    // Vuelve al formulario quitando Mapa y Postal de la pila (no se puede "volver atrás" a ellas)
                    navController.popBackStack(FormRoute, inclusive = false)
                },
            )
        }
        composable<HistoryRoute> {
            HistoryScreen(
                viewModel = diaryViewModel,
                onBack = { navController.popBackStack() },
                onOpenRoute = { entry ->
                    diaryViewModel.selectFromHistory(entry)
                    navController.navigate(MapRoute)
                },
            )
        }
        composable<SettingsRoute> {
            SettingsScreen(viewModel = settingsViewModel, onBack = { navController.popBackStack() })
        }
    }
}
