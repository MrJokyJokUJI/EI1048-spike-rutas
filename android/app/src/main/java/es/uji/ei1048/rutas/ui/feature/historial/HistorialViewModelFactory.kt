package es.uji.ei1048.rutas.ui.feature.historial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import es.uji.ei1048.rutas.domain.usecase.ConsultarHistorialUseCase

/**
 * Patrón Factory: construye [HistorialViewModel] con sus dependencias sin frameworks de DI.
 */
class HistorialViewModelFactory(
    private val consultarHistorialUseCase: ConsultarHistorialUseCase,
    private val obtenerUsuarioIdActual: () -> String? = { null },
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HistorialViewModel::class.java)) {
            return HistorialViewModel(
                consultarHistorialUseCase = consultarHistorialUseCase,
                obtenerUsuarioIdActual = obtenerUsuarioIdActual,
            ) as T
        }
        throw IllegalArgumentException("Clase ViewModel desconocida: ${modelClass.name}")
    }
}
