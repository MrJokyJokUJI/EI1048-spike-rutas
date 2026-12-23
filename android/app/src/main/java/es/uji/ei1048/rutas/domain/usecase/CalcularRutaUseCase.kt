package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.FaltanPrerrequisitosLugaresException
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Modo
import es.uji.ei1048.rutas.domain.model.Ruta
import es.uji.ei1048.rutas.domain.repository.CalculoRutaRepository

/**
 * Caso de uso: cálculo de ruta entre dos lugares de interés (HU17).
 *
 * El llamador resuelve los lugares; si falta alguno (null), se considera
 * prerrequisito incumplido y no se consulta al servicio externo.
 */
class CalcularRutaUseCase(
    private val calculoRutaRepository: CalculoRutaRepository,
) {
    suspend operator fun invoke(
        origen: LugarInteres?,
        destino: LugarInteres?,
        modo: Modo,
    ): Result<Ruta> {
        if (origen == null || destino == null) {
            return Result.failure(FaltanPrerrequisitosLugaresException())
        }
        return calculoRutaRepository.calcularRuta(
            origen = origen.coordenadas,
            destino = destino.coordenadas,
            modo = modo,
        )
    }
}
