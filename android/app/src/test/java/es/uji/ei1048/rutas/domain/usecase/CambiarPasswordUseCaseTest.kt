package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.CodigoVerificacionIncorrectoException
import es.uji.ei1048.rutas.domain.model.ContrasenaInvalidaException
import es.uji.ei1048.rutas.domain.model.ContrasenasNoCoincidenException
import es.uji.ei1048.rutas.domain.model.CredencialesInvalidasException
import es.uji.ei1048.rutas.domain.model.FormatoEmailInvalidoException
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.UsuarioNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests unitarios del caso de uso de cambio de contraseña (HU05).
 *
 * Sin mocks: se usa un fake manual del puerto [AuthRepository] (ver ARQUITECTURA.md).
 */
class CambiarPasswordUseCaseTest {

    private class FakeAuthRepository : AuthRepository {
        private val usuarios = mutableMapOf("pepito@email.com" to "pepitoPassword")
        private val codigos = mutableMapOf<String, String>()
        var sesion: Sesion? = null
        var llamadasCambio = 0
        var ultimoEmailEnviado: String? = null
        var ultimoCodigoEnviado: String? = null
        var servidorCaido = false

        override suspend fun registrar(email: String, password: String): Sesion {
            usuarios[email] = password
            return Sesion(usuarioId = "id-$email", email = email, token = "token-$email")
                .also { sesion = it }
        }

        override suspend fun iniciarSesion(email: String, password: String): Sesion {
            if (usuarios[email] != password) {
                sesion = null
                throw CredencialesInvalidasException()
            }
            return Sesion(usuarioId = "id-$email", email = email, token = "token-$email")
                .also { sesion = it }
        }

        override suspend fun cerrarSesion() {
            sesion = null
        }

        override suspend fun sesionActual(): Sesion? = sesion

        override suspend fun solicitarRestablecimientoPassword(email: String): String {
            if (servidorCaido) throw ServidorNoDisponibleException()
            if (!usuarios.containsKey(email)) throw UsuarioNoEncontradoException()
            return "482913".also { codigos[email] = it }
        }

        override suspend fun cambiarPassword(
            email: String,
            codigoSeguridad: String,
            nuevaPassword: String,
        ) {
            llamadasCambio++
            ultimoEmailEnviado = email
            ultimoCodigoEnviado = codigoSeguridad
            if (servidorCaido) throw ServidorNoDisponibleException()
            val esperado = codigos[email]
            if (esperado == null || esperado != codigoSeguridad) {
                throw CodigoVerificacionIncorrectoException()
            }
            usuarios[email] = nuevaPassword
            codigos.remove(email)
        }
    }

    @Test
    fun datosValidos_actualizaPasswordYDelegaEnRepositorio() = runTest {
        val repositorio = FakeAuthRepository()
        val codigo = repositorio.solicitarRestablecimientoPassword("pepito@email.com")
        val casoUso = CambiarPasswordUseCase(repositorio)

        casoUso(
            email = "  pepito@email.com ",
            codigoSeguridad = " $codigo ",
            nuevaPassword = "nuevaPassword123",
            confirmarPassword = "nuevaPassword123",
        )

        assertEquals(1, repositorio.llamadasCambio)
        assertEquals("pepito@email.com", repositorio.ultimoEmailEnviado)
        assertEquals(codigo, repositorio.ultimoCodigoEnviado)

        val intentoAntiguo = runCatching { repositorio.iniciarSesion("pepito@email.com", "pepitoPassword") }
        assertTrue(intentoAntiguo.exceptionOrNull() is CredencialesInvalidasException)

        val sesionNueva = repositorio.iniciarSesion("pepito@email.com", "nuevaPassword123")
        assertEquals("pepito@email.com", sesionNueva.email)
    }

    @Test
    fun codigoIncorrecto_lanzaCodigoVerificacionIncorrectoYMantienePasswordActual() = runTest {
        val repositorio = FakeAuthRepository()
        repositorio.solicitarRestablecimientoPassword("pepito@email.com")
        val casoUso = CambiarPasswordUseCase(repositorio)

        val resultado = runCatching {
            casoUso(
                email = "pepito@email.com",
                codigoSeguridad = "000000",
                nuevaPassword = "nuevaPassword123",
                confirmarPassword = "nuevaPassword123",
            )
        }

        assertTrue(resultado.exceptionOrNull() is CodigoVerificacionIncorrectoException)
        assertEquals("Código de verificación incorrecto", resultado.exceptionOrNull()?.message)
        val sesion = repositorio.iniciarSesion("pepito@email.com", "pepitoPassword")
        assertEquals("pepito@email.com", sesion.email)
    }

    @Test
    fun emailConFormatoInvalido_rechazaSinLlamarAlRepositorio() = runTest {
        val repositorio = FakeAuthRepository()
        val casoUso = CambiarPasswordUseCase(repositorio)

        val resultado = runCatching {
            casoUso(
                email = "pepito@invalido",
                codigoSeguridad = "482913",
                nuevaPassword = "nuevaPassword123",
                confirmarPassword = "nuevaPassword123",
            )
        }

        assertTrue(resultado.exceptionOrNull() is FormatoEmailInvalidoException)
        assertEquals(0, repositorio.llamadasCambio)
    }

    @Test
    fun codigoEnBlanco_rechazaSinLlamarAlRepositorio() = runTest {
        val repositorio = FakeAuthRepository()
        val casoUso = CambiarPasswordUseCase(repositorio)

        val resultado = runCatching {
            casoUso(
                email = "pepito@email.com",
                codigoSeguridad = "   ",
                nuevaPassword = "nuevaPassword123",
                confirmarPassword = "nuevaPassword123",
            )
        }

        assertTrue(resultado.exceptionOrNull() is CodigoVerificacionIncorrectoException)
        assertEquals(0, repositorio.llamadasCambio)
    }

    @Test
    fun passwordDemasiadoCorta_rechazaSinLlamarAlRepositorio() = runTest {
        val repositorio = FakeAuthRepository()
        val casoUso = CambiarPasswordUseCase(repositorio)

        val resultado = runCatching {
            casoUso(
                email = "pepito@email.com",
                codigoSeguridad = "482913",
                nuevaPassword = "12345",
                confirmarPassword = "12345",
            )
        }

        assertTrue(resultado.exceptionOrNull() is ContrasenaInvalidaException)
        assertEquals(0, repositorio.llamadasCambio)
    }

    @Test
    fun contrasenasNoCoinciden_rechazaSinLlamarAlRepositorio() = runTest {
        val repositorio = FakeAuthRepository()
        val casoUso = CambiarPasswordUseCase(repositorio)

        val resultado = runCatching {
            casoUso(
                email = "pepito@email.com",
                codigoSeguridad = "482913",
                nuevaPassword = "nuevaPassword123",
                confirmarPassword = "otraPassword456",
            )
        }

        assertTrue(resultado.exceptionOrNull() is ContrasenasNoCoincidenException)
        assertEquals(0, repositorio.llamadasCambio)
    }

    @Test
    fun servidorNoDisponible_propagaElError() = runTest {
        val repositorio = FakeAuthRepository().apply { servidorCaido = true }
        val casoUso = CambiarPasswordUseCase(repositorio)

        val resultado = runCatching {
            casoUso(
                email = "pepito@email.com",
                codigoSeguridad = "482913",
                nuevaPassword = "nuevaPassword123",
                confirmarPassword = "nuevaPassword123",
            )
        }

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }
}
