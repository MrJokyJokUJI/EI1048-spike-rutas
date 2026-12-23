package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.FaltanPrerrequisitosLugaresException
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Modo
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.Ruta
import es.uji.ei1048.rutas.domain.repository.CalculoRutaRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcularRutaUseCaseTest {

    private class FakeCalculoRutaRepository : CalculoRutaRepository {
        var llamadas = 0
        var ultimoOrigen: Punto? = null
        var ultimoDestino: Punto? = null
        var ultimoModo: Modo? = null

        override suspend fun calcularRuta(origen: Punto, destino: Punto, modo: Modo): Result<Ruta> {
            llamadas++
            ultimoOrigen = origen
            ultimoDestino = destino
            ultimoModo = modo
            return Result.success(
                Ruta(puntos = listOf(origen, destino), distanciaKm = 80.0, duracionMin = 60.0),
            )
        }
    }

    private val origen = LugarInteres(
        id = "1",
        usuarioId = "u1",
        nombre = "Castellón de la Plana",
        coordenadas = Punto(39.9864, -0.0499),
    )
    private val destino = LugarInteres(
        id = "2",
        usuarioId = "u1",
        nombre = "Valencia",
        coordenadas = Punto(39.4699, -0.3763),
    )

    @Test
    fun faltaDestino_devuelveErrorDePrerrequisitosSinConsultarRepositorio() = runBlocking {
        val repositorio = FakeCalculoRutaRepository()
        val useCase = CalcularRutaUseCase(repositorio)

        val resultado = useCase(origen, null, Modo.COCHE)

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is FaltanPrerrequisitosLugaresException)
        assertEquals(
            "Faltan prerrequisitos: el origen y el destino deben estar dados de alta.",
            resultado.exceptionOrNull()?.message,
        )
        assertEquals(0, repositorio.llamadas)
    }

    @Test
    fun faltaOrigen_devuelveErrorDePrerrequisitosSinConsultarRepositorio() = runBlocking {
        val repositorio = FakeCalculoRutaRepository()
        val useCase = CalcularRutaUseCase(repositorio)

        val resultado = useCase(null, destino, Modo.COCHE)

        assertTrue(resultado.exceptionOrNull() is FaltanPrerrequisitosLugaresException)
        assertEquals(0, repositorio.llamadas)
    }

    @Test
    fun lugaresPresentes_delegaCoordenadasYModoAlRepositorio() = runBlocking {
        val repositorio = FakeCalculoRutaRepository()
        val useCase = CalcularRutaUseCase(repositorio)

        val resultado = useCase(origen, destino, Modo.COCHE)

        assertTrue(resultado.isSuccess)
        assertEquals(1, repositorio.llamadas)
        assertEquals(origen.coordenadas, repositorio.ultimoOrigen)
        assertEquals(destino.coordenadas, repositorio.ultimoDestino)
        assertEquals(Modo.COCHE, repositorio.ultimoModo)
        assertEquals(80.0, resultado.getOrThrow().distanciaKm, 0.0)
        assertEquals(60.0, resultado.getOrThrow().duracionMin, 0.0)
    }
}
