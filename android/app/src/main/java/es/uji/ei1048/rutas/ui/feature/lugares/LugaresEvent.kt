package es.uji.ei1048.rutas.ui.feature.lugares

/**
 * Eventos de usuario de la pantalla de lugares de interés (patrón MVVM, flujo unidireccional).
 */
sealed interface LugaresEvent {
    data class NombreCambiado(val nombre: String) : LugaresEvent
    data class LatitudCambiada(val latitud: String) : LugaresEvent
    data class LongitudCambiada(val longitud: String) : LugaresEvent
    data object GuardarLugar : LugaresEvent
    data object ErrorDescartado : LugaresEvent
    data object MensajeExitoDescartado : LugaresEvent
}
