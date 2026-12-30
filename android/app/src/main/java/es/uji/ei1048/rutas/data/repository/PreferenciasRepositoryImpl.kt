package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.local.PreferenciasLocalDataSource
import es.uji.ei1048.rutas.domain.model.Preferencias
import es.uji.ei1048.rutas.domain.repository.PreferenciasRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Implementación del puerto [PreferenciasRepository] (patrón Repository).
 *
 * Aísla el dominio de Jetpack DataStore delegando en [PreferenciasLocalDataSource].
 */
class PreferenciasRepositoryImpl(
    private val localDataSource: PreferenciasLocalDataSource,
) : PreferenciasRepository {

    override suspend fun obtenerPreferencias(usuarioId: String): Result<Preferencias> =
        withContext(Dispatchers.IO) {
            runCatching {
                Preferencias(
                    vehiculoPorDefectoId = localDataSource.obtenerVehiculoPorDefecto(usuarioId),
                )
            }
        }

    override suspend fun establecerVehiculoPorDefecto(
        usuarioId: String,
        vehiculoId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            localDataSource.guardarVehiculoPorDefecto(usuarioId = usuarioId, vehiculoId = vehiculoId)
        }
    }
}
