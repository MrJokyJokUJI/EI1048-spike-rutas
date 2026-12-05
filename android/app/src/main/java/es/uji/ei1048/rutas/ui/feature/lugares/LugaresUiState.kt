package es.uji.ei1048.rutas.ui.feature.lugares

import es.uji.ei1048.rutas.domain.model.LugarInteres

/**
 * Estado inmutable de la pantalla de lugares de interés (patrón MVVM).
 */
data class LugaresUiState(
    val nombre: String = "",
    val latitud: String = "",
    val longitud: String = "",
    val isLoading: Boolean = false,
    val ultimoLugarCreado: LugarInteres? = null,
    val mensajeExito: String? = null,
    val error: String? = null,
)
