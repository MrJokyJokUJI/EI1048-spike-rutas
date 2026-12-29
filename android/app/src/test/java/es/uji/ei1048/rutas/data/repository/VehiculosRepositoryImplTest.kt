package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class VehiculosRepositoryImplTest {

    private lateinit var remoteDataSource: VehiculosRemoteDataSource
    private lateinit var repository: VehiculosRepositoryImpl

    @Before
    fun setUp() {
        // En modo offline/testing sin URLs externas usa el almacén seguro en memoria
        remoteDataSource = VehiculosRemoteDataSource()
        repository = VehiculosRepositoryImpl(remoteDataSource)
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
    fun `actualizarPrecioCarburante en modo offline actualiza el vehiculo existente`() = runBlocking {
        val repo = VehiculosRepositoryImpl(VehiculosRemoteDataSource())
        val vehiculo = Vehiculo(
            id = "veh-precio-1",
            usuarioId = "user-precio",
            nombre = "Seat Arona",
            tipoEnergia = TipoEnergia.COMBUSTIBLE,
            consumo = 6.0,
        )
        repo.altaVehiculo(vehiculo).getOrThrow()

        val resultado = repo.actualizarPrecioCarburante("user-precio", "veh-precio-1", 1.68)

        assertTrue(resultado.isSuccess)
        assertEquals(1.68, resultado.getOrThrow().precioCarburante!!, 0.0001)
        assertEquals(
            1.68,
            repo.consultarVehiculos("user-precio").getOrThrow().single().precioCarburante!!,
            0.0001,
        )
    }

    @Test
    fun `actualizarPrecioCarburante con vehiculo inexistente devuelve VehiculoNoEncontradoException`() =
        runBlocking {
            val repo = VehiculosRepositoryImpl(VehiculosRemoteDataSource())

            val resultado = repo.actualizarPrecioCarburante("user-precio", "no-existe", 1.68)

            assertTrue(resultado.exceptionOrNull() is VehiculoNoEncontradoException)
        }

    @Test
    fun `actualizarPrecioCarburante contra PostgREST hace PATCH y parsea respuesta`() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """[{"id":"v1","usuario_id":"u1","nombre":"Ibiza","tipo_energia":"COMBUSTIBLE","consumo":5.8,"precio_carburante":1.72,"km_recorridos":0.0,"favorito":false}]""",
                ),
            )
            val repo = VehiculosRepositoryImpl(
                VehiculosRemoteDataSource(
                    supabaseUrl = server.url("/").toString(),
                    supabaseAnonKey = "anon",
                ),
                authTokenProvider = { "jwt-user" },
            )

            val resultado = repo.actualizarPrecioCarburante("u1", "v1", 1.72)

            assertTrue(resultado.isSuccess)
            assertEquals(1.72, resultado.getOrThrow().precioCarburante!!, 0.0001)
            val request = server.takeRequest()
            assertEquals("PATCH", request.method)
            assertTrue(request.path!!.contains("id=eq.v1"))
            assertTrue(request.path!!.contains("usuario_id=eq.u1"))
            assertEquals("Bearer jwt-user", request.getHeader("Authorization"))
            assertTrue(request.body.readUtf8().contains("precio_carburante"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `actualizarPrecioCarburante con respuesta vacia devuelve VehiculoNoEncontradoException`() =
        runBlocking {
            val server = MockWebServer()
            server.start()
            try {
                server.enqueue(MockResponse().setResponseCode(200).setBody("[]"))
                val repo = VehiculosRepositoryImpl(
                    VehiculosRemoteDataSource(
                        supabaseUrl = server.url("/").toString(),
                        supabaseAnonKey = "anon",
                    ),
                )

                val resultado = repo.actualizarPrecioCarburante("u1", "v1", 1.72)

                assertTrue(resultado.exceptionOrNull() is VehiculoNoEncontradoException)
            } finally {
                server.shutdown()
            }
        }

    @Test
    fun `actualizarPrecioCarburante sin servidor devuelve ServidorNoDisponibleException`() = runBlocking {
        val repo = VehiculosRepositoryImpl(
            VehiculosRemoteDataSource(supabaseUrl = "http://127.0.0.1:1", supabaseAnonKey = "anon"),
        )

        val resultado = repo.actualizarPrecioCarburante("u1", "v1", 1.72)

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals("Servidor no disponible", resultado.exceptionOrNull()?.message)
    }
}
