package es.uji.ei1048.rutas.ui.feature.lugares

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import es.uji.ei1048.rutas.domain.usecase.AltaLugarPorCoordenadasUseCase

/**
 * Patrón Factory: construye [LugaresViewModel] con sus casos de uso sin Hilt/Koin
 * (ver ARQUITECTURA.md, regla 6).
 */
class LugaresViewModelFactory(
    private val altaLugarPorCoordenadasUseCase: AltaLugarPorCoordenadasUseCase,
    private val obtenerUsuarioIdActual: () -> String? = { "demo-user-id" },
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LugaresViewModel::class.java)) {
            return LugaresViewModel(
                altaLugarPorCoordenadasUseCase = altaLugarPorCoordenadasUseCase,
                obtenerUsuarioIdActual = obtenerUsuarioIdActual,
            ) as T
        }
        throw IllegalArgumentException("Clase ViewModel desconocida: ${modelClass.name}")
    }
}
