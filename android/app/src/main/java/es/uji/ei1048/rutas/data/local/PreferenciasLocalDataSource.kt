package es.uji.ei1048.rutas.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import es.uji.ei1048.rutas.App
import es.uji.ei1048.rutas.domain.model.Preferencias
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.preferenciasDataStore by preferencesDataStore(name = "preferencias_usuario")

/**
 * Adaptador de preferencias locales sobre Preferences DataStore (HU26–HU29).
 *
 * Las claves se prefijan con el `usuarioId` para que las preferencias de distintos
 * usuarios del mismo dispositivo no se mezclen. Los datos sobreviven al cierre de la
 * aplicación y a fallos de red, por lo que el aspecto se restaura al abrirla (HU29).
 */
class PreferenciasLocalDataSource(
    context: Context = App.appContext,
) : PreferenciasLocalStore {

    private val dataStore = context.applicationContext.preferenciasDataStore

    private fun claveTemaOscuro(usuarioId: String) = booleanPreferencesKey("${usuarioId}_tema_oscuro")
    private fun claveVehiculoPorDefecto(usuarioId: String) = stringPreferencesKey("${usuarioId}_vehiculo_defecto")
    private fun claveTipoRutaPorDefecto(usuarioId: String) = stringPreferencesKey("${usuarioId}_tipo_ruta_defecto")

    override suspend fun obtener(usuarioId: String): Preferencias = withContext(Dispatchers.IO) {
        val prefs = dataStore.data.first()
        Preferencias(
            usuarioId = usuarioId,
            temaOscuro = prefs[claveTemaOscuro(usuarioId)] ?: false,
            vehiculoPorDefectoId = prefs[claveVehiculoPorDefecto(usuarioId)],
            tipoRutaPorDefecto = prefs[claveTipoRutaPorDefecto(usuarioId)],
        )
    }

    override suspend fun guardar(preferencias: Preferencias) = withContext(Dispatchers.IO) {
        val usuarioId = preferencias.usuarioId
        dataStore.edit { prefs ->
            prefs[claveTemaOscuro(usuarioId)] = preferencias.temaOscuro
            val vehiculo = preferencias.vehiculoPorDefectoId
            if (vehiculo == null) prefs.remove(claveVehiculoPorDefecto(usuarioId))
            else prefs[claveVehiculoPorDefecto(usuarioId)] = vehiculo
            val tipoRuta = preferencias.tipoRutaPorDefecto
            if (tipoRuta == null) prefs.remove(claveTipoRutaPorDefecto(usuarioId))
            else prefs[claveTipoRutaPorDefecto(usuarioId)] = tipoRuta
        }
        Unit
    }

    override suspend fun borrar(usuarioId: String) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs.remove(claveTemaOscuro(usuarioId))
            prefs.remove(claveVehiculoPorDefecto(usuarioId))
            prefs.remove(claveTipoRutaPorDefecto(usuarioId))
        }
        Unit
    }
}
