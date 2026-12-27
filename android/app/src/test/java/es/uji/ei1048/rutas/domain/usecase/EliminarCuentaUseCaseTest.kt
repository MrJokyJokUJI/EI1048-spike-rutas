package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.SinSesionActivaException
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests unitarios de EliminarCuentaUseCase con un fake manual (ver ARQUITECTURA.md).
 */
class EliminarCuentaUseCaseTest {

    private class FakeAuthRepository(var sesion: Sesion? = null) : AuthRepository {
        var llamadas = 0
        var falloSimulado: Throwable? = null

        override suspend fun registrar(email: String, password: String): Sesion =
            Sesion(usuarioId = "id-1", email = email, token = "token-1").also { sesion = it }

        override suspend fun iniciarSesion(email: String, password: String): Sesion = registrar(email, password)

        override suspend fun cerrarSesion() {
            sesion = null
        }

        override suspend fun eliminarCuenta() {
            llamadas++
            falloSimulado?.let { throw it }
            sesion = null
        }

        override suspend fun sesionActual(): Sesion? = sesion
    }

    private val sesionPepito = Sesion("id-1", "pepito@email.com", "token-1")

    @Test
    fun `con sesion elimina la cuenta y cierra la sesion`() = runTest {
        val repositorio = FakeAuthRepository(sesionPepito)

        EliminarCuentaUseCase(repositorio)()

        assertEquals(1, repositorio.llamadas)
        assertNull(repositorio.sesionActual())
    }

    @Test
    fun `sin sesion lanza SinSesionActiva sin llamar al repositorio`() = runTest {
        val repositorio = FakeAuthRepository()

        val resultado = runCatching { EliminarCuentaUseCase(repositorio)() }

        assertTrue(resultado.exceptionOrNull() is SinSesionActivaException)
        assertEquals(0, repositorio.llamadas)
    }

    @Test
    fun `fallo del servidor se propaga y mantiene la sesion`() = runTest {
        val repositorio = FakeAuthRepository(sesionPepito).apply { falloSimulado = ServidorNoDisponibleException() }

        val resultado = runCatching { EliminarCuentaUseCase(repositorio)() }

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertNotNull(repositorio.sesionActual())
    }
}
