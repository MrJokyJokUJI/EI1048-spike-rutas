package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.FavoritosRemoteDataSource
import es.uji.ei1048.rutas.domain.model.ElementoNoEncontradoException
import es.uji.ei1048.rutas.domain.model.FalloConexionServidorException
import es.uji.ei1048.rutas.domain.model.TipoElementoFavorito
import es.uji.ei1048.rutas.domain.repository.FavoritosRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Implementación del puerto [FavoritosRepository] (patrón Repository).
 *
 * Aísla el dominio de Supabase PostgREST y traduce las ausencias de fila a
 * [ElementoNoEncontradoException] y los fallos de red a [FalloConexionServidorException].
 */
class FavoritosRepositoryImpl(
    private val remoteDataSource: FavoritosRemoteDataSource,
    private val authTokenProvider: () -> String? = { null },
) : FavoritosRepository {

    override suspend fun marcarFavorito(
        usuarioId: String,
        tipo: TipoElementoFavorito,
        elementoId: String,
        favorito: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val actualizado = remoteDataSource.marcarFavorito(
                usuarioId = usuarioId,
                tipo = tipo,
                elementoId = elementoId,
                favorito = favorito,
                authToken = authTokenProvider(),
            )
            if (actualizado) Result.success(Unit) else Result.failure(ElementoNoEncontradoException())
        } catch (_: IOException) {
            Result.failure(FalloConexionServidorException())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
