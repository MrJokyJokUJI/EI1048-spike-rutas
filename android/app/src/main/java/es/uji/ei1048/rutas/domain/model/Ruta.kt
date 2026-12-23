package es.uji.ei1048.rutas.domain.model

/**
 * Resultado del cálculo de una ruta (HU17).
 * Contiene la geometría del trayecto y las métricas básicas.
 */
data class Ruta(
    val puntos: List<Punto>,
    val distanciaKm: Double,
    val duracionMin: Double,
)
