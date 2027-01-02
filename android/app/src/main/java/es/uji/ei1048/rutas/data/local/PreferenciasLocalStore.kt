package es.uji.ei1048.rutas.data.local

import es.uji.ei1048.rutas.domain.model.Preferencias

/**
 * Persistencia local de preferencias de configuración y aspecto (HU26–HU29).
 *
 * Patrón Adapter: permite al repositorio de dominio conservar las preferencias
 * entre reinicios sin depender de Android ni de DataStore en las pruebas unitarias.
 */
interface PreferenciasLocalStore {
    suspend fun obtener(usuarioId: String): Preferencias
    suspend fun guardar(preferencias: Preferencias)
    suspend fun borrar(usuarioId: String)
}
