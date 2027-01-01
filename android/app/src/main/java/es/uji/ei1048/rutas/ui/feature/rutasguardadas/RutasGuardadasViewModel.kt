package es.uji.ei1048.rutas.ui.feature.rutasguardadas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import es.uji.ei1048.rutas.domain.usecase.ConsultarRutasGuardadasUseCase
import es.uji.ei1048.rutas.domain.usecase.EliminarRutaGuardadaUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel de la pantalla de rutas guardadas (patrón MVVM).
 *
 * Expone un [StateFlow] inmutable y procesa eventos mediante [onEvent].
 * Solo usa casos de uso, nunca repositorios directamente.
 */
class RutasGuardadasViewModel(
    private val consultarRutasGuardadasUseCase: ConsultarRutasGuardadasUseCase,
    private val eliminarRutaGuardadaUseCase: EliminarRutaGuardadaUseCase? = null,
    private val obtenerUsuarioIdActual: () -> String? = { null },
) : ViewModel() {

    private val _state = MutableStateFlow(RutasGuardadasUiState())
    val state: StateFlow<RutasGuardadasUiState> = _state.asStateFlow()

    fun onEvent(event: RutasGuardadasEvent) {
        when (event) {
            is RutasGuardadasEvent.Cargar -> cargar()
            is RutasGuardadasEvent.Eliminar -> eliminar(event.rutaId)
            is RutasGuardadasEvent.ErrorDescartado -> _state.update { it.copy(error = null) }
        }
    }

    private fun cargar() {
        val usuarioId = obtenerUsuarioIdActual()
        if (usuarioId.isNullOrBlank()) {
            _state.update { it.copy(error = "Debe iniciar sesión para consultar sus rutas guardadas.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            consultarRutasGuardadasUseCase(usuarioId).fold(
                onSuccess = { rutas -> _state.update { it.copy(isLoading = false, rutas = rutas) } },
                onFailure = { e ->
                    _state.update {
                        it.copy(isLoading = false, error = e.message ?: "Error al consultar las rutas guardadas.")
                    }
                },
            )
        }
    }

    private fun eliminar(rutaId: String) {
        val useCase = eliminarRutaGuardadaUseCase ?: return
        val usuarioId = obtenerUsuarioIdActual()
        if (usuarioId.isNullOrBlank()) {
            _state.update { it.copy(error = "Debe iniciar sesión para eliminar rutas guardadas.") }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            useCase(usuarioId, rutaId).fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            rutas = it.rutas.filterNot { ruta -> ruta.id == rutaId },
                        )
                    }
                },
                onFailure = { e ->
                    _state.update {
                        it.copy(isLoading = false, error = e.message ?: "Error al eliminar la ruta guardada.")
                    }
                },
            )
        }
    }
}
