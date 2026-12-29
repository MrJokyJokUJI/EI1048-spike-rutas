package es.uji.ei1048.rutas.domain.repository

import es.uji.ei1048.rutas.domain.model.TipoEnergia

/**
 * Puerto de dominio para consultar el precio vigente en la API externa de carburantes (HU16, HU18).
 *
 * Implementado en data/ por `PrecioCarburanteRepositoryImpl`.
 */
interface PrecioCarburanteRepository {

    /**
     * Obtiene el precio vigente por unidad (€/l para [TipoEnergia.COMBUSTIBLE], €/kWh para
     * [TipoEnergia.ELECTRICO]) desde la API externa de precios.
     */
    suspend fun obtenerPrecio(tipoEnergia: TipoEnergia): Result<Double>
}
