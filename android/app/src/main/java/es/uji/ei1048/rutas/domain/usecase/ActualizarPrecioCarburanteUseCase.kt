package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.PrecioCarburanteRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository

/**
 * Caso de uso: obtener el precio vigente de la API externa para el tipo de energía del vehículo
 * y persistirlo en `vehiculo.precio_carburante` (HU16).
 *
 * Si la API externa falla, devuelve el fallo (para informar en la UI) y NO sobrescribe el último
 * precio guardado, de acuerdo con `ARQUITECTURA.md`.
 */
class ActualizarPrecioCarburanteUseCase(
    private val vehiculosRepository: VehiculosRepository,
    private val precioCarburanteRepository: PrecioCarburanteRepository,
) {

    suspend operator fun invoke(usuarioId: String, vehiculoId: String): Result<Double> {
        if (usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }

        val vehiculos = vehiculosRepository.consultarVehiculos(usuarioId)
            .getOrElse { return Result.failure(it) }
        val vehiculo = vehiculos.firstOrNull { it.id == vehiculoId }
            ?: return Result.failure(VehiculoNoEncontradoException())

        val precio = precioCarburanteRepository.obtenerPrecio(vehiculo.tipoEnergia)
            .getOrElse { return Result.failure(it) }

        if (!precio.isFinite() || precio <= 0.0) {
            return Result.failure(IllegalArgumentException("El precio del carburante debe ser mayor que cero"))
        }

        vehiculosRepository.actualizarPrecioCarburante(usuarioId, vehiculoId, precio)
            .getOrElse { return Result.failure(it) }

        return Result.success(precio)
    }
}
