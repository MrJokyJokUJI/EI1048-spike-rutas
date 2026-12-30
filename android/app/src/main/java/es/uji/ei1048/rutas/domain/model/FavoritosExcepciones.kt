package es.uji.ei1048.rutas.domain.model

/**
 * Excepciones de dominio para el subsistema de Favoritos (HU25).
 */
sealed class FavoritosException(message: String) : Exception(message)

/**
 * Se lanza cuando se intenta marcar o desmarcar como favorito un elemento
 * que no existe en la cuenta del usuario (HU25).
 */
class ElementoNoEncontradoException(
    message: String = "El elemento especificado no existe",
) : FavoritosException(message)
