package es.uji.ei1048.rutas.data.remote.supabase

import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.dto.VehiculoDto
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
import java.util.concurrent.ConcurrentHashMap

/**
 * Patrón Adapter: Conecta y adapta las operaciones de vehículos a la API PostgREST de Supabase.
 *
 * Utiliza OkHttp y kotlinx.serialization para comunicación HTTP directa con la tabla `vehiculo`.
 * Si el servidor no responde o devuelve un error 5xx se lanza [IOException] para que el
 * repositorio lo traduzca a `ServidorNoDisponibleException`; no se ocultan los fallos con datos
 * locales. Solo si no hay URL/key configuradas (modo demo/test sin Supabase) opera en memoria.
 */
class VehiculosRemoteDataSource(
    private val client: OkHttpClient = OkHttpClient(),
    private val supabaseUrl: String = BuildConfig.SUPABASE_URL,
    private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    // Almacén en memoria solo para modo demo/offline sin Supabase configurado
    private val cacheLocal = ConcurrentHashMap<String, VehiculoDto>()

    private val sinConfigurar: Boolean
        get() = supabaseUrl.isBlank() || supabaseAnonKey.isBlank()

    suspend fun altaVehiculo(
        dto: VehiculoDto,
        authToken: String? = null,
    ): VehiculoDto = withContext(Dispatchers.IO) {
        val vehiculoId = dto.id ?: UUID.randomUUID().toString()
        val dtoConId = dto.copy(id = vehiculoId)

        if (sinConfigurar) {
            cacheLocal[vehiculoId] = dtoConId
            return@withContext dtoConId
        }

        val url = "${supabaseUrl.trimEnd('/')}/rest/v1/vehiculo"
        val token = authToken ?: supabaseAnonKey
        val bodyString = json.encodeToString(dtoConId)
        val body = bodyString.toRequestBody(jsonMediaType)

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
            val parsedList = runCatching {
                json.decodeFromString<List<VehiculoDto>>(responseBody)
            }.getOrNull()

            val resultDto = parsedList?.firstOrNull() ?: dtoConId
            cacheLocal[resultDto.id ?: vehiculoId] = resultDto
            resultDto
        }
    }

    suspend fun consultarVehiculos(
        usuarioId: String,
        authToken: String? = null,
    ): List<VehiculoDto> = withContext(Dispatchers.IO) {
        if (sinConfigurar) {
            return@withContext cacheLocal.values.filter { it.usuarioId == usuarioId }
        }

        val url = "${supabaseUrl.trimEnd('/')}/rest/v1/vehiculo?usuario_id=eq.$usuarioId"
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
            val lista = json.decodeFromString<List<VehiculoDto>>(responseBody)
            lista.forEach { it.id?.let { id -> cacheLocal[id] = it } }
            lista
        }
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
