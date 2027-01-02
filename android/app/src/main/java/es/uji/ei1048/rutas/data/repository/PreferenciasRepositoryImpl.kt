package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.local.PreferenciasLocalDataSource
import es.uji.ei1048.rutas.data.local.PreferenciasLocalStore
import es.uji.ei1048.rutas.domain.model.Preferencias
import es.uji.ei1048.rutas.domain.repository.PreferenciasRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Implementación del puerto [PreferenciasRepository] sobre DataStore (patrón Repository).
 *
 * Aísla el dominio de Android y garantiza que el aspecto y los valores por defecto
 * persistan entre sesiones y reinicios de la aplicación (HU29).
 */
class PreferenciasRepositoryImpl(
    private val localDataSource: PreferenciasLocalStore = PreferenciasLocalDataSource(),
) : PreferenciasRepository {

    override suspend fun obtenerPreferencias(usuarioId: String): Result<Preferencias> =
        withContext(Dispatchers.IO) {
            runCatching { localDataSource.obtener(usuarioId) }
        }

    override suspend fun guardarPreferencias(preferencias: Preferencias): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching { localDataSource.guardar(preferencias) }
        }
}
