package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.ElementoNoEncontradoException
import es.uji.ei1048.rutas.domain.model.TipoElementoFavorito
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.FavoritosRepository

/**
 * Caso de uso: marcar o desmarcar como favorito un elemento de la aplicación (HU25).
 *
 * Requiere sesión iniciada. Si el identificador del elemento está vacío o el elemento
 * no existe en la cuenta del usuario devuelve [ElementoNoEncontradoException] sin
 * alterar la base de datos.
 */
class MarcarFavoritoUseCase(
    private val favoritosRepository: FavoritosRepository,
) {
    suspend operator fun invoke(
        usuarioId: String,
        tipo: TipoElementoFavorito,
        elementoId: String,
        favorito: Boolean,
    ): Result<Unit> {
        if (usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }
        if (elementoId.isBlank()) {
            return Result.failure(ElementoNoEncontradoException())
        }
        return favoritosRepository.marcarFavorito(
            usuarioId = usuarioId,
            tipo = tipo,
            elementoId = elementoId,
            favorito = favorito,
        )
    }
}
