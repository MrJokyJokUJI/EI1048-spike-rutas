package es.uji.ei1048.rutas.domain.strategy

import es.uji.ei1048.rutas.domain.model.TipoEnergia

/**
 * Patrón Strategy: cálculo del coste en euros de una ruta según la energía del coche (HU18).
 */
interface CosteStrategy {

    /** Precio en euros por unidad de energía cuando el vehículo aún no tiene ninguno guardado. */
    val precioPorDefecto: Double

    /**
     * @param consumo Consumo medio cada 100 km (litros o kWh).
     * @param precio Precio por litro o por kWh.
     */
    fun calcular(distanciaKm: Double, consumo: Double, precio: Double): Double

    companion object {
        fun para(tipoEnergia: TipoEnergia): CosteStrategy = when (tipoEnergia) {
            TipoEnergia.COMBUSTIBLE -> CombustibleStrategy
            TipoEnergia.ELECTRICO -> ElectricoStrategy
        }
    }
}

/** coste(€) = distancia(km)/100 × consumo(l/100 km) × precio(€/l) */
object CombustibleStrategy : CosteStrategy {
    override val precioPorDefecto = 1.65

    override fun calcular(distanciaKm: Double, consumo: Double, precio: Double): Double =
        distanciaKm / 100 * consumo * precio
}

/** coste(€) = distancia(km)/100 × consumo(kWh/100 km) × precio(€/kWh) */
object ElectricoStrategy : CosteStrategy {
    override val precioPorDefecto = 0.20

    override fun calcular(distanciaKm: Double, consumo: Double, precio: Double): Double =
        distanciaKm / 100 * consumo * precio
}
