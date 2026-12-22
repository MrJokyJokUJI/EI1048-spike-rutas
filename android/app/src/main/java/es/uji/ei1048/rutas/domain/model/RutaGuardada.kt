package es.uji.ei1048.rutas.domain.model

/**
 * Entidad de dominio Ruta guardada (HU21–HU23, HU25).
 * Modelo en Kotlin puro sin anotaciones de serialización (ARQUITECTURA.md).
 *
 * El trayecto es la lista de puntos de la geometría de la ruta, de origen a destino.
 */
data class RutaGuardada(
    val id: String? = null,
    val usuarioId: String,
    val origen: String,
    val destino: String,
    val modo: String,
    val distanciaKm: Double,
    val duracionMin: Double,
    val trayecto: List<Punto>,
    val favorito: Boolean = false,
) {
    /** Nombre con el que se muestra la ruta en el listado, p. ej. «Castellón - Valencia». */
    val nombre: String
        get() = "$origen - $destino"

    /** Un trayecto es válido si tiene al menos origen y destino y todas sus coordenadas están en rango. */
    fun tieneTrayectoValido(): Boolean =
        trayecto.size >= 2 && trayecto.all { it.sonValidas() } && distanciaKm > 0.0
}
