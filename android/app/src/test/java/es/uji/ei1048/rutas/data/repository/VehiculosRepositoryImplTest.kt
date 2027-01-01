package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class VehiculosRepositoryImplTest {

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun repositorioMock(): VehiculosRepositoryImpl {
        val dataSource = VehiculosRemoteDataSource(
            supabaseUrl = server.url("/").toString(),
            supabaseAnonKey = "anon-key",
        )
        return VehiculosRepositoryImpl(
            remoteDataSource = dataSource,
            authTokenProvider = { "jwt-token" },
        )
    }

    @Test
    fun `en modo offline sin configuracion persiste y recupera vehiculos en memoria`() = runBlocking {
        val repository = VehiculosRepositoryImpl(
            VehiculosRemoteDataSource(supabaseUrl = "", supabaseAnonKey = ""),
        )
        val vehiculo = Vehiculo(
            id = "veh-test-1",
            usuarioId = "usuario-repo-test",
            nombre = "Seat Arona",
            tipoEnergia = TipoEnergia.COMBUSTIBLE,
            consumo = 6.1,
            kmRecorridos = 125.4,
        )

        val resultadoAlta = repository.altaVehiculo(vehiculo)
        assertTrue(resultadoAlta.isSuccess)

        val resultadoConsulta = repository.consultarVehiculos("usuario-repo-test")
        assertTrue(resultadoConsulta.isSuccess)
        val lista = resultadoConsulta.getOrThrow()
        assertEquals(1, lista.size)
        assertEquals("Seat Arona", lista.first().nombre)
        assertEquals(125.4, lista.first().kmRecorridos, 0.001)
    }

    @Test
    fun `consultarVehiculos con 200 devuelve lista con km_recorridos mapeados`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody(
                    """
                    [
                      {
                        "id": "v1",
                        "usuario_id": "u1",
                        "nombre": "SEAT Ibiza 2020",
                        "tipo_energia": "combustible",
                        "consumo": 5.8,
                        "km_recorridos": 125.4
                      }
                    ]
                    """.trimIndent(),
                ),
        )

        val resultado = repositorioMock().consultarVehiculos("u1")

        assertTrue(resultado.isSuccess)
        val vehiculo = resultado.getOrThrow().single()
        assertEquals("v1", vehiculo.id)
        assertEquals("SEAT Ibiza 2020", vehiculo.nombre)
        assertEquals(125.4, vehiculo.kmRecorridos, 0.001)
    }

    @Test
    fun `consultarVehiculos con usuario vacio devuelve UsuarioNoAutenticadoException`() = runBlocking {
        val resultado = repositorioMock().consultarVehiculos("")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `consultarVehiculos con error 503 devuelve ServidorNoDisponibleException`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503))

        val resultado = repositorioMock().consultarVehiculos("u1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals("Servidor no disponible", resultado.exceptionOrNull()?.message)
    }

    @Test
    fun `consultarVehiculos con servidor caido devuelve ServidorNoDisponibleException`() = runBlocking {
        val urlCaida = server.url("/").toString()
        server.shutdown()

        val repository = VehiculosRepositoryImpl(
            remoteDataSource = VehiculosRemoteDataSource(
                supabaseUrl = urlCaida,
                supabaseAnonKey = "anon-key",
            ),
        )

        val resultado = repository.consultarVehiculos("u1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `altaVehiculo con error 500 devuelve ServidorNoDisponibleException`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500))
        val vehiculo = Vehiculo(
            id = "v1",
            usuarioId = "u1",
            nombre = "Seat Ibiza",
            tipoEnergia = TipoEnergia.COMBUSTIBLE,
            consumo = 5.8,
        )

        val resultado = repositorioMock().altaVehiculo(vehiculo)

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }
}
