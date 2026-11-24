package dam2.mmo.rutapp.di

import android.content.Context
import dam2.mmo.rutapp.BuildConfig
import dam2.mmo.rutapp.data.ExploreRepository
import dam2.mmo.rutapp.data.RouteRepository
import dam2.mmo.rutapp.data.SettingsRepository
import dam2.mmo.rutapp.data.StorageRepository
import dam2.mmo.rutapp.data.remote.AppJson
import dam2.mmo.rutapp.data.remote.OpenMeteoApi
import dam2.mmo.rutapp.data.remote.OrsApi
import dam2.mmo.rutapp.data.remote.OverpassApi
import dam2.mmo.rutapp.data.remote.WaymarkedTrailsApi
import dam2.mmo.rutapp.data.remote.createHttpClient

/**
 * Inyección de dependencias "a mano": crea una sola vez cada pieza y las conecta.
 * Alternativa descartada: Hilt/Koin, más potentes pero añaden mucha magia para un proyecto de este tamaño.
 * Recibe el applicationContext (nunca una Activity) para no retener pantallas destruidas en memoria.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val httpClient = createHttpClient(AppJson)

    val routeRepository = RouteRepository(
        ors = OrsApi(httpClient, BuildConfig.ORS_API_KEY),
        meteo = OpenMeteoApi(httpClient, AppJson),
    )
    val exploreRepository = ExploreRepository(
        overpass = OverpassApi(httpClient),
        waymarked = WaymarkedTrailsApi(httpClient),
    )
    val storageRepository = StorageRepository(appContext, AppJson)
    val settingsRepository = SettingsRepository(appContext)
}
