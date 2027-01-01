package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.mapper.toDomain
import es.uji.ei1048.rutas.data.mapper.toDto
import es.uji.ei1048.rutas.data.remote.supabase.HistorialRemoteDataSource
import es.uji.ei1048.rutas.domain.model.RutaRealizada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.HistorialRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Implementación del puerto [HistorialRepository] (patrón Repository).
 *
 * Aísla el dominio de Supabase y traduce los fallos de red a [ServidorNoDisponibleException].
 */
class HistorialRepositoryImpl(
    private val remoteDataSource: HistorialRemoteDataSource = HistorialRemoteDataSource(),
    private val authTokenProvider: () -> String? = { null },
) : HistorialRepository {

    override suspend fun registrarRutaRealizada(ruta: RutaRealizada): Result<RutaRealizada> =
        withContext(Dispatchers.IO) {
            if (ruta.usuarioId.isBlank()) {
                return@withContext Result.failure(UsuarioNoAutenticadoException())
            }
            ejecutar {
                remoteDataSource.registrarRutaRealizada(
                    dto = ruta.toDto(),
                    authToken = authTokenProvider(),
                ).toDomain()
            }
        }

    override suspend fun consultarHistorial(usuarioId: String): Result<List<RutaRealizada>> =
        withContext(Dispatchers.IO) {
            if (usuarioId.isBlank()) {
                return@withContext Result.failure(UsuarioNoAutenticadoException())
            }
            ejecutar {
                remoteDataSource.consultarHistorial(
                    usuarioId = usuarioId,
                    authToken = authTokenProvider(),
                ).map { it.toDomain() }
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
