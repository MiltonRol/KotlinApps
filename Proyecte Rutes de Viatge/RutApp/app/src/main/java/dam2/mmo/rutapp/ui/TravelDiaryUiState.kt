package dam2.mmo.rutapp.ui

import androidx.annotation.StringRes
import dam2.mmo.rutapp.data.RouteError
import dam2.mmo.rutapp.model.Difficulty
import dam2.mmo.rutapp.model.RouteEntry
import dam2.mmo.rutapp.model.RouteType
import dam2.mmo.rutapp.model.TrackPoint

/**
 * Estado ÚNICO de la UI (patrón de FormularisCompose): las pantallas solo leen este objeto inmutable
 * y el ViewModel lo sustituye por una copia nueva (.copy) en cada cambio.
 *
 * Los errores son @StringRes (Int) y no String: así el ViewModel no depende del idioma y,
 * si el usuario cambia de idioma, el mensaje se vuelve a traducir solo.
 */
data class TravelDiaryUiState(
    // --- Campos del formulario ---
    val routeName: String = "",
    @param:StringRes val routeNameError: Int? = null,
    val startPoint: String = "",
    @param:StringRes val startPointError: Int? = null,
    val destination: String = "",
    @param:StringRes val destinationError: Int? = null,
    // Coordenadas si inicio/destino se eligieron en el mapa (null = escritos a mano: se geocodifican)
    val startCoords: TrackPoint? = null,
    val destinationCoords: TrackPoint? = null,
    // Puntos de paso del sendero marcado elegido, para que la ruta calculada lo siga
    val viaPoints: List<TrackPoint> = emptyList(),
    val routeType: RouteType = RouteType.SENDERISMO,
    val difficulty: Difficulty = Difficulty.MODERADA,
    val budgetText: String = "",            // texto tal cual lo escribe el usuario ("12,5"); se convierte al validar
    @param:StringRes val budgetError: Int? = null,
    val date: String? = null,               // ISO "yyyy-MM-dd"; null = aún no elegida
    val isSolo: Boolean = false,
    val notes: String = "",
    val isFormValid: Boolean = false,

    // --- Cálculo de ruta + tiempo ---
    val isCalculating: Boolean = false,
    val calcError: RouteError? = null,
    /** "Evento" de navegación como estado: FormScreen navega al verlo a true y avisa con onMapNavigationHandled(). */
    val navigateToMap: Boolean = false,

    // --- Ruta que se muestra en Mapa y Postal (recién calculada o abierta del histórico) ---
    val currentRoute: RouteEntry? = null,

    // --- Histórico guardado en filesDir ---
    val history: List<RouteEntry> = emptyList(),
)
