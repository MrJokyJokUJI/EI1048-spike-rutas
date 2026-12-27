package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.AuthRemoteDataSource
import es.uji.ei1048.rutas.domain.model.AuthException
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de la eliminación de cuenta en AuthRepositoryImpl contra un servidor HTTP local (MockWebServer).
 */
class EliminarCuentaRepositoryTest {

    private lateinit var servidor: MockWebServer
    private lateinit var repository: AuthRepositoryImpl

    @Before
    fun setUp() = runBlocking {
        servidor = MockWebServer()
        servidor.start()
        repository = AuthRepositoryImpl(
            AuthRemoteDataSource(supabaseUrl = servidor.url("/").toString(), supabaseAnonKey = "clave-de-prueba"),
        )
        servidor.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"access_token":"token-usuario","user":{"id":"usuario-1","email":"pepito@email.com"}}"""
            )
        )
        repository.iniciarSesion("pepito@email.com", "pepitoPassword")
        servidor.takeRequest()
        Unit
    }

    @After
    fun tearDown() {
        servidor.shutdown()
    }

    @Test
    fun `llama a la funcion eliminar_cuenta con el token del usuario`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(204))

        repository.eliminarCuenta()

        val peticion = servidor.takeRequest()
        assertEquals("POST", peticion.method)
        assertEquals("/rest/v1/rpc/eliminar_cuenta", peticion.path)
        assertEquals("Bearer token-usuario", peticion.getHeader("Authorization"))
        assertNull(repository.sesionActual())
    }

    @Test
    fun `error 5xx se traduce a ServidorNoDisponibleException y mantiene la sesion`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        val resultado = runCatching { repository.eliminarCuenta() }

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertNotNull(repository.sesionActual())
    }

    @Test
    fun `error 4xx se devuelve como AuthException y mantiene la sesion`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(404))

        val resultado = runCatching { repository.eliminarCuenta() }

        assertTrue(resultado.exceptionOrNull() is AuthException)
        assertNotNull(repository.sesionActual())
    }
}
