package es.uji.ei1048.rutas.domain.repository

import es.uji.ei1048.rutas.domain.model.Modo
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.Ruta

/**
 * Puerto de dominio para el cálculo de rutas (HU17, HU20).
 * Implementación real en data/ (ORS directions).
 */
interface CalculoRutaRepository {
    suspend fun calcularRuta(origen: Punto, destino: Punto, modo: Modo): Result<Ruta>
}
