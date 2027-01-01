package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.ConsumoVehiculoInvalidoException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoFactory
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository

/**
 * Caso de uso: Actualizar los datos de un vehículo existente (HU14).
 *
 * Valida las invariantes de negocio del vehículo mediante [VehiculoFactory]
 * antes de delegar la persistencia en el puerto [VehiculosRepository].
 */
class ActualizarVehiculoUseCase(
    private val vehiculosRepository: VehiculosRepository,
) {

    /**
     * Ejecuta la actualización de un vehículo del usuario autenticado.
     *
     * @param vehiculo Entidad con el identificador existente y los nuevos datos a guardar.
     * @return [Result.success] con el [Vehiculo] actualizado o [Result.failure] con la excepción correspondiente.
     */
    suspend operator fun invoke(vehiculo: Vehiculo): Result<Vehiculo> {
        return runCatching {
            val idLimpio = vehiculo.id.trim()
            if (idLimpio.isEmpty()) {
                throw VehiculoNoEncontradoException()
            }
            if (!vehiculo.consumo.isFinite()) {
                throw ConsumoVehiculoInvalidoException()
            }
            val vehiculoValidado = VehiculoFactory.crear(
                id = idLimpio,
                usuarioId = vehiculo.usuarioId,
                nombre = vehiculo.nombre,
                tipoEnergia = vehiculo.tipoEnergia,
                consumo = vehiculo.consumo,
                precioCarburante = vehiculo.precioCarburante,
                kmRecorridos = vehiculo.kmRecorridos,
                favorito = vehiculo.favorito,
            )
            vehiculosRepository.actualizarVehiculo(vehiculoValidado).getOrThrow()
        }
    }
}
