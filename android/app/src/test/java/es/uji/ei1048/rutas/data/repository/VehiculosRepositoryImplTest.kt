package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de [VehiculosRepositoryImpl] (modo memoria y contra servidor HTTP local [MockWebServer]).
 */
class VehiculosRepositoryImplTest {

    private lateinit var remoteDataSource: VehiculosRemoteDataSource
    private lateinit var repository: VehiculosRepositoryImpl
    private lateinit var servidor: MockWebServer
    private lateinit var repositoryRemoto: VehiculosRepositoryImpl

    private val vehiculoBase = Vehiculo(
        id = "veh-test-1",
        usuarioId = "usuario-repo-test",
        nombre = "Coche gasolina",
        tipoEnergia = TipoEnergia.COMBUSTIBLE,
        consumo = 5.8,
    )

    @Before
    fun setUp() {
        // En modo offline/testing sin URLs externas usa el almacén seguro en memoria
        remoteDataSource = VehiculosRemoteDataSource()
        repository = VehiculosRepositoryImpl(remoteDataSource)

        servidor = MockWebServer()
        servidor.start()
        repositoryRemoto = VehiculosRepositoryImpl(
            remoteDataSource = VehiculosRemoteDataSource(
                client = OkHttpClient(),
                supabaseUrl = servidor.url("/").toString(),
                supabaseAnonKey = "clave-anon-prueba",
            ),
            authTokenProvider = { "token-usuario" },
        )
    }

    @After
    fun tearDown() {
        servidor.shutdown()
    }

    @Test
    fun `altaVehiculo y consultarVehiculos persisten y recuperan vehiculos correctamente`() = runBlocking {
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
    fun `actualizarVehiculo en modo memoria modifica el registro existente`() = runBlocking {
        repository.altaVehiculo(vehiculoBase).getOrThrow()

        val resultado = repository.actualizarVehiculo(vehiculoBase.copy(consumo = 6.0))

        assertTrue(resultado.isSuccess)
        assertEquals(6.0, resultado.getOrThrow().consumo, 0.001)
        val lista = repository.consultarVehiculos("usuario-repo-test").getOrThrow()
        assertEquals(6.0, lista.first().consumo, 0.001)
    }

    @Test
    fun `actualizarVehiculo envia PATCH a PostgREST y devuelve el vehiculo actualizado`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"id":"veh-test-1","usuario_id":"usuario-repo-test","nombre":"Coche gasolina",
                   "tipo_energia":"COMBUSTIBLE","consumo":6.0,"precio_carburante":null,
                   "km_recorridos":0.0,"favorito":false}]""",
            ),
        )

        val resultado = repositoryRemoto.actualizarVehiculo(vehiculoBase.copy(consumo = 6.0))

        assertTrue(resultado.isSuccess)
        val actualizado = resultado.getOrThrow()
        assertEquals("veh-test-1", actualizado.id)
        assertEquals("Coche gasolina", actualizado.nombre)
        assertEquals(TipoEnergia.COMBUSTIBLE, actualizado.tipoEnergia)
        assertEquals(6.0, actualizado.consumo, 0.001)

        val peticion = servidor.takeRequest()
        assertEquals("PATCH", peticion.method)
        assertEquals("/rest/v1/vehiculo?id=eq.veh-test-1&usuario_id=eq.usuario-repo-test", peticion.path)
        assertEquals("clave-anon-prueba", peticion.getHeader("apikey"))
        assertEquals("Bearer token-usuario", peticion.getHeader("Authorization"))
        assertEquals("return=representation", peticion.getHeader("Prefer"))
        val body = JSONObject(peticion.body.readUtf8())
        assertEquals("Coche gasolina", body.getString("nombre"))
        assertEquals("COMBUSTIBLE", body.getString("tipo_energia"))
        assertEquals(6.0, body.getDouble("consumo"), 0.001)
    }

    @Test
    fun `actualizarVehiculo devuelve VehiculoNoEncontradoException si PostgREST devuelve lista vacia`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        val resultado = repositoryRemoto.actualizarVehiculo(vehiculoBase.copy(consumo = 6.0))

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is VehiculoNoEncontradoException)
    }

    @Test
    fun `actualizarVehiculo traduce error 5xx a ServidorNoDisponibleException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        val resultado = repositoryRemoto.actualizarVehiculo(vehiculoBase.copy(consumo = 6.0))

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `actualizarVehiculo con servidor caido devuelve ServidorNoDisponibleException`() = runBlocking {
        servidor.shutdown()

        val resultado = repositoryRemoto.actualizarVehiculo(vehiculoBase.copy(consumo = 6.0))

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }
}
