package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests unitarios de RegistrarPasoPorLugaresUseCase y DetectarPasoPorLugaresUseCase con un fake manual.
 */
class RegistrarPasoPorLugaresUseCaseTest {

    private class FakeLugaresRepository(var lugares: List<LugarInteres>) : LugaresRepository {
        var falloSimulado: Throwable? = null

        override suspend fun altaLugar(lugar: LugarInteres): Result<LugarInteres> =
            Result.success(lugar.also { lugares = lugares + it })

        override suspend fun consultarLugares(usuarioId: String): Result<List<LugarInteres>> =
            Result.success(lugares.filter { it.usuarioId == usuarioId })

        override suspend fun existePorNombre(usuarioId: String, nombre: String): Result<Boolean> =
            Result.success(lugares.any { it.nombre == nombre })

        override suspend fun sumarVisitas(lugarIds: List<String>): Result<Unit> {
            falloSimulado?.let { return Result.failure(it) }
            lugares = lugares.map { if (it.id in lugarIds) it.copy(visitas = it.visitas + 1) else it }
            return Result.success(Unit)
        }
    }

    private val alcala = LugarInteres("l1", "usuario-1", "Puerta de Alcalá", Punto(40.4200, -3.6887))
    private val castellon = LugarInteres("l2", "usuario-1", "Castellón", Punto(39.9864, -0.0499))
    private val repository = FakeLugaresRepository(listOf(alcala, castellon))
    private val registrarPaso = RegistrarPasoPorLugaresUseCase(repository)

    // Tramo recto de norte a sur que pasa a unos metros de la Puerta de Alcalá, lejos de sus dos extremos
    private val trayecto = listOf(Punto(40.4100, -3.6888), Punto(40.4300, -3.6888))

    private fun visitas() = repository.lugares.map { it.visitas }

    @Test
    fun `suma una visita solo al lugar por el que pasa`() = runBlocking {
        assertEquals(listOf(alcala), registrarPaso("usuario-1", trayecto).getOrThrow())
        assertEquals(listOf(1, 0), visitas())
    }

    @Test
    fun `cada ruta suma una visita mas`() = runBlocking {
        repeat(3) { registrarPaso("usuario-1", trayecto) }
        assertEquals(listOf(3, 0), visitas())
    }

    @Test
    fun `sin sesion devuelve error y no cuenta`() = runBlocking {
        assertTrue(registrarPaso("", trayecto).exceptionOrNull() is UsuarioNoAutenticadoException)
        assertEquals(listOf(0, 0), visitas())
    }

    @Test
    fun `fallo del servidor se propaga aunque no haya lugares en la ruta`() = runBlocking {
        repository.falloSimulado = ServidorNoDisponibleException()

        assertTrue(registrarPaso("usuario-1", emptyList()).exceptionOrNull() is ServidorNoDisponibleException)
    }

    @Test
    fun `el umbral de 50 metros decide si se ha pasado por el lugar`() {
        val detectar = DetectarPasoPorLugaresUseCase()
        // 0,0004 grados de latitud son unos 45 m; 0,0005 son unos 56 m
        fun rutaDesplazada(grados: Double) = listOf(Punto(40.4200 + grados, -3.70), Punto(40.4200 + grados, -3.68))

        assertEquals(listOf(alcala), detectar(rutaDesplazada(0.0004), listOf(alcala)))
        assertTrue(detectar(rutaDesplazada(0.0005), listOf(alcala)).isEmpty())
    }

    @Test
    fun `trayecto vacio o de un solo punto`() {
        val detectar = DetectarPasoPorLugaresUseCase()

        assertTrue(detectar(emptyList(), listOf(alcala)).isEmpty())
        assertEquals(listOf(alcala), detectar(listOf(alcala.coordenadas), listOf(alcala)))
    }
}
