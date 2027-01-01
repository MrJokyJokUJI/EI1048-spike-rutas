package es.uji.ei1048.rutas.ui.feature.historial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.uji.ei1048.rutas.domain.usecase.ConsultarHistorialUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel de la pantalla de historial de rutas realizadas (patrón MVVM, HU24).
 */
class HistorialViewModel(
    private val consultarHistorialUseCase: ConsultarHistorialUseCase,
    private val obtenerUsuarioIdActual: () -> String? = { null },
) : ViewModel() {

    private val _state = MutableStateFlow(HistorialUiState())
    val state: StateFlow<HistorialUiState> = _state.asStateFlow()

    fun onEvent(event: HistorialEvent) {
        when (event) {
            is HistorialEvent.Cargar -> cargar()
            is HistorialEvent.ErrorDescartado -> _state.update { it.copy(error = null) }
        }
    }

    private fun cargar() {
        val usuarioId = obtenerUsuarioIdActual()
        if (usuarioId.isNullOrBlank()) {
            _state.update { it.copy(error = "Debe iniciar sesión para consultar su historial.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            consultarHistorialUseCase(usuarioId).fold(
                onSuccess = { rutas -> _state.update { it.copy(isLoading = false, rutas = rutas) } },
                onFailure = { e ->
                    _state.update {
                        it.copy(isLoading = false, error = e.message ?: "Error al cargar el historial.")
                    }
                },
            )
        }
    }
}
