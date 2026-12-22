package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.TrayectoInvalidoException
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.RutasRepository

/**
 * Caso de uso: guardado de una ruta calculada (HU21).
 * Implementa el patrón Caso de uso / Interactor (ARQUITECTURA.md).
 *
 * Si la ruta no tiene un trayecto válido se rechaza sin llamar al backend.
 */
class GuardarRutaUseCase(
    private val rutasRepository: RutasRepository,
) {
    suspend operator fun invoke(ruta: RutaGuardada): Result<RutaGuardada> {
        if (ruta.usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }
        if (!ruta.tieneTrayectoValido()) {
            return Result.failure(TrayectoInvalidoException())
        }
        return rutasRepository.guardarRuta(ruta)
    }
}
