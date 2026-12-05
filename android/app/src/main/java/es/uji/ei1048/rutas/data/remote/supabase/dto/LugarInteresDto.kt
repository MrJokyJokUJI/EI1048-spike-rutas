package es.uji.ei1048.rutas.data.remote.supabase.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO para la serialización de la tabla `lugar_interes` en Supabase (PostgREST).
 *
 * Usa `@SerialName` en snake_case para mapear con las columnas de PostgreSQL
 * (ver ARQUITECTURA.md).
 */
@Serializable
data class LugarInteresDto(
    @SerialName("id")
    val id: String? = null,
    @SerialName("usuario_id")
    val usuarioId: String,
    @SerialName("nombre")
    val nombre: String,
    @SerialName("latitud")
    val latitud: Double,
    @SerialName("longitud")
    val longitud: Double,
    @SerialName("favorito")
    val favorito: Boolean = false,
    @SerialName("visitas")
    val visitas: Int = 0,
)
