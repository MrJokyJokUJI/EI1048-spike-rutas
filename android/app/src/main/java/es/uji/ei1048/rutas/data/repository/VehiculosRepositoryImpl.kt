package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.mapper.toDomain
import es.uji.ei1048.rutas.data.mapper.toDto
import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Implementación del puerto [VehiculosRepository] (patrón Repository).
 *
 * Aísla el dominio de los detalles de acceso a datos y comunicación con Supabase.
 */
class VehiculosRepositoryImpl(
    private val remoteDataSource: VehiculosRemoteDataSource,
    private val authTokenProvider: () -> String? = { null },
) : VehiculosRepository {

    override suspend fun altaVehiculo(vehiculo: Vehiculo): Result<Vehiculo> = withContext(Dispatchers.IO) {
        runCatching {
            val dto = vehiculo.toDto()
            val token = authTokenProvider()
            val resultadoDto = remoteDataSource.altaVehiculo(dto, token)
            resultadoDto.toDomain()
        }
    }

    override suspend fun consultarVehiculos(usuarioId: String): Result<List<Vehiculo>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = authTokenProvider()
            val listaDto = remoteDataSource.consultarVehiculos(usuarioId, token)
            listaDto.map { it.toDomain() }
        }
    }

    override suspend fun actualizarPrecioCarburante(
        usuarioId: String,
        vehiculoId: String,
        precio: Double,
    ): Result<Vehiculo> = withContext(Dispatchers.IO) {
        if (!precio.isFinite() || precio <= 0.0) {
            return@withContext Result.failure(
                IllegalArgumentException("El precio del carburante debe ser mayor que cero."),
            )
        }
        try {
            val dto = remoteDataSource.actualizarPrecioCarburante(
                usuarioId = usuarioId,
                vehiculoId = vehiculoId,
                precio = precio,
                authToken = authTokenProvider(),
            )
            Result.success(dto.toDomain())
        } catch (e: VehiculoNoEncontradoException) {
            Result.failure(e)
        } catch (e: IllegalArgumentException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(ServidorNoDisponibleException())
        }
    }
}
