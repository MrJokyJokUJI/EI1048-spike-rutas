package es.uji.ei1048.rutas.data.remote.supabase.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO para la serialización de la tabla `ruta_guardada` en Supabase (PostgREST).
 *
 * Usa `@SerialName` en snake_case para mapear con las columnas de PostgreSQL.
 * El trayecto se guarda en una columna jsonb como lista de puntos.
 */
@Serializable
data class RutaGuardadaDto(
    @SerialName("id")
    val id: String? = null,
    @SerialName("usuario_id")
    val usuarioId: String,
    @SerialName("origen")
    val origen: String,
    @SerialName("destino")
    val destino: String,
    @SerialName("modo")
    val modo: String,
    @SerialName("distancia_km")
    val distanciaKm: Double,
    @SerialName("duracion_min")
    val duracionMin: Double,
    @SerialName("trayecto")
    val trayecto: List<PuntoDto> = emptyList(),
    @SerialName("favorito")
    val favorito: Boolean = false,
)

@Serializable
data class PuntoDto(
    @SerialName("lat")
    val latitud: Double,
    @SerialName("lon")
    val longitud: Double,
)
