package es.uji.ei1048.rutas.domain.model

/**
 * Excepciones de dominio para el subsistema de Preferencias (HU26–HU28).
 */
sealed class PreferenciasException(message: String) : Exception(message)

/**
 * Se lanza cuando se intenta establecer como predeterminado un vehículo o modo
 * de transporte que no está registrado en el garaje del usuario (HU26).
 */
class VehiculoInvalidoException(
    message: String = "El vehículo especificado no está registrado en tu garaje",
) : PreferenciasException(message)
