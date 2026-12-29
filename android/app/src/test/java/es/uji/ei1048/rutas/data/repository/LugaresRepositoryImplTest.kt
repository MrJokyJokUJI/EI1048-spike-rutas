package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.domain.model.FalloConexionServidorException
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Punto
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de [LugaresRepositoryImpl] tanto en modo memoria (sin URL configurada)
 * como contra servidor HTTP local ([MockWebServer]) para HU06 y HU08.
 */
class LugaresRepositoryImplTest {

    private lateinit var dataSource: LugaresRemoteDataSource
    private lateinit var repository: LugaresRepositoryImpl
    private lateinit var servidor: MockWebServer
    private lateinit var repositoryRemoto: LugaresRepositoryImpl

    @Before
    fun setUp() {
        // Sin URL configurada opera en memoria local (modo demo/offline)
        dataSource = LugaresRemoteDataSource(supabaseUrl = "", supabaseAnonKey = "")
        repository = LugaresRepositoryImpl(remoteDataSource = dataSource)

        // Con URL configurada opera contra HTTP real (MockWebServer)
        servidor = MockWebServer()
        servidor.start()
        repositoryRemoto = LugaresRepositoryImpl(
            remoteDataSource = LugaresRemoteDataSource(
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
    fun `altaLugar guarda y consultarLugares devuelve el lugar guardado`() = runBlocking {
        val lugar = LugarInteres(
            id = "l1",
            usuarioId = "user-1",
            nombre = "Mirador de Madrid",
            coordenadas = Punto(40.4168, -3.7038),
        )

        val alta = repository.altaLugar(lugar)
        assertTrue(alta.isSuccess)
        assertEquals("Mirador de Madrid", alta.getOrThrow().nombre)

        val consulta = repository.consultarLugares("user-1")
        assertTrue(consulta.isSuccess)
        assertEquals(1, consulta.getOrThrow().size)
        assertEquals("Mirador de Madrid", consulta.getOrThrow().first().nombre)
    }

    @Test
    fun `existePorNombre distingue por usuario e ignora mayusculas`() = runBlocking {
        val lugar = LugarInteres(
            id = "l1",
            usuarioId = "user-1",
            nombre = "Casa",
            coordenadas = Punto(39.9864, -0.0513),
        )
        repository.altaLugar(lugar)

        assertTrue(repository.existePorNombre("user-1", "casa").getOrThrow())
        assertFalse(repository.existePorNombre("user-2", "Casa").getOrThrow())
    }

    @Test
    fun `consultarLugares remoto filtra por usuario con token y devuelve la lista completa`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[
                    {"id":"l1","usuario_id":"user-1","nombre":"Casa","latitud":39.9864,"longitud":-0.0513,"favorito":false,"visitas":0},
                    {"id":"l2","usuario_id":"user-1","nombre":"Trabajo","latitud":39.9920,"longitud":-0.0680,"favorito":true,"visitas":3}
                ]""",
            ),
        )

        val resultado = repositoryRemoto.consultarLugares("user-1")

        assertTrue(resultado.isSuccess)
        val lugares = resultado.getOrThrow()
        assertEquals(listOf("Casa", "Trabajo"), lugares.map { it.nombre })
        assertEquals(39.9864, lugares[0].coordenadas.latitud, 0.0001)
        assertEquals(true, lugares[1].favorito)
        assertEquals(3, lugares[1].visitas)

        val peticion = servidor.takeRequest()
        assertEquals("GET", peticion.method)
        assertEquals("/rest/v1/lugar_interes?usuario_id=eq.user-1", peticion.path)
        assertEquals("Bearer token-usuario", peticion.getHeader("Authorization"))
        assertEquals("clave-de-prueba", peticion.getHeader("apikey"))
    }

    @Test
    fun `consultarLugares remoto traduce error 5xx a FalloConexionServidorException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        val resultado = repositoryRemoto.consultarLugares("user-1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is FalloConexionServidorException)
    }

    @Test
    fun `consultarLugares remoto con servidor caido devuelve FalloConexionServidorException`() = runBlocking {
        servidor.shutdown()

        val resultado = repositoryRemoto.consultarLugares("user-1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is FalloConexionServidorException)
    }

    @Test
    fun `consultarLugares remoto ante error 4xx devuelve fallo`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"JWT expired"}"""))

        val resultado = repositoryRemoto.consultarLugares("user-1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is IllegalStateException)
    }
}
