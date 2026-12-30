package es.uji.ei1048.rutas.domain.repository

import es.uji.ei1048.rutas.domain.model.Preferencias

/**
 * Puerto de dominio para la persistencia de preferencias de configuración (HU26–HU28).
 * Kotlin puro: solo métodos suspend y tipos de dominio (ARQUITECTURA.md).
 */
interface PreferenciasRepository {
    suspend fun obtenerPreferencias(usuarioId: String): Result<Preferencias>
    suspend fun establecerVehiculoPorDefecto(usuarioId: String, vehiculoId: String): Result<Unit>
}
