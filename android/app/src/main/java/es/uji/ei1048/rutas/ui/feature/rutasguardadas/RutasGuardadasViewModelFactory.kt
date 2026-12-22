package es.uji.ei1048.rutas.ui.feature.rutasguardadas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import es.uji.ei1048.rutas.domain.usecase.ConsultarRutasGuardadasUseCase

/**
 * Patrón Factory: construye [RutasGuardadasViewModel] con sus dependencias
 * sin librerías externas de inyección (ver ARQUITECTURA.md regla 6).
 */
class RutasGuardadasViewModelFactory(
    private val consultarRutasGuardadasUseCase: ConsultarRutasGuardadasUseCase,
    private val obtenerUsuarioIdActual: () -> String? = { null },
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(RutasGuardadasViewModel::class.java)) {
            return RutasGuardadasViewModel(
                consultarRutasGuardadasUseCase = consultarRutasGuardadasUseCase,
                obtenerUsuarioIdActual = obtenerUsuarioIdActual,
            ) as T
        }
        throw IllegalArgumentException("Clase ViewModel desconocida: ${modelClass.name}")
    }
}
