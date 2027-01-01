package es.uji.ei1048.rutas.data.remote.supabase.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * DTO para la serialización de la tabla `ruta_realizada` en Supabase (PostgREST).
 *
 * Reutiliza [PuntoDto] para la columna jsonb `trayecto`.
 */
@Serializable
data class RutaRealizadaDto(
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
    @SerialName("fecha")
    val fecha: String,
    @SerialName("trayecto")
    val trayecto: List<PuntoDto> = emptyList(),
    @SerialName("vehiculo_id")
    val vehiculoId: String? = null,
    @SerialName("precio_carburante")
    val precioCarburante: Double? = null,
    @SerialName("coste")
    val coste: Double? = null,
    @SerialName("favorito")
    val favorito: Boolean = false,
)
