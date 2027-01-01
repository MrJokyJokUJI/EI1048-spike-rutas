package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.RutaNoEncontradaException
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.RutasRepository

/**
 * Caso de uso para eliminar una ruta guardada del usuario (HU23).
 *
 * Código Kotlin puro: solo depende del puerto [RutasRepository] y las excepciones de dominio.
 */
class EliminarRutaGuardadaUseCase(
    private val rutasRepository: RutasRepository,
) {
    /**
     * Elimina la ruta [rutaId] perteneciente a [usuarioId].
     *
     * @return [Result.success] si se eliminó correctamente, o [Result.failure] con
     * [UsuarioNoAutenticadoException], [RutaNoEncontradaException] o `ServidorNoDisponibleException`.
     */
    suspend operator fun invoke(usuarioId: String, rutaId: String): Result<Unit> {
        if (usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }
        if (rutaId.isBlank()) {
            return Result.failure(RutaNoEncontradaException())
        }
        return rutasRepository.eliminarRutaGuardada(usuarioId, rutaId)
    }
}
