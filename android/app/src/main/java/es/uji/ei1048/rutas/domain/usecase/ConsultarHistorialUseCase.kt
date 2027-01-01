package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.RutaRealizada
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.HistorialRepository

/**
 * Caso de uso para consultar el historial de rutas realizadas del usuario (HU24).
 *
 * Código Kotlin puro: solo depende del puerto [HistorialRepository] y del modelo de dominio.
 */
class ConsultarHistorialUseCase(
    private val historialRepository: HistorialRepository,
) {
    /**
     * Devuelve el historial de rutas realizadas de [usuarioId].
     *
     * @return [Result.success] con la lista de rutas (vacía si no hay registros), o [Result.failure]
     * con [UsuarioNoAutenticadoException] si [usuarioId] está vacío o `ServidorNoDisponibleException`.
     */
    suspend operator fun invoke(usuarioId: String): Result<List<RutaRealizada>> {
        if (usuarioId.isBlank()) {
            return Result.failure(UsuarioNoAutenticadoException())
        }
        return historialRepository.consultarHistorial(usuarioId)
    }
}
