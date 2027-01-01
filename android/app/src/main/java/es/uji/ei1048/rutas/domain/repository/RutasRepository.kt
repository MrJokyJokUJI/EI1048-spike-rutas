package es.uji.ei1048.rutas.domain.repository

import es.uji.ei1048.rutas.domain.model.RutaGuardada

/**
 * Puerto de dominio para la persistencia de rutas guardadas (HU21–HU23).
 * Kotlin puro: solo métodos suspend y tipos de dominio (ARQUITECTURA.md).
 */
interface RutasRepository {

    /** Guarda una ruta para el usuario autenticado (HU21). */
    suspend fun guardarRuta(ruta: RutaGuardada): Result<RutaGuardada>

    /** Consulta las rutas guardadas por el usuario (HU22). */
    suspend fun consultarRutasGuardadas(usuarioId: String): Result<List<RutaGuardada>>

    /** Elimina una ruta guardada perteneciente al usuario (HU23). */
    suspend fun eliminarRutaGuardada(usuarioId: String, rutaId: String): Result<Unit>
}
