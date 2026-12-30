package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.FavoritosRemoteDataSource
import es.uji.ei1048.rutas.domain.model.ElementoNoEncontradoException
import es.uji.ei1048.rutas.domain.model.FalloConexionServidorException
import es.uji.ei1048.rutas.domain.model.TipoElementoFavorito
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de [FavoritosRepositoryImpl] y [FavoritosRemoteDataSource] (HU25)
 * contra un servidor HTTP local ([MockWebServer]).
 */
class FavoritosRepositoryImplTest {

    private lateinit var servidor: MockWebServer
    private lateinit var repository: FavoritosRepositoryImpl

    @Before
    fun setUp() {
        servidor = MockWebServer()
        servidor.start()
        repository = FavoritosRepositoryImpl(
            remoteDataSource = FavoritosRemoteDataSource(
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
    fun `envia PATCH sobre lugar_interes con filtro por id y usuario y cabeceras`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"id":"l1","usuario_id":"user-1","nombre":"Matadero Madrid","favorito":true}]""",
            ),
        )

        val resultado = repository.marcarFavorito(
            usuarioId = "user-1",
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = "l1",
            favorito = true,
        )

        assertTrue(resultado.isSuccess)
        val peticion = servidor.takeRequest()
        assertEquals("PATCH", peticion.method)
        assertEquals("/rest/v1/lugar_interes?id=eq.l1&usuario_id=eq.user-1", peticion.path)
        assertEquals("""{"favorito":true}""", peticion.body.readUtf8())
        assertEquals("Bearer token-usuario", peticion.getHeader("Authorization"))
        assertEquals("clave-de-prueba", peticion.getHeader("apikey"))
        assertEquals("return=representation", peticion.getHeader("Prefer"))
    }

    @Test
    fun `envia PATCH sobre vehiculo y ruta_guardada segun el tipo`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("""[{"id":"v1","favorito":false}]"""))
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("""[{"id":"r1","favorito":true}]"""))

        assertTrue(repository.marcarFavorito("user-1", TipoElementoFavorito.VEHICULO, "v1", false).isSuccess)
        assertTrue(repository.marcarFavorito("user-1", TipoElementoFavorito.RUTA_GUARDADA, "r1", true).isSuccess)

        val petVehiculo = servidor.takeRequest()
        assertEquals("/rest/v1/vehiculo?id=eq.v1&usuario_id=eq.user-1", petVehiculo.path)
        assertEquals("""{"favorito":false}""", petVehiculo.body.readUtf8())

        val petRuta = servidor.takeRequest()
        assertEquals("/rest/v1/ruta_guardada?id=eq.r1&usuario_id=eq.user-1", petRuta.path)
        assertEquals("""{"favorito":true}""", petRuta.body.readUtf8())
    }

    @Test
    fun `si no se actualiza ninguna fila devuelve ElementoNoEncontradoException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        val resultado = repository.marcarFavorito(
            usuarioId = "user-1",
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = "l-inexistente",
            favorito = true,
        )

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ElementoNoEncontradoException)
    }

    @Test
    fun `error 5xx se traduce a FalloConexionServidorException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        val resultado = repository.marcarFavorito(
            usuarioId = "user-1",
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = "l1",
            favorito = true,
        )

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is FalloConexionServidorException)
    }

    @Test
    fun `servidor caido se traduce a FalloConexionServidorException`() = runBlocking {
        servidor.shutdown()

        val resultado = repository.marcarFavorito(
            usuarioId = "user-1",
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = "l1",
            favorito = true,
        )

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is FalloConexionServidorException)
    }

    @Test
    fun `error 4xx devuelve fallo con IllegalStateException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"JWT expired"}"""))

        val resultado = repository.marcarFavorito(
            usuarioId = "user-1",
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = "l1",
            favorito = true,
        )

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is IllegalStateException)
    }
}
