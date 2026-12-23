package es.uji.ei1048.rutas.data.remote.ors

import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.domain.model.Modo
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.Ruta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

/**
 * Adapter sobre OpenRouteService (directions) para cálculo de rutas (HU17).
 * Usa OkHttp + org.json (dependencias ya presentes en el proyecto).
 */
class OrsDataSource(
    private val client: OkHttpClient = OkHttpClient(),
    private val apiKey: String = BuildConfig.ORS_API_KEY,
    private val baseUrl: String = "https://api.openrouteservice.org",
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun calcularRuta(origen: Punto, destino: Punto, modo: Modo): Ruta = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw IOException("Falta ors.api-key en android/local.properties")
        }

        val profile = when (modo) {
            Modo.COCHE -> "driving-car"
            Modo.BICI -> "cycling-regular"
            Modo.PIE -> "foot-walking"
        }

        val url = "${baseUrl.trimEnd('/')}/v2/directions/$profile/geojson"
        val bodyJson = JSONObject().apply {
            put(
                "coordinates",
                org.json.JSONArray().apply {
                    put(org.json.JSONArray().apply {
                        put(origen.longitud)
                        put(origen.latitud)
                    })
                    put(org.json.JSONArray().apply {
                        put(destino.longitud)
                        put(destino.latitud)
                    })
                },
            )
        }

        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody(jsonMediaType))
            .addHeader("Authorization", apiKey)
            .addHeader("Accept", "application/json, application/geo+json")
            .addHeader("Content-Type", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Error ORS directions (${response.code}): $responseBody")
            }
            parseRuta(responseBody)
        }
    }

    private fun parseRuta(body: String): Ruta {
        val root = JSONObject(body)
        val features = root.getJSONArray("features")
        if (features.length() == 0) throw IOException("ORS no devolvió ninguna ruta")
        val feature = features.getJSONObject(0)
        val geometry = feature.getJSONObject("geometry")
        val coordinates = geometry.getJSONArray("coordinates")

        val puntos = buildList {
            for (i in 0 until coordinates.length()) {
                val coord = coordinates.getJSONArray(i)
                val lon = coord.getDouble(0)
                val lat = coord.getDouble(1)
                add(Punto(latitud = lat, longitud = lon))
            }
        }

        val summary = feature.getJSONObject("properties").getJSONObject("summary")
        val distanciaMetros = summary.getDouble("distance")
        val duracionSegundos = summary.getDouble("duration")

        return Ruta(
            puntos = puntos,
            distanciaKm = distanciaMetros / 1000.0,
            duracionMin = duracionSegundos / 60.0,
        )
    }
}
