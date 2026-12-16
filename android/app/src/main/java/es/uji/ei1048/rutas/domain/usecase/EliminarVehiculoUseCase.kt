package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository

/**
 * Caso de uso: eliminación de un vehículo (HU13).
 *
 * Requiere sesión iniciada. Devuelve el error del repositorio si el vehículo no existe
 * o el servidor no está disponible; en ese caso no se elimina nada.
 */
class EliminarVehiculoUseCase(
    private val vehiculosRepository: VehiculosRepository,
) {

    suspend operator fun invoke(usuarioId: String, vehiculoId: String): Result<Unit> {
        if (usuarioId.isBlank()) return Result.failure(UsuarioNoAutenticadoException())
        if (vehiculoId.isBlank()) return Result.failure(VehiculoNoEncontradoException())
        return vehiculosRepository.eliminarVehiculo(usuarioId, vehiculoId)
    }
}
