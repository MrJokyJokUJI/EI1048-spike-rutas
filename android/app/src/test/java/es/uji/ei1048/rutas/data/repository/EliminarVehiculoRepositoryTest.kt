package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de la eliminación en VehiculosRepositoryImpl contra un servidor HTTP local (MockWebServer).
 */
class EliminarVehiculoRepositoryTest {

    private lateinit var servidor: MockWebServer
    private lateinit var repository: VehiculosRepositoryImpl

    @Before
    fun setUp() {
        servidor = MockWebServer()
        servidor.start()
        repository = VehiculosRepositoryImpl(
            remoteDataSource = VehiculosRemoteDataSource(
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
    fun `envia DELETE filtrando por vehiculo y usuario`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"id":"v1","usuario_id":"usuario-1","nombre":"SEAT Ibiza 2020",
                   "tipo_energia":"COMBUSTIBLE","consumo":5.8}]"""
            )
        )

        val resultado = repository.eliminarVehiculo("usuario-1", "v1")

        assertTrue(resultado.isSuccess)
        val peticion = servidor.takeRequest()
        assertEquals("DELETE", peticion.method)
        assertEquals("/rest/v1/vehiculo?id=eq.v1&usuario_id=eq.usuario-1", peticion.path)
        assertEquals("Bearer token-usuario", peticion.getHeader("Authorization"))
    }

    @Test
    fun `si no se borra ninguna fila devuelve VehiculoNoEncontradoException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        assertTrue(
            repository.eliminarVehiculo("usuario-1", "v1").exceptionOrNull() is VehiculoNoEncontradoException,
        )
    }

    @Test
    fun `error 5xx se traduce a ServidorNoDisponibleException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        assertTrue(
            repository.eliminarVehiculo("usuario-1", "v1").exceptionOrNull() is ServidorNoDisponibleException,
        )
    }

    @Test
    fun `servidor caido se traduce a ServidorNoDisponibleException`() = runBlocking {
        servidor.shutdown()

        assertTrue(
            repository.eliminarVehiculo("usuario-1", "v1").exceptionOrNull() is ServidorNoDisponibleException,
        )
    }
}
