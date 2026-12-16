package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.DatosVehiculoIncompletosException
import es.uji.ei1048.rutas.domain.model.DistanciaInvalidaException
import es.uji.ei1048.rutas.domain.model.PrecioCarburanteInvalidoException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.strategy.CosteStrategy

/**
 * Caso de uso: coste en euros de una ruta en coche (HU18).
 *
 * Usa el último precio guardado en el vehículo y, si todavía no hay ninguno,
 * el precio por defecto de su tipo de energía.
 */
class CalcularCosteUseCase {

    suspend operator fun invoke(distanciaKm: Double, vehiculo: Vehiculo): Result<Double> {
        val estrategia = CosteStrategy.para(vehiculo.tipoEnergia)
        val precio = vehiculo.precioCarburante ?: estrategia.precioPorDefecto

        return when {
            !esPositivo(distanciaKm) -> Result.failure(DistanciaInvalidaException())
            !esPositivo(vehiculo.consumo) -> Result.failure(DatosVehiculoIncompletosException())
            !esPositivo(precio) -> Result.failure(PrecioCarburanteInvalidoException())
            else -> Result.success(estrategia.calcular(distanciaKm, vehiculo.consumo, precio))
        }
    }

    private fun esPositivo(valor: Double) = valor.isFinite() && valor > 0.0
}
