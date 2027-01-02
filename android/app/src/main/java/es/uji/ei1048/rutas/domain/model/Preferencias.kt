package es.uji.ei1048.rutas.domain.model

/**
 * Preferencias locales de configuración y aspecto de un usuario (HU26–HU29).
 *
 * Modelo de dominio puro: se persiste en DataStore mediante
 * `PreferenciasLocalDataSource` y no contiene tipos de Android ni de Supabase
 * (ver ARQUITECTURA.md, R6).
 *
 * @property usuarioId Propietario de las preferencias.
 * @property temaOscuro Indica si el aspecto de la aplicación es oscuro (HU28).
 * @property vehiculoPorDefectoId Vehículo elegido por defecto para calcular rutas (HU26).
 * @property tipoRutaPorDefecto Criterio por defecto: RAPIDA, CORTA o ECONOMICA (HU27).
 */
data class Preferencias(
    val usuarioId: String,
    val temaOscuro: Boolean = false,
    val vehiculoPorDefectoId: String? = null,
    val tipoRutaPorDefecto: String? = null,
)
