package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de [VehiculosRepositoryImpl] contra modo offline y [MockWebServer].
 */
class VehiculosRepositoryImplTest {

    private lateinit var servidor: MockWebServer
    private lateinit var repositoryRemoto: VehiculosRepositoryImpl

    @Before
    fun setUp() {
        servidor = MockWebServer()
        servidor.start()
        repositoryRemoto = VehiculosRepositoryImpl(
            remoteDataSource = VehiculosRemoteDataSource(
                client = OkHttpClient(),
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
    fun `altaVehiculo y consultarVehiculos persisten y recuperan vehiculos en modo offline`() = runBlocking {
        val repository = VehiculosRepositoryImpl(
            VehiculosRemoteDataSource(supabaseUrl = "", supabaseAnonKey = ""),
        )
        val vehiculo = Vehiculo(
            id = "veh-test-1",
            usuarioId = "usuario-repo-test",
            nombre = "Seat Arona",
            tipoEnergia = TipoEnergia.COMBUSTIBLE,
            consumo = 6.1,
        )

        val resultadoAlta = repository.altaVehiculo(vehiculo)
        assertTrue(resultadoAlta.isSuccess)

        val resultadoConsulta = repository.consultarVehiculos("usuario-repo-test")
        assertTrue(resultadoConsulta.isSuccess)
        val lista = resultadoConsulta.getOrThrow()
        assertEquals(1, lista.size)
        assertEquals("Seat Arona", lista.first().nombre)
        assertEquals(TipoEnergia.COMBUSTIBLE, lista.first().tipoEnergia)
        assertEquals(6.1, lista.first().consumo, 0.001)
    }

    @Test
    fun `consultarVehiculos filtra por usuario y devuelve la lista desde Supabase`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"id":"v1","usuario_id":"u1","nombre":"Seat León 1.5 TSI","tipo_energia":"COMBUSTIBLE","consumo":6.2,"km_recorridos":10.5,"favorito":false},
                   {"id":"v2","usuario_id":"u1","nombre":"Tesla Model 3","tipo_energia":"ELECTRICO","consumo":14.8,"km_recorridos":0.0,"favorito":true}]""",
            ),
        )

        val resultado = repositoryRemoto.consultarVehiculos("u1")

        assertTrue(resultado.isSuccess)
        val lista = resultado.getOrThrow()
        assertEquals(listOf("Seat León 1.5 TSI", "Tesla Model 3"), lista.map { it.nombre })
        assertEquals(10.5, lista[0].kmRecorridos, 0.001)
        val peticion = servidor.takeRequest()
        assertEquals("GET", peticion.method)
        assertTrue(peticion.path!!.contains("usuario_id=eq.u1"))
        assertEquals("Bearer token-usuario", peticion.getHeader("Authorization"))
    }

    @Test
    fun `consultarVehiculos sin usuario devuelve UsuarioNoAutenticadoException`() = runBlocking {
        val resultado = repositoryRemoto.consultarVehiculos("")

        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
        assertEquals(0, servidor.requestCount)
    }

    @Test
    fun `consultarVehiculos con error 5xx devuelve ServidorNoDisponibleException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        val resultado = repositoryRemoto.consultarVehiculos("u1")

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals("Servidor no disponible", resultado.exceptionOrNull()?.message)
    }

    @Test
    fun `consultarVehiculos con servidor caido devuelve ServidorNoDisponibleException`() = runBlocking {
        servidor.shutdown()

        val resultado = repositoryRemoto.consultarVehiculos("u1")

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `altaVehiculo con error 5xx devuelve ServidorNoDisponibleException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(500))
        val vehiculo = Vehiculo("v1", "u1", "Seat Arona", TipoEnergia.COMBUSTIBLE, 6.1)

        val resultado = repositoryRemoto.altaVehiculo(vehiculo)

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }
}
