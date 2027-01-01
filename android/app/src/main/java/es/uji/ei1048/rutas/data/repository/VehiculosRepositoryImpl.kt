package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.mapper.toDomain
import es.uji.ei1048.rutas.data.mapper.toDto
import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Implementación del puerto [VehiculosRepository] (patrón Repository).
 *
 * Aísla el dominio de los detalles de acceso a datos y comunicación con Supabase,
 * y traduce los fallos de red a [ServidorNoDisponibleException].
 */
class VehiculosRepositoryImpl(
    private val remoteDataSource: VehiculosRemoteDataSource,
    private val authTokenProvider: () -> String? = { null },
) : VehiculosRepository {

    override suspend fun altaVehiculo(vehiculo: Vehiculo): Result<Vehiculo> = withContext(Dispatchers.IO) {
        ejecutar {
            val dto = vehiculo.toDto()
            val token = authTokenProvider()
            remoteDataSource.altaVehiculo(dto, token).toDomain()
        }
    }

    override suspend fun consultarVehiculos(usuarioId: String): Result<List<Vehiculo>> = withContext(Dispatchers.IO) {
        ejecutar {
            val token = authTokenProvider()
            remoteDataSource.consultarVehiculos(usuarioId, token).map { it.toDomain() }
        }
    }

    override suspend fun actualizarVehiculo(vehiculo: Vehiculo): Result<Vehiculo> = withContext(Dispatchers.IO) {
        ejecutar {
            val dto = vehiculo.toDto()
            val token = authTokenProvider()
            remoteDataSource.actualizarVehiculo(dto, token).toDomain()
        }
    }

    private inline fun <T> ejecutar(bloque: () -> T): Result<T> =
        try {
            Result.success(bloque())
        } catch (_: IOException) {
            Result.failure(ServidorNoDisponibleException())
        } catch (e: Exception) {
            Result.failure(e)
        }
}
