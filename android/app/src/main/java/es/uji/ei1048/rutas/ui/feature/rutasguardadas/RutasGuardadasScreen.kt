package es.uji.ei1048.rutas.ui.feature.rutasguardadas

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
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import java.util.Locale

/**
 * Pantalla del listado de rutas guardadas (HU22).
 * Solo dibuja el estado y envía eventos a la ViewModel.
 */
@Composable
fun RutasGuardadasScreen(
    state: RutasGuardadasUiState,
    onEvent: (RutasGuardadasEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(Unit) { onEvent(RutasGuardadasEvent.Cargar) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text = "Rutas guardadas", style = MaterialTheme.typography.headlineSmall)

        when {
            state.isLoading -> CircularProgressIndicator()
            state.error != null -> {
                Text(text = state.error, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { onEvent(RutasGuardadasEvent.Cargar) }) { Text("Reintentar") }
            }
            state.rutas.isEmpty() -> Text("Todavía no tienes rutas guardadas.")
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.rutas, key = { it.id ?: it.nombre }) { ruta ->
                    TarjetaRuta(
                        ruta = ruta,
                        onEliminar = { ruta.id?.let { id -> onEvent(RutasGuardadasEvent.Eliminar(id)) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun TarjetaRuta(
    ruta: RutaGuardada,
    onEliminar: () -> Unit,
) {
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
            if (ruta.id != null) {
                TextButton(onClick = onEliminar) {
                    Text("Eliminar", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
