package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.combustible.PrecioCarburanteDataSource
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrecioCarburanteRepositoryImplTest {

    private fun repoConServidor(server: MockWebServer) = PrecioCarburanteRepositoryImpl(
        PrecioCarburanteDataSource(
            apiKey = "test-key",
            baseUrl = server.url("/precios").toString(),
        ),
    )

    @Test
    fun `formato sencillo con precio devuelve Double`() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(200).setBody("""{"precio": 1.659}"""))

            val resultado = repoConServidor(server).obtenerPrecio(TipoEnergia.COMBUSTIBLE)

            assertTrue(resultado.isSuccess)
            assertEquals(1.659, resultado.getOrThrow(), 0.0001)
            val request = server.takeRequest()
            assertEquals("test-key", request.getHeader("X-API-Key"))
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `formato MITECO con coma decimal calcula media de gasolina 95`() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse().setResponseCode(200).setBody(
                    """
                    {
                      "ListaEESSPrecio": [
                        {"Precio Gasolina 95 E5": "1,650", "Precio Gasoleo A": "1,550"},
                        {"Precio Gasolina 95 E5": "1,700", "Precio Gasoleo A": "1,600"}
                      ]
                    }
                    """.trimIndent(),
                ),
            )

            val resultado = repoConServidor(server).obtenerPrecio(TipoEnergia.COMBUSTIBLE)

            assertTrue(resultado.isSuccess)
            assertEquals(1.675, resultado.getOrThrow(), 0.0001)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `tipo electrico prioriza precio por kWh`() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(
                MockResponse().setResponseCode(200).setBody("""{"precio_kwh": "0,22", "precio": 1.7}"""),
            )

            val resultado = repoConServidor(server).obtenerPrecio(TipoEnergia.ELECTRICO)

            assertEquals(0.22, resultado.getOrThrow(), 0.0001)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `error HTTP 500 devuelve ServidorNoDisponibleException`() = runBlocking {
        val server = MockWebServer()
        server.start()
        try {
            server.enqueue(MockResponse().setResponseCode(500).setBody("error"))

            val resultado = repoConServidor(server).obtenerPrecio(TipoEnergia.COMBUSTIBLE)

            assertTrue(resultado.isFailure)
            assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `conexion rechazada devuelve ServidorNoDisponibleException`() = runBlocking {
        val repo = PrecioCarburanteRepositoryImpl(
            PrecioCarburanteDataSource(baseUrl = "http://127.0.0.1:1"),
        )

        val resultado = repo.obtenerPrecio(TipoEnergia.COMBUSTIBLE)

        assertTrue(resultado.isFailure)
        assertEquals("Servidor no disponible", resultado.exceptionOrNull()?.message)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `url en blanco devuelve ServidorNoDisponibleException`() = runBlocking {
        val repo = PrecioCarburanteRepositoryImpl(PrecioCarburanteDataSource(baseUrl = ""))

        val resultado = repo.obtenerPrecio(TipoEnergia.COMBUSTIBLE)

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }
}
