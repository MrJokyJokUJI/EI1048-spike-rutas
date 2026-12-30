package es.uji.ei1048.rutas.data.remote.supabase

import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.domain.model.TipoElementoFavorito
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Patrón Adapter: actualiza la columna `favorito` en las tablas de Supabase
 * (`lugar_interes`, `vehiculo` y `ruta_guardada`) mediante la API PostgREST (HU25).
 *
 * Un fallo del servidor o de red se lanza como [IOException] para que el repositorio
 * lo traduzca a un error de dominio; nunca se oculta con datos locales.
 */
class FavoritosRemoteDataSource(
    private val client: OkHttpClient = OkHttpClient(),
    private val supabaseUrl: String = BuildConfig.SUPABASE_URL,
    private val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
) {

    @Serializable
    private data class ActualizarFavoritoBody(
        val favorito: Boolean,
    )

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Actualiza la columna `favorito` del elemento en Supabase y devuelve `true`
     * si se encontró y actualizó la fila, o `false` si no existía.
     */
    suspend fun marcarFavorito(
        usuarioId: String,
        tipo: TipoElementoFavorito,
        elementoId: String,
        favorito: Boolean,
        authToken: String? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        if (supabaseUrl.isBlank() || supabaseAnonKey.isBlank()) {
            throw IllegalStateException("Faltan supabase.url y supabase.anon-key en android/local.properties")
        }

        val tabla = when (tipo) {
            TipoElementoFavorito.LUGAR_INTERES -> "lugar_interes"
            TipoElementoFavorito.VEHICULO -> "vehiculo"
            TipoElementoFavorito.RUTA_GUARDADA -> "ruta_guardada"
        }

        val body = json.encodeToString(ActualizarFavoritoBody(favorito = favorito))
            .toRequestBody(jsonMediaType)

        val request = Request.Builder()
            .url("${supabaseUrl.trimEnd('/')}/rest/v1/$tabla?id=eq.$elementoId&usuario_id=eq.$usuarioId")
            .patch(body)
            .addHeader("apikey", supabaseAnonKey)
            .addHeader("Authorization", "Bearer ${authToken ?: supabaseAnonKey}")
            .addHeader("Content-Type", "application/json")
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
            json.parseToJsonElement(cuerpo).jsonArray.isNotEmpty()
        }
    }
}
