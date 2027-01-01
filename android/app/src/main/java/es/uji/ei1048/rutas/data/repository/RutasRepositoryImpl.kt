package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.mapper.toDomain
import es.uji.ei1048.rutas.data.mapper.toDto
import es.uji.ei1048.rutas.data.remote.supabase.RutasRemoteDataSource
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.RutaNoEncontradaException
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Implementación del puerto [RutasRepository] (patrón Repository).
 *
 * Aísla el dominio de Supabase y traduce los fallos de red a [ServidorNoDisponibleException].
 */
class RutasRepositoryImpl(
    private val remoteDataSource: RutasRemoteDataSource = RutasRemoteDataSource(),
    private val authTokenProvider: () -> String? = { null },
) : RutasRepository {

    override suspend fun guardarRuta(ruta: RutaGuardada): Result<RutaGuardada> = withContext(Dispatchers.IO) {
        ejecutar {
            remoteDataSource.guardarRuta(dto = ruta.toDto(), authToken = authTokenProvider()).toDomain()
        }
    }

    override suspend fun consultarRutasGuardadas(usuarioId: String): Result<List<RutaGuardada>> =
        withContext(Dispatchers.IO) {
            ejecutar {
                remoteDataSource.consultarRutasGuardadas(usuarioId = usuarioId, authToken = authTokenProvider())
                    .map { it.toDomain() }
            }
        }

    override suspend fun eliminarRutaGuardada(usuarioId: String, rutaId: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            ejecutar {
                val eliminada = remoteDataSource.eliminarRutaGuardada(
                    usuarioId = usuarioId,
                    rutaId = rutaId,
                    authToken = authTokenProvider(),
                )
                if (!eliminada) {
                    throw RutaNoEncontradaException()
                }
            }
        }

    private inline fun <T> ejecutar(bloque: () -> T): Result<T> =
        try {
            Result.success(bloque())
        } catch (e: IOException) {
            Result.failure(ServidorNoDisponibleException())
        } catch (e: Exception) {
            Result.failure(e)
        }
}
