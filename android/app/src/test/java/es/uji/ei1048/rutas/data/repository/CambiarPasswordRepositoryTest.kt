package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.AuthRemoteDataSource
import es.uji.ei1048.rutas.domain.model.AuthException
import es.uji.ei1048.rutas.domain.model.CodigoVerificacionIncorrectoException
import es.uji.ei1048.rutas.domain.model.ContrasenaInvalidaException
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.UsuarioNoEncontradoException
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
 * Tests unitarios de [AuthRepositoryImpl] para HU05 (solicitar restablecimiento y
 * cambiar contraseña) contra un servidor HTTP local ([MockWebServer]).
 */
class CambiarPasswordRepositoryTest {

    private lateinit var servidor: MockWebServer
    private lateinit var repository: AuthRepositoryImpl

    @Before
    fun setUp() {
        servidor = MockWebServer()
        servidor.start()
        repository = AuthRepositoryImpl(
            remoteDataSource = AuthRemoteDataSource(
                client = OkHttpClient(),
                supabaseUrl = servidor.url("/").toString(),
                supabaseAnonKey = "clave-anon-prueba",
            ),
        )
    }

    @After
    fun tearDown() {
        servidor.shutdown()
    }

    @Test
    fun `solicitarRestablecimientoPassword envia POST al RPC y devuelve el codigo`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(200).setBody("\"482913\""))

        val codigo = repository.solicitarRestablecimientoPassword("  pepito@email.com ")

        assertEquals("482913", codigo)
        val peticion = servidor.takeRequest()
        assertEquals("POST", peticion.method)
        assertEquals("/rest/v1/rpc/solicitar_restablecimiento_password", peticion.path)
        assertEquals("clave-anon-prueba", peticion.getHeader("apikey"))
        assertEquals("Bearer clave-anon-prueba", peticion.getHeader("Authorization"))
        val body = JSONObject(peticion.body.readUtf8())
        assertEquals("pepito@email.com", body.getString("p_email"))
    }

    @Test
    fun `solicitarRestablecimientoPassword traduce USUARIO_NO_ENCONTRADO`() = runBlocking {
        servidor.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"code":"P0001","message":"USUARIO_NO_ENCONTRADO"}"""),
        )

        val resultado = runCatching {
            repository.solicitarRestablecimientoPassword("inexistente@email.com")
        }

        assertTrue(resultado.exceptionOrNull() is UsuarioNoEncontradoException)
    }

    @Test
    fun `solicitarRestablecimientoPassword traduce 5xx a ServidorNoDisponibleException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(503))

        val resultado = runCatching {
            repository.solicitarRestablecimientoPassword("pepito@email.com")
        }

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `solicitarRestablecimientoPassword con servidor caido lanza ServidorNoDisponibleException`() = runBlocking {
        servidor.shutdown()

        val resultado = runCatching {
            repository.solicitarRestablecimientoPassword("pepito@email.com")
        }

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `cambiarPassword envia POST al RPC con email codigo y nuevaPassword`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(204))

        repository.cambiarPassword(
            email = " pepito@email.com ",
            codigoSeguridad = " 482913 ",
            nuevaPassword = "nuevaPassword123",
        )

        val peticion = servidor.takeRequest()
        assertEquals("POST", peticion.method)
        assertEquals("/rest/v1/rpc/cambiar_password_con_codigo", peticion.path)
        assertEquals("clave-anon-prueba", peticion.getHeader("apikey"))
        assertEquals("Bearer clave-anon-prueba", peticion.getHeader("Authorization"))
        val body = JSONObject(peticion.body.readUtf8())
        assertEquals("pepito@email.com", body.getString("p_email"))
        assertEquals("482913", body.getString("p_codigo"))
        assertEquals("nuevaPassword123", body.getString("p_nueva_password"))
    }

    @Test
    fun `cambiarPassword traduce CODIGO_VERIFICACION_INCORRECTO`() = runBlocking {
        servidor.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"code":"P0001","message":"CODIGO_VERIFICACION_INCORRECTO"}"""),
        )

        val resultado = runCatching {
            repository.cambiarPassword("pepito@email.com", "000000", "nuevaPassword123")
        }

        assertTrue(resultado.exceptionOrNull() is CodigoVerificacionIncorrectoException)
    }

    @Test
    fun `cambiarPassword traduce CONTRASENA_INVALIDA`() = runBlocking {
        servidor.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"code":"P0001","message":"CONTRASENA_INVALIDA"}"""),
        )

        val resultado = runCatching {
            repository.cambiarPassword("pepito@email.com", "482913", "123")
        }

        assertTrue(resultado.exceptionOrNull() is ContrasenaInvalidaException)
    }

    @Test
    fun `cambiarPassword traduce 5xx a ServidorNoDisponibleException`() = runBlocking {
        servidor.enqueue(MockResponse().setResponseCode(502))

        val resultado = runCatching {
            repository.cambiarPassword("pepito@email.com", "482913", "nuevaPassword123")
        }

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `cambiarPassword con servidor caido lanza ServidorNoDisponibleException`() = runBlocking {
        servidor.shutdown()

        val resultado = runCatching {
            repository.cambiarPassword("pepito@email.com", "482913", "nuevaPassword123")
        }

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `cambiarPassword traduce otro error 4xx a AuthException`() = runBlocking {
        servidor.enqueue(
            MockResponse()
                .setResponseCode(400)
                .setBody("""{"message":"error inesperado"}"""),
        )

        val resultado = runCatching {
            repository.cambiarPassword("pepito@email.com", "482913", "nuevaPassword123")
        }

        assertTrue(resultado.exceptionOrNull() is AuthException)
    }
}
