package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.RutasRepository

/**
 * Caso de uso: consulta del listado de rutas guardadas (HU22).
 * Implementa el patrón Caso de uso / Interactor (ARQUITECTURA.md).
 */
class ConsultarRutasGuardadasUseCase(
    private val rutasRepository: RutasRepository,
) {
    suspend operator fun invoke(usuarioId: String): Result<List<RutaGuardada>> {
        if (usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }
        return rutasRepository.consultarRutasGuardadas(usuarioId)
    }
}
