package es.uji.ei1048.rutas.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import es.uji.ei1048.rutas.App
import es.uji.ei1048.rutas.domain.model.Sesion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

private val Context.sesionDataStore by preferencesDataStore(name = "auth_sesion")

private object ClavesSesion {
    val USUARIO_ID = stringPreferencesKey("usuario_id")
    val EMAIL = stringPreferencesKey("email")
    val TOKEN = stringPreferencesKey("token")
}

/**
 * Adaptador de persistencia de la sesión sobre Preferences DataStore (HU29).
 *
 * Sobrevive al cierre normal y a la muerte del proceso, de modo que una nueva
 * instancia de `AuthRepositoryImpl` recupera la sesión sin volver a autenticarse.
 * `cerrarSesion()` elimina los tres valores para no restaurar sesiones cerradas.
 */
class AuthLocalDataSource(
    context: Context = App.appContext,
) : SesionLocalDataSource {

    private val dataStore = context.applicationContext.sesionDataStore

    override suspend fun guardar(sesion: Sesion) = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs[ClavesSesion.USUARIO_ID] = sesion.usuarioId
            prefs[ClavesSesion.EMAIL] = sesion.email
            prefs[ClavesSesion.TOKEN] = sesion.token
        }
        Unit
    }

    override suspend fun obtener(): Sesion? = withContext(Dispatchers.IO) {
        val prefs = dataStore.data.first()
        val usuarioId = prefs[ClavesSesion.USUARIO_ID]
        val email = prefs[ClavesSesion.EMAIL]
        val token = prefs[ClavesSesion.TOKEN]
        if (usuarioId.isNullOrBlank() || email.isNullOrBlank() || token.isNullOrBlank()) {
            null
        } else {
            Sesion(usuarioId = usuarioId, email = email, token = token)
        }
    }

    override suspend fun borrar() = withContext(Dispatchers.IO) {
        dataStore.edit { prefs ->
            prefs.remove(ClavesSesion.USUARIO_ID)
            prefs.remove(ClavesSesion.EMAIL)
            prefs.remove(ClavesSesion.TOKEN)
        }
        Unit
    }
}
