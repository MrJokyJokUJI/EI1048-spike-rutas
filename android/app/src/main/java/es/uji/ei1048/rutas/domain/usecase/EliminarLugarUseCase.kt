package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.LugarNoEncontradoException
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.LugaresRepository

/**
 * Caso de uso: eliminación de un lugar de interés (HU09).
 *
 * Requiere sesión iniciada. Devuelve [LugarNoEncontradoException] si el lugar
 * no existe o el identificador está vacío, sin alterar la persistencia.
 */
class EliminarLugarUseCase(
    private val lugaresRepository: LugaresRepository,
) {
    suspend operator fun invoke(usuarioId: String, lugarId: String): Result<Unit> {
        if (usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }
        if (lugarId.isBlank()) {
            return Result.failure(LugarNoEncontradoException())
        }
        return lugaresRepository.eliminarLugar(usuarioId = usuarioId, lugarId = lugarId)
    }
}
