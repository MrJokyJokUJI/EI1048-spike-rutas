package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository

/**
 * Caso de uso: consultar el último precio de carburante guardado de un vehículo (HU16).
 *
 * Lee `vehiculo.precio_carburante` sin llamar a la API externa y sin modificar la base de datos,
 * de modo que el precio está disponible para el cálculo del coste estimado de las rutas (HU18).
 */
class ConsultarPrecioCarburanteUseCase(
    private val vehiculosRepository: VehiculosRepository,
) {

    suspend operator fun invoke(usuarioId: String, vehiculoId: String): Result<Double> {
        if (usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }

        val vehiculos = vehiculosRepository.consultarVehiculos(usuarioId)
            .getOrElse { return Result.failure(it) }
        val vehiculo = vehiculos.firstOrNull { it.id == vehiculoId }
            ?: return Result.failure(VehiculoNoEncontradoException())

        val precio = vehiculo.precioCarburante
        return if (precio != null && precio.isFinite() && precio > 0.0) {
            Result.success(precio)
        } else {
            Result.failure(
                IllegalStateException("El vehículo todavía no tiene un precio de carburante guardado"),
            )
        }
    }
}
