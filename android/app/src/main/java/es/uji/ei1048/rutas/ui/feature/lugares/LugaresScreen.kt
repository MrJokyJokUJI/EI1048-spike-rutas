package es.uji.ei1048.rutas.ui.feature.lugares

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

/**
 * Pantalla de Alta de Lugar de Interés por coordenadas (HU06).
 *
 * Composable stateless: solo dibuja [state] y emite [onEvent]. Sin lógica de
 * negocio, sin repositorios y sin acceso a red (ver ARQUITECTURA.md).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LugaresScreen(
    state: LugaresUiState,
    onEvent: (LugaresEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.error) {
        state.error?.let { mensaje ->
            snackbarHostState.showSnackbar(mensaje)
            onEvent(LugaresEvent.ErrorDescartado)
        }
    }

    LaunchedEffect(state.mensajeExito) {
        state.mensajeExito?.let { mensaje ->
            snackbarHostState.showSnackbar(mensaje)
            onEvent(LugaresEvent.MensajeExitoDescartado)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Alta de Lugar de Interés", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Nuevo lugar por coordenadas (HU06)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )

                    OutlinedTextField(
                        value = state.nombre,
                        onValueChange = { onEvent(LugaresEvent.NombreCambiado(it)) },
                        label = { Text("Nombre del lugar") },
                        placeholder = { Text("Ej: Mirador de Madrid, UJI...") },
                        singleLine = true,
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = state.latitud,
                            onValueChange = { onEvent(LugaresEvent.LatitudCambiada(it)) },
                            label = { Text("Latitud") },
                            placeholder = { Text("40.4168") },
                            supportingText = { Text("-90 a 90") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            enabled = !state.isLoading,
                            modifier = Modifier.weight(1f),
                        )

                        OutlinedTextField(
                            value = state.longitud,
                            onValueChange = { onEvent(LugaresEvent.LongitudCambiada(it)) },
                            label = { Text("Longitud") },
                            placeholder = { Text("-3.7038") },
                            supportingText = { Text("-180 a 180") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            enabled = !state.isLoading,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Button(
                onClick = { onEvent(LugaresEvent.GuardarLugar) },
                enabled = !state.isLoading &&
                    state.nombre.isNotBlank() &&
                    state.latitud.isNotBlank() &&
                    state.longitud.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardando...")
                } else {
                    Text("Dar de alta lugar")
                }
            }

            state.ultimoLugarCreado?.let { lugar ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Último lugar registrado",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(text = lugar.nombre, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            text = "Lat: ${lugar.coordenadas.latitud}, Lon: ${lugar.coordenadas.longitud}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
