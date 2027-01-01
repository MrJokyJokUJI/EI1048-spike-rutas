package es.uji.ei1048.rutas.domain.model

/**
 * Modelo de dominio que representa una ruta realizada registrada en el historial (HU24).
 *
 * Código Kotlin puro sin anotaciones de serialización ni dependencias de Android/BD.
 */
data class RutaRealizada(
    val id: String? = null,
    val usuarioId: String,
    val origen: String,
    val destino: String,
    val modo: String,
    val distanciaKm: Double,
    val duracionMin: Double,
    val fecha: String,
    val trayecto: List<Punto>,
    val vehiculoId: String? = null,
    val precioCarburante: Double? = null,
    val coste: Double? = null,
    val favorito: Boolean = false,
) {
    val nombre: String get() = "$origen - $destino"
}
