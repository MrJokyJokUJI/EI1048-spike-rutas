package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.CodigoVerificacionIncorrectoException
import es.uji.ei1048.rutas.domain.model.ContrasenaInvalidaException
import es.uji.ei1048.rutas.domain.model.ContrasenasNoCoincidenException
import es.uji.ei1048.rutas.domain.model.FormatoEmailInvalidoException
import es.uji.ei1048.rutas.domain.repository.AuthRepository

/**
 * HU05: cambio de contraseña mediante código de verificación cuando el usuario
 * no la recuerda o la pierde.
 *
 * Valida formato de email, presencia de código, longitud mínima y coincidencia
 * de contraseñas antes de delegar en [AuthRepository].
 */
class CambiarPasswordUseCase(
    private val authRepository: AuthRepository,
) {
    suspend operator fun invoke(
        email: String,
        codigoSeguridad: String,
        nuevaPassword: String,
        confirmarPassword: String,
    ) {
        val emailLimpio = email.trim()
        if (!EMAIL_REGEX.matches(emailLimpio)) {
            throw FormatoEmailInvalidoException()
        }
        val codigoLimpio = codigoSeguridad.trim()
        if (codigoLimpio.isEmpty()) {
            throw CodigoVerificacionIncorrectoException()
        }
        if (nuevaPassword.length < MIN_LONGITUD_PASSWORD) {
            throw ContrasenaInvalidaException()
        }
        if (nuevaPassword != confirmarPassword) {
            throw ContrasenasNoCoincidenException()
        }
        authRepository.cambiarPassword(
            email = emailLimpio,
            codigoSeguridad = codigoLimpio,
            nuevaPassword = nuevaPassword,
        )
    }

    private companion object {
        const val MIN_LONGITUD_PASSWORD = 6
        val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")
    }
}
