package es.uji.ei1048.rutas.data.local

import es.uji.ei1048.rutas.domain.model.Sesion

/**
 * Persistencia local de la sesión activa para restaurarla al abrir la aplicación (HU29).
 *
 * Patrón Adapter: aísla al repositorio de autenticación del mecanismo concreto
 * (DataStore) y permite sustituirlo en pruebas unitarias sin mocks de framework.
 */
interface SesionLocalDataSource {
    suspend fun guardar(sesion: Sesion)
    suspend fun obtener(): Sesion?
    suspend fun borrar()
}
