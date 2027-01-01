package es.uji.ei1048.rutas.data.remote.supabase

import es.uji.ei1048.rutas.data.remote.supabase.dto.VehiculoDto
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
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
    private val supabaseUrl: String = "",
    private val supabaseAnonKey: String = "",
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

    /**
     * Actualiza los datos de un vehículo existente mediante PATCH a PostgREST (HU14).
     */
    suspend fun actualizarVehiculo(
        dto: VehiculoDto,
        authToken: String? = null,
    ): VehiculoDto = withContext(Dispatchers.IO) {
        val vehiculoId = dto.id?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw VehiculoNoEncontradoException()

        if (sinConfigurar) {
            val actual = cacheLocal[vehiculoId]?.takeIf { it.usuarioId == dto.usuarioId }
                ?: throw VehiculoNoEncontradoException()
            val actualizado = dto.copy(id = actual.id)
            cacheLocal[vehiculoId] = actualizado
            return@withContext actualizado
        }

        val url = "${supabaseUrl.trimEnd('/')}/rest/v1/vehiculo?id=eq.$vehiculoId&usuario_id=eq.${dto.usuarioId}"
        val token = authToken ?: supabaseAnonKey
        val bodyString = buildJsonObject {
            put("nombre", dto.nombre)
            put("tipo_energia", dto.tipoEnergia)
            put("consumo", dto.consumo)
            put("precio_carburante", dto.precioCarburante)
            put("km_recorridos", dto.kmRecorridos)
            put("favorito", dto.favorito)
        }.toString()
        val body = bodyString.toRequestBody(jsonMediaType)

        val request = Request.Builder()
            .url(url)
            .patch(body)
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Authorization", "Bearer $token")
            .addHeader("Content-Type", "application/json")
            .addHeader("Prefer", "return=representation")
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = comprobarRespuesta(response)
            val lista = json.decodeFromString<List<VehiculoDto>>(responseBody)
            val actualizado = lista.firstOrNull() ?: throw VehiculoNoEncontradoException()
            actualizado.id?.let { cacheLocal[it] = actualizado }
            actualizado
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
