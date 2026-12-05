package es.uji.ei1048.rutas.domain.model

/**
 * Excepción lanzada cuando se intenta realizar una operación sin una sesión de usuario activa.
 *
 * Es transversal a los subsistemas (HU06, HU11, ...), por lo que vive en un
 * fichero propio en lugar de depender de las excepciones de otro feature.
 */
class UsuarioNoAutenticadoException(
    message: String = "Debe iniciar sesión para realizar esta operación.",
) : IllegalStateException(message)
