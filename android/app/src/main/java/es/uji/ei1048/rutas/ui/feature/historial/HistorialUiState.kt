package es.uji.ei1048.rutas.ui.feature.historial

import es.uji.ei1048.rutas.domain.model.RutaRealizada

/**
 * Estado inmutable de la pantalla de historial de rutas realizadas (HU24).
 */
data class HistorialUiState(
    val rutas: List<RutaRealizada> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
)
