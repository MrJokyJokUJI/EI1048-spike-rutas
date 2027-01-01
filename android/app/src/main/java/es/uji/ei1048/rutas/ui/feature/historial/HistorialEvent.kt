package es.uji.ei1048.rutas.ui.feature.historial

/**
 * Eventos de la pantalla de historial de rutas realizadas (HU24).
 */
sealed interface HistorialEvent {
    data object Cargar : HistorialEvent
    data object ErrorDescartado : HistorialEvent
}
