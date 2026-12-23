package es.uji.ei1048.rutas.domain.model

/**
 * Indica que no se puede calcular una ruta porque faltan lugares dados de alta
 * como prerrequisito (HU17).
 */
class FaltanPrerrequisitosLugaresException(
    message: String = "Faltan prerrequisitos: el origen y el destino deben estar dados de alta.",
) : Exception(message)
