package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.VehiculoInvalidoException
import es.uji.ei1048.rutas.domain.repository.PreferenciasRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository

/**
 * Caso de uso: establecer un vehículo/modo de transporte por defecto para el cálculo de rutas (HU26).
 *
 * Requiere sesión iniciada y comprueba que el vehículo exista previamente en el garaje del usuario
 * antes de persistir la preferencia; si no está registrado devuelve [VehiculoInvalidoException] y
 * las preferencias permanecen inalteradas.
 */
class EstablecerVehiculoPorDefectoUseCase(
    private val preferenciasRepository: PreferenciasRepository,
    private val vehiculosRepository: VehiculosRepository,
) {
    suspend operator fun invoke(usuarioId: String, vehiculoId: String): Result<Unit> {
        if (usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }
        if (vehiculoId.isBlank()) {
            return Result.failure(VehiculoInvalidoException())
        }

        val vehiculosResult = vehiculosRepository.consultarVehiculos(usuarioId)
        val vehiculos = vehiculosResult.getOrElse { return Result.failure(it) }

        val registrado = vehiculos.any { it.id == vehiculoId }
        if (!registrado) {
            return Result.failure(VehiculoInvalidoException())
        }

        return preferenciasRepository.establecerVehiculoPorDefecto(
            usuarioId = usuarioId,
            vehiculoId = vehiculoId,
        )
    }
}
