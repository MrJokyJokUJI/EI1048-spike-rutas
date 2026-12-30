package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.mapper.toDomain
import es.uji.ei1048.rutas.data.mapper.toDto
import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.domain.model.FalloConexionServidorException
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.LugarNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Implementación del puerto [LugaresRepository] (patrón Repository).
 *
 * Aísla el dominio de los detalles de acceso a Supabase y conversión de DTOs.
 */
class LugaresRepositoryImpl(
    private val remoteDataSource: LugaresRemoteDataSource,
    private val authTokenProvider: () -> String? = { null },
) : LugaresRepository {

    override suspend fun altaLugar(lugar: LugarInteres): Result<LugarInteres> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = lugar.toDto()
            val token = authTokenProvider()
            remoteDataSource.altaLugar(dto = dto, authToken = token).toDomain()
        }
    }

    override suspend fun consultarLugares(usuarioId: String): Result<List<LugarInteres>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = authTokenProvider()
            remoteDataSource.consultarLugares(usuarioId = usuarioId, authToken = token).map { it.toDomain() }
        }
    }

    override suspend fun existePorNombre(usuarioId: String, nombre: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val token = authTokenProvider()
            remoteDataSource.existePorNombre(usuarioId = usuarioId, nombre = nombre, authToken = token)
        }
    }

    override suspend fun eliminarLugar(usuarioId: String, lugarId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val eliminado = remoteDataSource.eliminarLugar(
                usuarioId = usuarioId,
                lugarId = lugarId,
                authToken = authTokenProvider(),
            )
            if (eliminado) Result.success(Unit) else Result.failure(LugarNoEncontradoException())
        } catch (_: IOException) {
            Result.failure(FalloConexionServidorException())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
