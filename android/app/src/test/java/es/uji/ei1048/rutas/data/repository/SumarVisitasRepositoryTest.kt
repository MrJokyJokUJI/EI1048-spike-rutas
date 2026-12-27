package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de sumarVisitas en LugaresRepositoryImpl contra un servidor HTTP local (MockWebServer).
 */
class SumarVisitasRepositoryTest {

    private lateinit var servidor: MockWebServer
    private lateinit var repository: LugaresRepositoryImpl

    @Before
    fun setUp() {
        servidor = MockWebServer()
        servidor.start()
        repository = LugaresRepositoryImpl(
            remoteDataSource = LugaresRemoteDataSource(
                supabaseUrl = servidor.url("/").toString(),
                supabaseAnonKey = "clave-de-prueba",
            ),
            authTokenProvider = { "token-usuario" },
        )
    }

    @After
    fun tearDown() {
        servidor.shutdown()
    }

    @Test
    fun `llama a la funcion sumar_visitas con los lugares y el token`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(204))

        assertTrue(repository.sumarVisitas(listOf("l1", "l2")).isSuccess)

        val peticion = servidor.takeRequest()
        assertEquals("/rest/v1/rpc/sumar_visitas", peticion.path)
        assertEquals("Bearer token-usuario", peticion.getHeader("Authorization"))
        assertEquals("""{"lugar_ids":["l1","l2"]}""", peticion.body.readUtf8())
    }

    @Test
    fun `error 5xx se traduce a ServidorNoDisponibleException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        assertTrue(repository.sumarVisitas(listOf("l1")).exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `error 4xx se devuelve como fallo`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(404))

        assertTrue(repository.sumarVisitas(listOf("l1")).exceptionOrNull() is IllegalStateException)
    }
}
