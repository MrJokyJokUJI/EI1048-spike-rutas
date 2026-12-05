package es.uji.ei1048.rutas.ui.feature.lugares

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.uji.ei1048.rutas.domain.usecase.AltaLugarPorCoordenadasUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel para la pantalla de lugares de interés (patrón MVVM + Observer).
 *
 * Solo llama a casos de uso de `domain/usecase/`; nunca accede directamente a
 * repositorios ni a fuentes de datos (ver ARQUITECTURA.md).
 */
class LugaresViewModel(
    private val altaLugarPorCoordenadasUseCase: AltaLugarPorCoordenadasUseCase,
    private val obtenerUsuarioIdActual: () -> String? = { "demo-user-id" },
) : ViewModel() {

    private val _state = MutableStateFlow(LugaresUiState())
    val state: StateFlow<LugaresUiState> = _state.asStateFlow()

    fun onEvent(event: LugaresEvent) {
        when (event) {
            is LugaresEvent.NombreCambiado -> _state.update { it.copy(nombre = event.nombre, error = null) }
            is LugaresEvent.LatitudCambiada -> _state.update { it.copy(latitud = event.latitud, error = null) }
            is LugaresEvent.LongitudCambiada -> _state.update { it.copy(longitud = event.longitud, error = null) }
            is LugaresEvent.ErrorDescartado -> _state.update { it.copy(error = null) }
            is LugaresEvent.MensajeExitoDescartado -> _state.update { it.copy(mensajeExito = null) }
            is LugaresEvent.GuardarLugar -> guardarLugar()
        }
    }

    private fun guardarLugar() {
        val actual = _state.value
        val usuarioId = obtenerUsuarioIdActual()
        if (usuarioId.isNullOrBlank()) {
            _state.update { it.copy(error = "Debe iniciar sesión para dar de alta un lugar de interés.") }
            return
        }

        val latDouble = actual.latitud.trim().replace(',', '.').toDoubleOrNull()
        val lonDouble = actual.longitud.trim().replace(',', '.').toDoubleOrNull()
        if (latDouble == null || lonDouble == null) {
            _state.update { it.copy(error = "Introduce una latitud y longitud numéricas válidas.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val resultado = altaLugarPorCoordenadasUseCase(
                usuarioId = usuarioId,
                nombre = actual.nombre,
                latitud = latDouble,
                longitud = lonDouble,
            )
            resultado.fold(
                onSuccess = { lugar ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            nombre = "",
                            latitud = "",
                            longitud = "",
                            ultimoLugarCreado = lugar,
                            mensajeExito = "Lugar \"${lugar.nombre}\" guardado correctamente.",
                        )
                    }
                },
                onFailure = { fallo ->
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = fallo.message ?: "Error desconocido al guardar el lugar.",
                        )
                    }
                },
            )
        }
    }
}
