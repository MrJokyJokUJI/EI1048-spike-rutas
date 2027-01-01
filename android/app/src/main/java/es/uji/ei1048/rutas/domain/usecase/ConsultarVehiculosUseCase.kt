package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository

/**
 * Caso de uso: Consultar la lista de vehículos dados de alta por el usuario (HU12).
 *
 * Valida que exista un usuario autenticado y delega la consulta en [VehiculosRepository].
 */
class ConsultarVehiculosUseCase(
    private val vehiculosRepository: VehiculosRepository,
) {
    suspend operator fun invoke(usuarioId: String): Result<List<Vehiculo>> {
        if (usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }
        return vehiculosRepository.consultarVehiculos(usuarioId)
    }
}
