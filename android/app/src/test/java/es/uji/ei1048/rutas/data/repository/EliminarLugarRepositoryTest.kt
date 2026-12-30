package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.domain.model.FalloConexionServidorException
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.LugarNoEncontradoException
import es.uji.ei1048.rutas.domain.model.Punto
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de la eliminación en [LugaresRepositoryImpl] (HU09)
 * contra servidor HTTP local ([MockWebServer]) y en modo memoria local.
 */
class EliminarLugarRepositoryTest {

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
    fun `envia DELETE filtrando por lugar y usuario con cabeceras de Supabase`() = runBlocking {
        servidor.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """[{"id":"l1","usuario_id":"usuario-1","nombre":"Matadero Madrid","latitud":40.3916,"longitud":-3.6976,"favorito":false,"visitas":0}]""",
            ),
        )

        val resultado = repository.eliminarLugar("usuario-1", "l1")

        assertTrue(resultado.isSuccess)
        val peticion = servidor.takeRequest()
        assertEquals("DELETE", peticion.method)
        assertEquals("/rest/v1/lugar_interes?id=eq.l1&usuario_id=eq.usuario-1", peticion.path)
        assertEquals("Bearer token-usuario", peticion.getHeader("Authorization"))
        assertEquals("clave-de-prueba", peticion.getHeader("apikey"))
        assertEquals("return=representation", peticion.getHeader("Prefer"))
    }

    @Test
    fun `si no se borra ninguna fila devuelve LugarNoEncontradoException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("[]"))

        val resultado = repository.eliminarLugar("usuario-1", "l-inexistente")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is LugarNoEncontradoException)
    }

    @Test
    fun `error 5xx se traduce a FalloConexionServidorException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        val resultado = repository.eliminarLugar("usuario-1", "l1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is FalloConexionServidorException)
    }

    @Test
    fun `servidor caido se traduce a FalloConexionServidorException`() = runBlocking {
        servidor.shutdown()

        val resultado = repository.eliminarLugar("usuario-1", "l1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is FalloConexionServidorException)
    }

    @Test
    fun `error 4xx devuelve fallo con IllegalStateException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"JWT expired"}"""))

        val resultado = repository.eliminarLugar("usuario-1", "l1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is IllegalStateException)
    }

    @Test
    fun `en modo memoria sin URL elimina solo el lugar del usuario indicado`() = runBlocking {
        val repoLocal = LugaresRepositoryImpl(
            remoteDataSource = LugaresRemoteDataSource(supabaseUrl = "", supabaseAnonKey = ""),
        )
        val lugar = LugarInteres(
            id = "l1",
            usuarioId = "user-1",
            nombre = "Matadero Madrid",
            coordenadas = Punto(40.3916, -3.6976),
        )
        repoLocal.altaLugar(lugar).getOrThrow()

        // Otro usuario no puede eliminarlo
        val intentoAjeno = repoLocal.eliminarLugar("user-2", "l1")
        assertTrue(intentoAjeno.exceptionOrNull() is LugarNoEncontradoException)

        // El propietario sí puede eliminarlo
        assertTrue(repoLocal.eliminarLugar("user-1", "l1").isSuccess)
        assertTrue(repoLocal.consultarLugares("user-1").getOrThrow().isEmpty())

        // Segundo borrado devuelve LugarNoEncontradoException
        val segundoBorrado = repoLocal.eliminarLugar("user-1", "l1")
        assertTrue(segundoBorrado.exceptionOrNull() is LugarNoEncontradoException)
    }
}
