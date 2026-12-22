package es.uji.ei1048.rutas.data.mapper

import es.uji.ei1048.rutas.data.remote.supabase.dto.PuntoDto
import es.uji.ei1048.rutas.data.remote.supabase.dto.RutaGuardadaDto
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada

/**
 * Patrón Mapper: convierte entre el modelo de dominio [RutaGuardada] y el DTO [RutaGuardadaDto].
 */
fun RutaGuardadaDto.toDomain(): RutaGuardada = RutaGuardada(
    id = id,
    usuarioId = usuarioId,
    origen = origen,
    destino = destino,
    modo = modo,
    distanciaKm = distanciaKm,
    duracionMin = duracionMin,
    trayecto = trayecto.map { Punto(latitud = it.latitud, longitud = it.longitud) },
    favorito = favorito,
)

fun RutaGuardada.toDto(): RutaGuardadaDto = RutaGuardadaDto(
    id = id,
    usuarioId = usuarioId,
    origen = origen,
    destino = destino,
    modo = modo,
    distanciaKm = distanciaKm,
    duracionMin = duracionMin,
    trayecto = trayecto.map { PuntoDto(latitud = it.latitud, longitud = it.longitud) },
    favorito = favorito,
)
