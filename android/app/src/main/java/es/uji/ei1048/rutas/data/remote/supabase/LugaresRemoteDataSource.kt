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
import okhttp3.Response
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Patrón Adapter: conecta y adapta las operaciones de lugares de interés
 * a la API PostgREST de Supabase (tabla `lugar_interes`).
 *
 * Usa OkHttp y kotlinx.serialization en [Dispatchers.IO]. Si el servidor no
 * responde o devuelve un error 5xx se lanza [IOException] para que el
 * repositorio lo traduzca a un error de dominio; no se ocultan los fallos con
 * datos locales. Solo si no hay URL/key configuradas en `local.properties`
 * opera en memoria (modo demo).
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

    // Almacén en memoria solo para el modo demo sin Supabase configurado
    private val cacheLocal = CopyOnWriteArrayList<LugarInteresDto>()

    private val sinConfigurar: Boolean
        get() = supabaseUrl.isBlank() || supabaseAnonKey.isBlank()

    suspend fun altaLugar(
        dto: LugarInteresDto,
        authToken: String? = null,
    ): LugarInteresDto = withContext(Dispatchers.IO) {
        val lugarId = dto.id ?: UUID.randomUUID().toString()
        val dtoConId = dto.copy(id = lugarId)

        if (sinConfigurar) {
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

        client.newCall(request).execute().use { response ->
            val responseBody = comprobarRespuesta(response)
            val parsed = runCatching {
                json.decodeFromString<List<LugarInteresDto>>(responseBody)
            }.getOrNull()
            parsed?.firstOrNull() ?: dtoConId
        }
    }

    suspend fun consultarLugares(
        usuarioId: String,
        authToken: String? = null,
    ): List<LugarInteresDto> = withContext(Dispatchers.IO) {
        if (sinConfigurar) {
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

        client.newCall(request).execute().use { response ->
            val responseBody = comprobarRespuesta(response)
            json.decodeFromString<List<LugarInteresDto>>(responseBody)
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

    private fun comprobarRespuesta(response: Response): String {
        val cuerpo = response.body?.string().orEmpty()
        if (response.code >= 500) {
            throw IOException("Supabase no disponible (${response.code})")
        }
        if (!response.isSuccessful) {
            throw IllegalStateException("Error en Supabase PostgREST (${response.code}): $cuerpo")
        }
        return cuerpo
    }
}
