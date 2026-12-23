package es.uji.ei1048.rutas.domain.model

/**
 * Modo de movilidad para el cálculo de rutas (HU17, HU19, HU20).
 * Modelo de dominio puro (sin dependencias de red/framework).
 */
enum class Modo {
    COCHE,
    BICI,
    PIE,
}
