package es.uji.ei1048.rutas.domain.repository

import es.uji.ei1048.rutas.domain.model.TipoElementoFavorito

/**
 * Puerto de dominio para marcar o desmarcar como favoritos los elementos
 * de la aplicación (lugares de interés, vehículos y rutas guardadas) (HU25).
 * Kotlin puro: solo métodos suspend y tipos de dominio (ARQUITECTURA.md).
 */
interface FavoritosRepository {
    suspend fun marcarFavorito(
        usuarioId: String,
        tipo: TipoElementoFavorito,
        elementoId: String,
        favorito: Boolean,
    ): Result<Unit>
}
