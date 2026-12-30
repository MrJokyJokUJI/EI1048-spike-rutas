package es.uji.ei1048.rutas.domain.model

/**
 * Preferencias de configuración local del usuario (HU26–HU28).
 * Kotlin puro: sin anotaciones de serialización ni dependencias de Android.
 */
data class Preferencias(
    val vehiculoPorDefectoId: String? = null,
)
