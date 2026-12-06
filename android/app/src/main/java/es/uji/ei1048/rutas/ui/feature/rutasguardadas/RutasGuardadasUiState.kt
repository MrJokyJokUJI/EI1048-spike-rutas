package es.uji.ei1048.rutas.ui.feature.rutasguardadas

import es.uji.ei1048.rutas.domain.model.RutaGuardada

/**
 * Estado inmutable de la pantalla de rutas guardadas (HU22).
 *
 * Contiene todo el estado reactivo que dibuja la vista (patrón MVVM + Observer).
 */
data class RutasGuardadasUiState(
    val rutas: List<RutaGuardada> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)
