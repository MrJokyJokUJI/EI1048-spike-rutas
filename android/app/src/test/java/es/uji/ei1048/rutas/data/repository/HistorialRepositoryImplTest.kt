package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.HistorialRemoteDataSource
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaRealizada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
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
 * Tests unitarios de HistorialRepositoryImpl contra MockWebServer (HU24).
 */
class HistorialRepositoryImplTest {

    private lateinit var servidor: MockWebServer
    private lateinit var repository: HistorialRepositoryImpl

    private val ruta = RutaRealizada(
        usuarioId = "usuario-1",
        origen = "Castellón",
        destino = "Valencia",
        modo = "COCHE",
        distanciaKm = 74.0,
        duracionMin = 55.0,
        fecha = "2026-12-01T10:00:00Z",
        trayecto = listOf(Punto(39.9864, -0.0499), Punto(39.4699, -0.3763)),
        precioCarburante = 1.55,
        coste = 7.11,
    )

    @Before
    fun setUp() {
        servidor = MockWebServer()
        servidor.start()
        repository = HistorialRepositoryImpl(
            remoteDataSource = HistorialRemoteDataSource(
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
    fun `registrarRutaRealizada envia POST y devuelve la ruta creada`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """[{"id":"h1","usuario_id":"usuario-1","origen":"Castellón","destino":"Valencia",
                   "modo":"COCHE","distancia_km":74.0,"duracion_min":55.0,"fecha":"2026-12-01T10:00:00Z",
                   "trayecto":[{"lat":39.9864,"lon":-0.0499},{"lat":39.4699,"lon":-0.3763}],
                   "precio_carburante":1.55,"coste":7.11,"favorito":false}]""",
            ),
        )

        val resultado = repository.registrarRutaRealizada(ruta)

        assertTrue(resultado.isSuccess)
        assertEquals("h1", resultado.getOrThrow().id)
        assertEquals(7.11, resultado.getOrThrow().coste!!, 0.001)
        val peticion = servidor.takeRequest()
        assertEquals("POST", peticion.method)
        assertEquals("/rest/v1/ruta_realizada", peticion.path)
        assertEquals("Bearer token-usuario", peticion.getHeader("Authorization"))
    }

    @Test
    fun `consultarHistorial filtra por usuario y devuelve las rutas`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"id":"h2","usuario_id":"usuario-1","origen":"Atocha","destino":"Puerta de Alcalá",
                   "modo":"A_PIE","distancia_km":1.6,"duracion_min":20.0,"fecha":"2026-12-02T18:30:00Z","trayecto":[]},
                   {"id":"h1","usuario_id":"usuario-1","origen":"Castellón","destino":"Valencia",
                   "modo":"COCHE","distancia_km":74.0,"duracion_min":55.0,"fecha":"2026-12-01T10:00:00Z","trayecto":[]}]""",
            ),
        )

        val resultado = repository.consultarHistorial("usuario-1")

        assertTrue(resultado.isSuccess)
        assertEquals(
            listOf("Atocha - Puerta de Alcalá", "Castellón - Valencia"),
            resultado.getOrThrow().map { it.nombre },
        )
        val path = servidor.takeRequest().path.orEmpty()
        assertTrue(path.contains("usuario_id=eq.usuario-1"))
        assertTrue(path.contains("order=fecha.desc"))
    }

    @Test
    fun `consultarHistorial con usuario vacio devuelve UsuarioNoAutenticadoException`() = runBlocking {
        val resultado = repository.consultarHistorial("")

        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
        assertEquals(0, servidor.requestCount)
    }

    @Test
    fun `error 503 se traduce a ServidorNoDisponibleException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        val resultado = repository.consultarHistorial("usuario-1")

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals("Servidor no disponible", resultado.exceptionOrNull()?.message)
    }

    @Test
    fun `servidor caido se traduce a ServidorNoDisponibleException`() = runBlocking {
        servidor.shutdown()

        val resultado = repository.consultarHistorial("usuario-1")

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `en modo offline sin configuracion registra y consulta en memoria`() = runBlocking {
        val offlineRepo = HistorialRepositoryImpl(
            remoteDataSource = HistorialRemoteDataSource(supabaseUrl = "", supabaseAnonKey = ""),
        )

        offlineRepo.registrarRutaRealizada(ruta.copy(fecha = "2026-12-01T10:00:00Z")).getOrThrow()
        offlineRepo.registrarRutaRealizada(
            ruta.copy(origen = "Atocha", destino = "Puerta de Alcalá", fecha = "2026-12-02T18:30:00Z"),
        ).getOrThrow()

        val lista = offlineRepo.consultarHistorial("usuario-1").getOrThrow()
        assertEquals(listOf("Atocha - Puerta de Alcalá", "Castellón - Valencia"), lista.map { it.nombre })
    }
}
