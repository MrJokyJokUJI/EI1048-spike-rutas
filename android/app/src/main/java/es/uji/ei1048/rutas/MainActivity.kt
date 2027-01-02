package es.uji.ei1048.rutas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import es.uji.ei1048.rutas.ui.navigation.AppNav
import es.uji.ei1048.rutas.ui.theme.RutasTheme

/**
 * Única Activity de la aplicación. Restaura el aspecto persistido (HU29) y monta
 * el tema y el grafo de navegación; toda la navegación vive en [AppNav].
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as App).container
        setContent {
            var temaOscuro by mutableStateOf<Boolean?>(null)
            LaunchedEffect(Unit) {
                val sesion = container.authRepository.sesionActual()
                temaOscuro = sesion?.let {
                    container.preferenciasRepository.obtenerPreferencias(it.usuarioId)
                        .getOrNull()?.temaOscuro
                }
            }
            RutasTheme(oscuro = temaOscuro ?: isSystemInDarkTheme()) {
                AppNav(appContainer = container)
            }
        }
    }
}
