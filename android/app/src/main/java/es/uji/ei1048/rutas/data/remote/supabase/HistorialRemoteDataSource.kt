package es.uji.ei1048.rutas.data.remote.supabase

import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.dto.RutaRealizadaDto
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
 * Patrón Adapter: adapta las operaciones del historial de rutas realizadas a la API PostgREST
 * de Supabase (tabla `ruta_realizada`).
 *
 * Si el servidor no responde o devuelve un error 5xx se lanza [IOException] para que
 * el repositorio lo traduzca a `ServidorNoDisponibleException`; no se ocultan los fallos con
 * datos locales. Solo si no hay URL/key configuradas opera en memoria (modo demo/test).
 */
class HistorialRemoteDataSource(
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
    private val memoria = CopyOnWriteArrayList<RutaRealizadaDto>()

    private val sinConfigurar: Boolean
        get() = supabaseUrl.isBlank() || supabaseAnonKey.isBlank()

    suspend fun registrarRutaRealizada(
        dto: RutaRealizadaDto,
        authToken: String? = null,
    ): RutaRealizadaDto = withContext(Dispatchers.IO) {
        val dtoConId = dto.copy(id = dto.id ?: UUID.randomUUID().toString())

        if (sinConfigurar) {
            memoria.add(dtoConId)
            return@withContext dtoConId
        }

        val request = peticion("/rest/v1/ruta_realizada", authToken)
            .post(json.encodeToString(dtoConId).toRequestBody(jsonMediaType))
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=representation")
            .build()

        client.newCall(request).execute().use { response ->
            val cuerpo = comprobarRespuesta(response)
            json.decodeFromString<List<RutaRealizadaDto>>(cuerpo).firstOrNull() ?: dtoConId
        }
    }

    suspend fun consultarHistorial(
        usuarioId: String,
        authToken: String? = null,
    ): List<RutaRealizadaDto> = withContext(Dispatchers.IO) {
        if (sinConfigurar) {
            return@withContext memoria
                .filter { it.usuarioId == usuarioId }
                .sortedByDescending { it.fecha }
        }

        val request = peticion("/rest/v1/ruta_realizada?usuario_id=eq.$usuarioId&order=fecha.desc", authToken)
            .get()
            .addHeader("Accept", "application/json")
            .build()

        client.newCall(request).execute().use { response ->
            json.decodeFromString<List<RutaRealizadaDto>>(comprobarRespuesta(response))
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
