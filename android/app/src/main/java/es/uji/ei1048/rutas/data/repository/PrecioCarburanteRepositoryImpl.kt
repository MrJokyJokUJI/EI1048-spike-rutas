package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.combustible.PrecioCarburanteDataSource
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.repository.PrecioCarburanteRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Implementación del puerto [PrecioCarburanteRepository] (patrón Repository, HU16).
 *
 * Delega en [PrecioCarburanteDataSource] y traduce cualquier fallo de red o respuesta inválida
 * de la API externa a [ServidorNoDisponibleException].
 */
class PrecioCarburanteRepositoryImpl(
    private val dataSource: PrecioCarburanteDataSource = PrecioCarburanteDataSource(),
) : PrecioCarburanteRepository {

    override suspend fun obtenerPrecio(tipoEnergia: TipoEnergia): Result<Double> =
        withContext(Dispatchers.IO) {
            try {
                val precio = dataSource.obtenerPrecio(tipoEnergia)
                if (precio.isFinite() && precio > 0.0) {
                    Result.success(precio)
                } else {
                    Result.failure(ServidorNoDisponibleException())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(ServidorNoDisponibleException())
            }
        }
}
