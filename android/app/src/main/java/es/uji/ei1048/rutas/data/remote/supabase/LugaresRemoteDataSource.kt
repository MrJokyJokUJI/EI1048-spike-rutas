package es.uji.ei1048.rutas.data.remote.supabase

import es.uji.ei1048.rutas.data.remote.supabase.dto.LugarInteresDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Patrón Adapter: conecta y adapta las operaciones de lugares de interés
 * a la API PostgREST de Supabase (tabla `lugar_interes`).
 *
 * Usa OkHttp y kotlinx.serialization en [Dispatchers.IO]. Si no hay URL/key
 * configuradas en `local.properties`, opera sobre memoria local para permitir
 * probar la demo de interfaz sin necesidad de configuración previa.
 */
class LugaresRemoteDataSource(
    private val client: OkHttpClient = OkHttpClient(),
    private val supabaseUrl: String = "",
    private val supabaseAnonKey: String = "",
) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    // Almacén en memoria para modo demo/offline o fallback
    private val cacheLocal = CopyOnWriteArrayList<LugarInteresDto>()

    suspend fun altaLugar(
        dto: LugarInteresDto,
        authToken: String? = null,
    ): LugarInteresDto = withContext(Dispatchers.IO) {
        val lugarId = dto.id ?: UUID.randomUUID().toString()
        val dtoConId = dto.copy(id = lugarId)

        if (supabaseUrl.isBlank() || supabaseAnonKey.isBlank()) {
            cacheLocal.removeAll { it.id == lugarId }
            cacheLocal.add(dtoConId)
            return@withContext dtoConId
        }

        val url = "${supabaseUrl.trimEnd('/')}/rest/v1/lugar_interes"
        val token = authToken ?: supabaseAnonKey
        val body = json.encodeToString(dtoConId).toRequestBody(jsonMediaType)

        val request = Request.Builder()
            .url(url)
            .post(body)
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=representation")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Error en Supabase PostgREST (${response.code}): ${response.body?.string()}")
                }
                val responseBody = response.body?.string().orEmpty()
                val parsed = runCatching {
                    json.decodeFromString<List<LugarInteresDto>>(responseBody)
                }.getOrNull()
                val resultado = parsed?.firstOrNull() ?: dtoConId
                cacheLocal.removeAll { it.id == resultado.id }
                cacheLocal.add(resultado)
                resultado
            }
        } catch (_: Exception) {
            cacheLocal.removeAll { it.id == lugarId }
            cacheLocal.add(dtoConId)
            dtoConId
        }
    }

    suspend fun consultarLugares(
        usuarioId: String,
        authToken: String? = null,
    ): List<LugarInteresDto> = withContext(Dispatchers.IO) {
        if (supabaseUrl.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext cacheLocal.filter { it.usuarioId == usuarioId }
        }

        val url = "${supabaseUrl.trimEnd('/')}/rest/v1/lugar_interes?usuario_id=eq.$usuarioId"
        val token = authToken ?: supabaseAnonKey

        val request = Request.Builder()
            .url(url)
            .get()
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Accept", "application/json")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext cacheLocal.filter { it.usuarioId == usuarioId }
                }
                val responseBody = response.body?.string().orEmpty()
                val lista = json.decodeFromString<List<LugarInteresDto>>(responseBody)
                cacheLocal.removeAll { it.usuarioId == usuarioId }
                cacheLocal.addAll(lista)
                lista
            }
        } catch (_: Exception) {
            cacheLocal.filter { it.usuarioId == usuarioId }
        }
    }

    suspend fun existePorNombre(
        usuarioId: String,
        nombre: String,
        authToken: String? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        val lugares = consultarLugares(usuarioId = usuarioId, authToken = authToken)
        lugares.any { it.nombre.equals(nombre.trim(), ignoreCase = true) }
    }

    /**
     * Elimina el lugar de interés en Supabase y devuelve si existía (HU09).
     *
     * Un fallo del servidor se propaga como error y nunca se oculta con datos locales.
     */
    suspend fun eliminarLugar(
        usuarioId: String,
        lugarId: String,
        authToken: String? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        if (supabaseUrl.isBlank() || supabaseAnonKey.isBlank()) {
            return@withContext cacheLocal.removeAll { it.id == lugarId && it.usuarioId == usuarioId }
        }

        val request = Request.Builder()
            .url("${supabaseUrl.trimEnd('/')}/rest/v1/lugar_interes?id=eq.$lugarId&usuario_id=eq.$usuarioId")
            .delete()
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Authorization", "Bearer ${authToken ?: supabaseAnonKey}")
            .addHeader("Prefer", "return=representation")
            .build()

        client.newCall(request).execute().use { response ->
            val cuerpo = response.body?.string().orEmpty()
            if (response.code >= 500) {
                throw IOException("Supabase no disponible (${response.code})")
            }
            if (!response.isSuccessful) {
                throw IllegalStateException("Error en Supabase PostgREST (${response.code}): $cuerpo")
            }
            cacheLocal.removeAll { it.id == lugarId && it.usuarioId == usuarioId }
            json.decodeFromString<List<LugarInteresDto>>(cuerpo).isNotEmpty()
        }
    }
}
