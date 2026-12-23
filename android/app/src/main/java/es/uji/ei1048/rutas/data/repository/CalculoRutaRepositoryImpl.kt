package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.ors.OrsDataSource
import es.uji.ei1048.rutas.domain.model.Modo
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.Ruta
import es.uji.ei1048.rutas.domain.repository.CalculoRutaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Implementación del puerto [CalculoRutaRepository] (HU17).
 * Aísla al dominio del proveedor ORS.
 */
class CalculoRutaRepositoryImpl(
    private val orsDataSource: OrsDataSource = OrsDataSource(),
) : CalculoRutaRepository {

    override suspend fun calcularRuta(origen: Punto, destino: Punto, modo: Modo): Result<Ruta> =
        withContext(Dispatchers.IO) {
            runCatching { orsDataSource.calcularRuta(origen = origen, destino = destino, modo = modo) }
        }
}
