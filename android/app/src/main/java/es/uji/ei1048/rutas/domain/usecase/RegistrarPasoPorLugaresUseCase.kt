package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.LugaresRepository

/**
 * Caso de uso: suma una visita a cada lugar de interés por el que pasa una ruta realizada (HU10).
 *
 * Devuelve los lugares por los que ha pasado. El total de cada uno se consulta en [LugarInteres.visitas].
 */
class RegistrarPasoPorLugaresUseCase(
    private val lugaresRepository: LugaresRepository,
    private val detectarPasoPorLugares: DetectarPasoPorLugaresUseCase = DetectarPasoPorLugaresUseCase(),
) {

    suspend operator fun invoke(usuarioId: String, trayecto: List<Punto>): Result<List<LugarInteres>> {
        if (usuarioId.isBlank()) return Result.failure(UsuarioNoAutenticadoException())

        val lugares = lugaresRepository.consultarLugares(usuarioId).getOrElse { return Result.failure(it) }
        val visitados = detectarPasoPorLugares(trayecto, lugares)
        // Se llama aunque no haya ninguno: si el servidor está caído, consultarLugares devuelve
        // los que tenga en memoria sin dar error y es esta llamada la que lo detecta.
        return lugaresRepository.sumarVisitas(visitados.map { it.id }).map { visitados }
    }
}
