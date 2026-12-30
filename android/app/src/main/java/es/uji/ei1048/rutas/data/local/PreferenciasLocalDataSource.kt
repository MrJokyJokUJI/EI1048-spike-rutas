package es.uji.ei1048.rutas.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.preferenciasDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rutas_preferencias",
)

/**
 * Patrón Adapter: adapta la persistencia local de preferencias de configuración
 * (HU26–HU28) a Jetpack DataStore Preferences.
 *
 * Toda operación de E/S se ejecuta sobre [Dispatchers.IO] y las claves se
 * aíslan por `usuarioId` para soportar múltiples cuentas en el dispositivo.
 */
class PreferenciasLocalDataSource internal constructor(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.preferenciasDataStore)

    private fun keyVehiculoPorDefecto(usuarioId: String): Preferences.Key<String> =
        stringPreferencesKey("vehiculo_por_defecto_$usuarioId")

    suspend fun obtenerVehiculoPorDefecto(usuarioId: String): String? = withContext(Dispatchers.IO) {
        dataStore.data.first()[keyVehiculoPorDefecto(usuarioId)]
    }

    suspend fun guardarVehiculoPorDefecto(usuarioId: String, vehiculoId: String) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[keyVehiculoPorDefecto(usuarioId)] = vehiculoId
        }
        Unit
    }
}
