package es.uji.ei1048.rutas.data.remote.supabase

import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.dto.RutaGuardadaDto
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
 * Patrón Adapter: adapta las operaciones de rutas guardadas a la API PostgREST
 * de Supabase (tabla `ruta_guardada`).
 *
 * Si el servidor no responde o devuelve un error 5xx se lanza [IOException] para que
 * el repositorio lo traduzca a un error de dominio; no se ocultan los fallos con datos locales.
 * Solo si no hay URL/key configuradas en `local.properties` opera en memoria (modo demo).
 */
class RutasRemoteDataSource(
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

    // Almacén en memoria solo para el modo demo sin Supabase configurado
    private val memoria = CopyOnWriteArrayList<RutaGuardadaDto>()

    private val sinConfigurar: Boolean
        get() = supabaseUrl.isBlank() || supabaseAnonKey.isBlank()

    suspend fun guardarRuta(
        dto: RutaGuardadaDto,
        authToken: String? = null,
    ): RutaGuardadaDto = withContext(Dispatchers.IO) {
        val dtoConId = dto.copy(id = dto.id ?: UUID.randomUUID().toString())

        if (sinConfigurar) {
            memoria.add(dtoConId)
            return@withContext dtoConId
        }

        val request = peticion("/rest/v1/ruta_guardada", authToken)
            .post(json.encodeToString(dtoConId).toRequestBody(jsonMediaType))
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=representation")
            .build()

        client.newCall(request).execute().use { response ->
            val cuerpo = comprobarRespuesta(response)
            json.decodeFromString<List<RutaGuardadaDto>>(cuerpo).firstOrNull() ?: dtoConId
        }
    }

    suspend fun consultarRutasGuardadas(
        usuarioId: String,
        authToken: String? = null,
    ): List<RutaGuardadaDto> = withContext(Dispatchers.IO) {
        if (sinConfigurar) {
            return@withContext memoria.filter { it.usuarioId == usuarioId }
        }

        val request = peticion("/rest/v1/ruta_guardada?usuario_id=eq.$usuarioId&order=creada_en.asc", authToken)
            .get()
            .addHeader("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            json.decodeFromString<List<RutaGuardadaDto>>(comprobarRespuesta(response))
        }
    }

    suspend fun eliminarRutaGuardada(
        usuarioId: String,
        rutaId: String,
        authToken: String? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        if (sinConfigurar) {
            return@withContext memoria.removeIf { it.id == rutaId && it.usuarioId == usuarioId }
        }

        val request = peticion("/rest/v1/ruta_guardada?id=eq.$rutaId&usuario_id=eq.$usuarioId", authToken)
            .delete()
            .addHeader("Accept", "application/json")
            .addHeader("Prefer", "return=representation")
            .build()

        client.newCall(request).execute().use { response ->
            val cuerpo = comprobarRespuesta(response)
            json.decodeFromString<List<RutaGuardadaDto>>(cuerpo).isNotEmpty()
        }
    }

    private fun peticion(ruta: String, authToken: String?): Request.Builder =
        Request.Builder()
            .url("${supabaseUrl.trimEnd('/')}$ruta")
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Authorization", "Bearer ${authToken ?: supabaseAnonKey}")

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
