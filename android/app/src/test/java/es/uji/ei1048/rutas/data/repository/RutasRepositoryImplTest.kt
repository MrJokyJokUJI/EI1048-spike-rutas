package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.RutasRemoteDataSource
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.RutaNoEncontradaException
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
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
 * Tests unitarios de RutasRepositoryImpl contra un servidor HTTP local (MockWebServer).
 */
class RutasRepositoryImplTest {

    private lateinit var servidor: MockWebServer
    private lateinit var repository: RutasRepositoryImpl

    private val ruta = RutaGuardada(
        usuarioId = "usuario-1",
        origen = "Castellón de la Plana",
        destino = "Valencia",
        modo = "COCHE",
        distanciaKm = 74.0,
        duracionMin = 55.0,
        trayecto = listOf(Punto(39.9864, -0.0499), Punto(39.4699, -0.3763)),
    )

    @Before
    fun setUp() {
        servidor = MockWebServer()
        servidor.start()
        repository = RutasRepositoryImpl(
            remoteDataSource = RutasRemoteDataSource(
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
    fun `guardarRuta envia la ruta y devuelve la guardada con su id`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(201).setBody(
                """[{"id":"r1","usuario_id":"usuario-1","origen":"Castellón de la Plana","destino":"Valencia",
                   "modo":"COCHE","distancia_km":74.0,"duracion_min":55.0,
                   "trayecto":[{"lat":39.9864,"lon":-0.0499},{"lat":39.4699,"lon":-0.3763}],"favorito":false}]"""
            )
        )

        val resultado = repository.guardarRuta(ruta)

        assertTrue(resultado.isSuccess)
        assertEquals("r1", resultado.getOrThrow().id)
        assertEquals(ruta.trayecto, resultado.getOrThrow().trayecto)
        val peticion = servidor.takeRequest()
        assertEquals("POST", peticion.method)
        assertEquals("/rest/v1/ruta_guardada", peticion.path)
        assertEquals("Bearer token-usuario", peticion.getHeader("Authorization"))
    }

    @Test
    fun `consultarRutasGuardadas filtra por usuario y devuelve la lista`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"id":"r1","usuario_id":"usuario-1","origen":"Castellón","destino":"Valencia","modo":"COCHE",
                   "distancia_km":74.0,"duracion_min":55.0,"trayecto":[]},
                   {"id":"r2","usuario_id":"usuario-1","origen":"Atocha","destino":"Puerta de Alcalá","modo":"A_PIE",
                   "distancia_km":1.6,"duracion_min":20.0,"trayecto":[]}]"""
            )
        )

        val resultado = repository.consultarRutasGuardadas("usuario-1")

        assertEquals(listOf("Castellón - Valencia", "Atocha - Puerta de Alcalá"), resultado.getOrThrow().map { it.nombre })
        assertTrue(servidor.takeRequest().path!!.contains("usuario_id=eq.usuario-1"))
    }

    @Test
    fun `error 5xx se traduce a ServidorNoDisponibleException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        val resultado = repository.consultarRutasGuardadas("usuario-1")

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `servidor caido se traduce a ServidorNoDisponibleException`() = runBlocking {
        servidor.shutdown()

        val resultado = repository.guardarRuta(ruta)

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `eliminarRutaGuardada envia DELETE y devuelve exito si se borra`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"id":"r1","usuario_id":"usuario-1","origen":"Castellón","destino":"Valencia","modo":"COCHE",
                   "distancia_km":74.0,"duracion_min":55.0,"trayecto":[]}]""",
            ),
        )

        val resultado = repository.eliminarRutaGuardada("usuario-1", "r1")

        assertTrue(resultado.isSuccess)
        val peticion = servidor.takeRequest()
        assertEquals("DELETE", peticion.method)
        assertTrue(peticion.path!!.contains("id=eq.r1"))
        assertTrue(peticion.path!!.contains("usuario_id=eq.usuario-1"))
        assertEquals("return=representation", peticion.getHeader("Prefer"))
    }

    @Test
    fun `eliminarRutaGuardada devuelve RutaNoEncontradaException si no se borra ninguna fila`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        val resultado = repository.eliminarRutaGuardada("usuario-1", "inexistente")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is RutaNoEncontradaException)
    }

    @Test
    fun `eliminarRutaGuardada con error 503 devuelve ServidorNoDisponibleException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        val resultado = repository.eliminarRutaGuardada("usuario-1", "r1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }
}
