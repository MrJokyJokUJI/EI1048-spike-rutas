package es.uji.ei1048.rutas.data.mapper

import es.uji.ei1048.rutas.data.remote.supabase.dto.PuntoDto
import es.uji.ei1048.rutas.data.remote.supabase.dto.RutaRealizadaDto
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaRealizada

/**
 * Patrón Mapper: convierte entre el modelo de dominio [RutaRealizada] y el DTO [RutaRealizadaDto].
 */
fun RutaRealizadaDto.toDomain(): RutaRealizada = RutaRealizada(
    id = id,
    usuarioId = usuarioId,
    origen = origen,
    destino = destino,
    modo = modo,
    distanciaKm = distanciaKm,
    duracionMin = duracionMin,
    fecha = fecha,
    trayecto = trayecto.map { Punto(latitud = it.latitud, longitud = it.longitud) },
    vehiculoId = vehiculoId,
    precioCarburante = precioCarburante,
    coste = coste,
    favorito = favorito,
)

fun RutaRealizada.toDto(): RutaRealizadaDto = RutaRealizadaDto(
    id = id,
    usuarioId = usuarioId,
    origen = origen,
    destino = destino,
    modo = modo,
    distanciaKm = distanciaKm,
    duracionMin = duracionMin,
    fecha = fecha,
    trayecto = trayecto.map { PuntoDto(latitud = it.latitud, longitud = it.longitud) },
    vehiculoId = vehiculoId,
    precioCarburante = precioCarburante,
    coste = coste,
    favorito = favorito,
)
