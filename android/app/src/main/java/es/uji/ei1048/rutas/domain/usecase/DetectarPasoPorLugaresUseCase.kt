package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Punto
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot

/**
 * Devuelve los lugares de interés por los que pasa una ruta (HU10): los que están
 * a [umbralMetros] o menos de su trayecto.
 */
class DetectarPasoPorLugaresUseCase(
    private val umbralMetros: Double = 50.0,
) {

    operator fun invoke(trayecto: List<Punto>, lugares: List<LugarInteres>): List<LugarInteres> =
        lugares.filter { distanciaAlTrayecto(it.coordenadas, trayecto) <= umbralMetros }

    private fun distanciaAlTrayecto(lugar: Punto, trayecto: List<Punto>): Double = when (trayecto.size) {
        0 -> Double.POSITIVE_INFINITY
        1 -> distanciaAlTramo(lugar, trayecto[0], trayecto[0])
        else -> trayecto.zipWithNext { a, b -> distanciaAlTramo(lugar, a, b) }.min()
    }

    /**
     * Distancia en metros del lugar al tramo a-b, no solo a sus extremos: en una recta larga
     * los puntos del trayecto pueden quedar lejos del lugar aunque la ruta pase por delante.
     * Aproxima la zona por un plano centrado en el lugar, suficiente para distancias cortas.
     */
    private fun distanciaAlTramo(lugar: Punto, a: Punto, b: Punto): Double {
        val metrosPorGradoLon = METROS_POR_GRADO * cos(lugar.latitud * PI / 180)
        val ax = (a.longitud - lugar.longitud) * metrosPorGradoLon
        val ay = (a.latitud - lugar.latitud) * METROS_POR_GRADO
        val dx = (b.longitud - a.longitud) * metrosPorGradoLon
        val dy = (b.latitud - a.latitud) * METROS_POR_GRADO
        val largo2 = dx * dx + dy * dy
        // Posición en el tramo (0 = a, 1 = b) del punto más cercano al lugar
        val t = if (largo2 == 0.0) 0.0 else (-(ax * dx + ay * dy) / largo2).coerceIn(0.0, 1.0)
        return hypot(ax + t * dx, ay + t * dy)
    }

    private companion object {
        const val METROS_POR_GRADO = 111_320.0
    }
}
