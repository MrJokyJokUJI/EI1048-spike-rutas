package es.uji.ei1048.rutas.data.remote.ors

import es.uji.ei1048.rutas.domain.model.Modo
import es.uji.ei1048.rutas.domain.model.Punto
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrsDataSourceTest {

    private val geojsonResponse = """
        {
          "type": "FeatureCollection",
          "features": [
            {
              "type": "Feature",
              "geometry": {
                "type": "LineString",
                "coordinates": [[-0.0499, 39.9864], [-0.3763, 39.4699]]
              },
              "properties": {
                "summary": {"distance": 80350.0, "duration": 3618.0}
              }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun calculaRuta_enviaCoordenadasEnOrdenLonLatYParseaGeojson() = runBlocking {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(geojsonResponse))
        server.start()

        try {
            val dataSource = OrsDataSource(
                apiKey = "test-key",
                baseUrl = server.url("/").toString().trimEnd('/'),
            )
            val origen = Punto(39.9864, -0.0499)
            val destino = Punto(39.4699, -0.3763)

            val ruta = dataSource.calcularRuta(origen, destino, Modo.COCHE)

            val request = server.takeRequest()
            assertEquals("/v2/directions/driving-car/geojson", request.path)
            assertEquals("POST", request.method)
            assertEquals("test-key", request.getHeader("Authorization"))
            assertTrue(request.body.readUtf8().contains("[[-0.0499,39.9864],[-0.3763,39.4699]]"))

            assertEquals(2, ruta.puntos.size)
            assertEquals(origen, ruta.puntos.first())
            assertEquals(destino, ruta.puntos.last())
            assertEquals(80.35, ruta.distanciaKm, 0.0001)
            assertEquals(60.3, ruta.duracionMin, 0.0001)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun modoBiciYPie_usanPerfilesCorrespondientes() = runBlocking {
        val server = MockWebServer()
        server.enqueue(MockResponse().setResponseCode(200).setBody(geojsonResponse))
        server.enqueue(MockResponse().setResponseCode(200).setBody(geojsonResponse))
        server.start()

        try {
            val dataSource = OrsDataSource(
                apiKey = "test-key",
                baseUrl = server.url("/").toString().trimEnd('/'),
            )
            val origen = Punto(39.9864, -0.0499)
            val destino = Punto(39.4699, -0.3763)

            dataSource.calcularRuta(origen, destino, Modo.BICI)
            dataSource.calcularRuta(origen, destino, Modo.PIE)

            assertEquals("/v2/directions/cycling-regular/geojson", server.takeRequest().path)
            assertEquals("/v2/directions/foot-walking/geojson", server.takeRequest().path)
        } finally {
            server.shutdown()
        }
    }
}
