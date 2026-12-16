package es.uji.ei1048.rutas.domain.model

/**
 * Excepciones de dominio del cálculo del coste de una ruta (HU18).
 */
sealed class CosteException(message: String) : IllegalArgumentException(message)

class DatosVehiculoIncompletosException(
    message: String = "Complete la información del vehículo: falta el consumo medio.",
) : CosteException(message)

class PrecioCarburanteInvalidoException(
    message: String = "El precio del carburante debe ser mayor que cero.",
) : CosteException(message)

class DistanciaInvalidaException(
    message: String = "La distancia de la ruta debe ser mayor que cero.",
) : CosteException(message)
