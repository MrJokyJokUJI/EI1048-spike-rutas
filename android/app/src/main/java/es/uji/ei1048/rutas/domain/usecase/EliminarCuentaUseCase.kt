package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.SinSesionActivaException
import es.uji.ei1048.rutas.domain.repository.AuthRepository

/**
 * HU04: eliminación de la cuenta del usuario y de sus datos asociados.
 *
 * Si no hay ninguna sesión activa se rechaza con [SinSesionActivaException]
 * sin llamar al backend.
 */
class EliminarCuentaUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke() {
        authRepository.sesionActual() ?: throw SinSesionActivaException()
        authRepository.eliminarCuenta()
    }
}
