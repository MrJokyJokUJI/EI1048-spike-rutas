package es.uji.ei1048.rutas.data.mapper

import es.uji.ei1048.rutas.data.remote.supabase.dto.LugarInteresDto
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Punto
import java.util.UUID

/**
 * Patrón Mapper: convierte entre el modelo de dominio [LugarInteres] y el DTO [LugarInteresDto].
 */
fun LugarInteresDto.toDomain(): LugarInteres = LugarInteres(
    id = id ?: UUID.randomUUID().toString(),
    usuarioId = usuarioId,
    nombre = nombre,
    coordenadas = Punto(
        latitud = latitud,
        longitud = longitud,
    ),
    favorito = favorito,
    visitas = visitas,
)

fun LugarInteres.toDto(): LugarInteresDto = LugarInteresDto(
    id = id,
    usuarioId = usuarioId,
    nombre = nombre,
    latitud = coordenadas.latitud,
    longitud = coordenadas.longitud,
    favorito = favorito,
    visitas = visitas,
)
