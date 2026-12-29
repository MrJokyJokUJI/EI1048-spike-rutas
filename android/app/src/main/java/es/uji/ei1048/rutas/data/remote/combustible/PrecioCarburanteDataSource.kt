package es.uji.ei1048.rutas.data.remote.combustible

import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Patrón Adapter: origen de datos remoto (OkHttp) para la API externa de precios de carburantes (HU16).
 *
 * La URL y la clave se configuran en `local.properties` (`combustible.url` y `combustible.api-key`)
 * y llegan a través de `BuildConfig`. El parser acepta tanto formatos sencillos (`{"precio": 1.65}`)
 * como el formato del Ministerio (`ListaEESSPrecio` con `"Precio Gasolina 95 E5": "1,659"`), calculando
 * la media de las estaciones cuando recibe un listado.
 */
class PrecioCarburanteDataSource(
    private val client: OkHttpClient = OkHttpClient(),
    private val apiKey: String = BuildConfig.COMBUSTIBLE_API_KEY,
    private val baseUrl: String = BuildConfig.COMBUSTIBLE_URL,
) {

    suspend fun obtenerPrecio(tipoEnergia: TipoEnergia): Double = withContext(Dispatchers.IO) {
        if (baseUrl.isBlank()) {
            throw IOException("Falta combustible.url en android/local.properties")
        }

        val url = baseUrl
            .replace("{apiKey}", apiKey)
            .replace("{tipo}", tipoEnergia.name.lowercase())

        val builder = Request.Builder()
            .url(url)
            .get()
            .addHeader("Accept", "application/json")
        if (apiKey.isNotBlank()) {
            builder.addHeader("X-API-Key", apiKey)
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $apiKey")
        }

        client.newCall(builder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("Error en la API de carburantes (${response.code}): $body")
            }
            extraerPrecio(body.trim(), tipoEnergia)
                ?: throw IOException("La API de carburantes no devolvió un precio válido")
        }
    }

    private fun extraerPrecio(cuerpo: String, tipoEnergia: TipoEnergia): Double? {
        if (cuerpo.isEmpty()) return null
        return when {
            cuerpo.startsWith("{") -> extraerDeObjeto(JSONObject(cuerpo), tipoEnergia)
            cuerpo.startsWith("[") -> extraerDeLista(JSONArray(cuerpo), tipoEnergia)
            else -> parseNumero(cuerpo)
        }
    }

    private fun extraerDeObjeto(obj: JSONObject, tipoEnergia: TipoEnergia): Double? {
        for (clave in clavesDirectas(tipoEnergia)) {
            if (obj.has(clave) && !obj.isNull(clave)) {
                parseNumero(obj.opt(clave))?.let { return it }
            }
        }

        // Formato MITECO: {"ListaEESSPrecio": [ {"Precio Gasolina 95 E5": "1,659", ...}, ... ]}
        val listaEstaciones = obj.optJSONArray("ListaEESSPrecio")
        if (listaEstaciones != null) {
            val precios = extraerListaEstaciones(listaEstaciones, tipoEnergia)
            if (precios.isNotEmpty()) return precios.average()
        }

        // Contenedores anidados habituales
        for (contenedor in listOf("data", "resultado", "result", "results")) {
            val anidado = obj.opt(contenedor)
            val precio = when (anidado) {
                is JSONObject -> extraerDeObjeto(anidado, tipoEnergia)
                is JSONArray -> extraerDeLista(anidado, tipoEnergia)
                else -> null
            }
            if (precio != null) return precio
        }
        return null
    }

    private fun extraerDeLista(lista: JSONArray, tipoEnergia: TipoEnergia): Double? {
        // Si los elementos parecen estaciones del Ministerio, promediamos sus precios válidos
        if (lista.length() > 0) {
            val primero = lista.opt(0)
            if (primero is JSONObject && primero.keys().asSequence().any { it.startsWith("Precio ") }) {
                val precios = extraerListaEstaciones(lista, tipoEnergia)
                if (precios.isNotEmpty()) return precios.average()
            }
        }

        for (i in 0 until lista.length()) {
            val precio = when (val item = lista.opt(i)) {
                is JSONObject -> extraerDeObjeto(item, tipoEnergia)
                is JSONArray -> extraerDeLista(item, tipoEnergia)
                else -> parseNumero(item)
            }
            if (precio != null) return precio
        }
        return null
    }

    private fun extraerListaEstaciones(lista: JSONArray, tipoEnergia: TipoEnergia): List<Double> =
        (0 until lista.length()).mapNotNull { i ->
            val item = lista.optJSONObject(i) ?: return@mapNotNull null
            for (clave in clavesEstacion(tipoEnergia)) {
                parseNumero(item.opt(clave))?.let { return@mapNotNull it }
            }
            null
        }

    private fun clavesDirectas(tipoEnergia: TipoEnergia): List<String> = when (tipoEnergia) {
        TipoEnergia.COMBUSTIBLE -> listOf(
            "Precio Gasolina 95 E5",
            "gasolina95",
            "gasolina_95",
            "gasolina95E5",
            "precio_gasolina_95",
            "Precio Gasoleo A",
            "gasoleo",
            "gasoleoA",
            "precio",
            "precio_carburante",
            "price",
            "valor",
            "value",
        )
        TipoEnergia.ELECTRICO -> listOf(
            "precio_kwh",
            "precioKwh",
            "kwh",
            "electrico",
            "electricidad",
            "precio",
            "precio_carburante",
            "price",
            "valor",
            "value",
        )
    }

    private fun clavesEstacion(tipoEnergia: TipoEnergia): List<String> = when (tipoEnergia) {
        TipoEnergia.COMBUSTIBLE -> listOf(
            "Precio Gasolina 95 E5",
            "Precio Gasolina 98 E5",
            "Precio Gasoleo A",
        )
        TipoEnergia.ELECTRICO -> listOf("Precio Electrico", "precio_kwh", "precio")
    }

    private fun parseNumero(valor: Any?): Double? {
        val numero = when (valor) {
            null, JSONObject.NULL -> return null
            is Number -> valor.toDouble()
            is String -> {
                val limpio = valor.trim()
                    .replace("\u00A0", "")
                    .replace("€", "")
                    .replace("EUR", "", ignoreCase = true)
                    .replace(",", ".")
                    .trim()
                limpio.toDoubleOrNull() ?: return null
            }
            else -> return null
        }
        return if (numero.isFinite() && numero > 0.0) numero else null
    }
}
