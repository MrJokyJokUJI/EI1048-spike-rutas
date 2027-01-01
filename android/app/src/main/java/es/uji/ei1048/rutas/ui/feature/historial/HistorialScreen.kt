package es.uji.ei1048.rutas.ui.feature.historial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.uji.ei1048.rutas.domain.model.RutaRealizada
import java.util.Locale

/**
 * Pantalla del historial de rutas realizadas (HU24).
 * Componente stateless: solo dibuja [state] y envía [onEvent].
 */
@Composable
fun HistorialScreen(
    state: HistorialUiState,
    onEvent: (HistorialEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) { onEvent(HistorialEvent.Cargar) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Historial de rutas", style = MaterialTheme.typography.headlineSmall)

        when {
            state.isLoading -> CircularProgressIndicator()
            state.error != null -> {
                Text(text = state.error, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { onEvent(HistorialEvent.Cargar) }) { Text("Reintentar") }
            }
            state.rutas.isEmpty() -> Text("Todavía no tienes rutas realizadas.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.rutas, key = { it.id ?: "${it.nombre}-${it.fecha}" }) { ruta ->
                    TarjetaRutaRealizada(ruta)
                }
            }
        }
    }
}

@Composable
private fun TarjetaRutaRealizada(ruta: RutaRealizada) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = ruta.nombre, style = MaterialTheme.typography.titleMedium)
            Text(
                text = String.format(
                    Locale("es", "ES"),
                    "%s · %.1f km · %.0f min",
                    ruta.modo,
                    ruta.distanciaKm,
                    ruta.duracionMin,
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = ruta.fecha,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ruta.coste?.let { coste ->
                Text(
                    text = String.format(Locale("es", "ES"), "Coste: %.2f €", coste),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
