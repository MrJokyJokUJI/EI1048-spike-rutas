package es.uji.ei1048.rutas.domain.repository

import es.uji.ei1048.rutas.domain.model.RutaRealizada

/**
 * Puerto de dominio para la persistencia del historial de rutas realizadas (HU24).
 * Kotlin puro: solo métodos suspend y tipos de dominio (ARQUITECTURA.md).
 */
interface HistorialRepository {

    /** Registra una ruta realizada en el historial del usuario autenticado. */
    suspend fun registrarRutaRealizada(ruta: RutaRealizada): Result<RutaRealizada>

    /** Consulta las rutas realizadas por el usuario ordenadas de más reciente a más antigua. */
    suspend fun consultarHistorial(usuarioId: String): Result<List<RutaRealizada>>
}
