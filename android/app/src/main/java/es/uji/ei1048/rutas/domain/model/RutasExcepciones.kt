package es.uji.ei1048.rutas.domain.model

/**
 * Excepciones de dominio para las rutas guardadas (HU21–HU23).
 */
sealed class RutasException(message: String) : Exception(message)

class TrayectoInvalidoException(message: String = "Coordenadas o trayecto de la ruta inválidos") :
    RutasException(message)

class RutaNoEncontradaException(message: String = "La ruta guardada no existe") :
    RutasException(message)

class ServidorNoDisponibleException(message: String = "Servidor no disponible") :
    RutasException(message)
