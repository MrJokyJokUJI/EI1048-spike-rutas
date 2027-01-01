package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository

/**
 * Caso de uso para consultar el número de kilómetros recorridos con un vehículo (HU15).
 *
 * Código Kotlin puro: solo depende del puerto [VehiculosRepository] y del modelo de dominio.
 */
class ConsultarKmVehiculoUseCase(
    private val vehiculosRepository: VehiculosRepository,
) {
    /**
     * Devuelve los kilómetros recorridos acumulados del vehículo [vehiculoId] del usuario [usuarioId].
     *
     * @throws UsuarioNoAutenticadoException encapsulada en [Result.failure] si [usuarioId] está vacío.
     * @throws VehiculoNoEncontradoException encapsulada en [Result.failure] si el vehículo no existe.
     */
    suspend operator fun invoke(
        usuarioId: String,
        vehiculoId: String,
    ): Result<Double> {
        if (usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }
        if (vehiculoId.isBlank()) {
            return Result.failure(VehiculoNoEncontradoException())
        }

        return vehiculosRepository.consultarVehiculos(usuarioId).mapCatching { vehiculos ->
            val vehiculo = vehiculos.find { it.id == vehiculoId }
                ?: throw VehiculoNoEncontradoException()
            vehiculo.kmRecorridos
        }
    }
}
