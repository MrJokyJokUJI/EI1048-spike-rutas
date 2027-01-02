package es.uji.ei1048.rutas.domain.repository

import es.uji.ei1048.rutas.domain.model.Preferencias

/**
 * Puerto de dominio para las preferencias locales de configuración y aspecto (HU26–HU29).
 *
 * La implementación vive en `data/repository` y delega en DataStore; el dominio
 * no conoce Android ni la fuente de persistencia (ver ARQUITECTURA.md).
 */
interface PreferenciasRepository {

    /** Devuelve las preferencias persistidas del usuario o los valores por defecto. */
    suspend fun obtenerPreferencias(usuarioId: String): Result<Preferencias>

    /** Persiste las preferencias del usuario para que se restauren al abrir la app (HU29). */
    suspend fun guardarPreferencias(preferencias: Preferencias): Result<Unit>
}
