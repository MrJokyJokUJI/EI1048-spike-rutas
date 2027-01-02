package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.local.SesionLocalDataSource
import es.uji.ei1048.rutas.data.remote.supabase.AuthRemoteDataSource
import es.uji.ei1048.rutas.domain.model.CredencialesInvalidasException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.SinSesionActivaException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class AuthRepositoryImplTest {

    private class SesionLocalEnMemoria : SesionLocalDataSource {
        var guardada: Sesion? = null
        private set

        override suspend fun guardar(sesion: Sesion) {
            guardada = sesion
        }

        override suspend fun obtener(): Sesion? = guardada

        override suspend fun borrar() {
            guardada = null
        }
    }

    private val respuestaOk = """
        {"access_token":"token-hu29","token_type":"bearer","user":{"id":"user-hu29","email":"hu29@email.com"}}
    """.trimIndent()

    @Test
    fun `nueva instancia restaura la sesion persistida sin llamar al servidor`() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody(respuestaOk))
            val local = SesionLocalEnMemoria()
            val remote = AuthRemoteDataSource(
                client = okhttp3.OkHttpClient(),
                supabaseUrl = server.url("/").toString(),
                supabaseAnonKey = "anon-key",
            )
            val sesion = AuthRepositoryImpl(remote, local).registrar("hu29@email.com", "pepitoPassword")
            assertEquals(sesion, local.guardada)

            // Simula el arranque de un nuevo proceso: solo se crea un repositorio nuevo
            val reiniciado = AuthRepositoryImpl(remote, local)

            assertEquals(sesion, reiniciado.sesionActual())
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `cerrar sesion borra la sesion persistida`() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody(respuestaOk))
            server.enqueue(MockResponse().setResponseCode(200).setBody("{}"))
            val local = SesionLocalEnMemoria()
            val remote = AuthRemoteDataSource(
                client = okhttp3.OkHttpClient(),
                supabaseUrl = server.url("/").toString(),
                supabaseAnonKey = "anon-key",
            )
            val repositorio = AuthRepositoryImpl(remote, local)
            repositorio.registrar("hu29@email.com", "pepitoPassword")

            repositorio.cerrarSesion()

            assertNull(local.guardada)
            assertNull(AuthRepositoryImpl(remote, local).sesionActual())
            try {
                AuthRepositoryImpl(remote, local).cerrarSesion()
                fail("Se esperaba SinSesionActivaException")
            } catch (_: SinSesionActivaException) {
                // THEN: se rechaza el cierre sin sesión activa
            }
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `iniciar sesion fallido no persiste ninguna sesion`() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(400).setBody("""{"msg":"Invalid login credentials"}"""))
            val local = SesionLocalEnMemoria()
            val remote = AuthRemoteDataSource(
                client = okhttp3.OkHttpClient(),
                supabaseUrl = server.url("/").toString(),
                supabaseAnonKey = "anon-key",
            )

            try {
                AuthRepositoryImpl(remote, local).iniciarSesion("hu29@email.com", "mal")
                fail("Se esperaba CredencialesInvalidasException")
            } catch (_: CredencialesInvalidasException) {
                // THEN: credenciales inválidas y sin sesión persistida
            }
            assertNull(local.guardada)
        } finally {
            server.shutdown()
        }
    }
}
