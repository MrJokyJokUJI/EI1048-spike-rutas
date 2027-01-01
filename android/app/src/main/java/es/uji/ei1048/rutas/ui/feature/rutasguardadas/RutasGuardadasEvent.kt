package es.uji.ei1048.rutas.ui.feature.rutasguardadas

/**
 * Eventos de la pantalla de rutas guardadas (flujo unidireccional hacia la ViewModel).
 */
sealed interface RutasGuardadasEvent {
    data object Cargar : RutasGuardadasEvent
    data class Eliminar(val rutaId: String) : RutasGuardadasEvent
    data object ErrorDescartado : RutasGuardadasEvent
}
