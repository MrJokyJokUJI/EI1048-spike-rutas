package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.TrayectoInvalidoException
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de GuardarRutaUseCase con un fake manual en memoria (ARQUITECTURA.md).
 */
class GuardarRutaUseCaseTest {

    private class FakeRutasRepository : RutasRepository {
        val rutas = mutableListOf<RutaGuardada>()
        var falloSimulado: Throwable? = null

        override suspend fun guardarRuta(ruta: RutaGuardada): Result<RutaGuardada> {
            falloSimulado?.let { return Result.failure(it) }
            val guardada = ruta.copy(id = "ruta-${rutas.size + 1}")
            rutas.add(guardada)
            return Result.success(guardada)
        }

        override suspend fun consultarRutasGuardadas(usuarioId: String): Result<List<RutaGuardada>> {
            falloSimulado?.let { return Result.failure(it) }
            return Result.success(rutas.filter { it.usuarioId == usuarioId })
        }

        override suspend fun eliminarRutaGuardada(usuarioId: String, rutaId: String): Result<Unit> {
            falloSimulado?.let { return Result.failure(it) }
            rutas.removeIf { it.usuarioId == usuarioId && it.id == rutaId }
            return Result.success(Unit)
        }
    }

    private lateinit var repository: FakeRutasRepository
    private lateinit var guardarRuta: GuardarRutaUseCase

    private val rutaValida = RutaGuardada(
        usuarioId = "usuario-1",
        origen = "Castellón de la Plana",
        destino = "Valencia",
        modo = "COCHE",
        distanciaKm = 74.0,
        duracionMin = 55.0,
        trayecto = listOf(Punto(39.9864, -0.0499), Punto(39.4699, -0.3763)),
    )

    @Before
    fun setUp() {
        repository = FakeRutasRepository()
        guardarRuta = GuardarRutaUseCase(repository)
    }

    @Test
    fun `ruta valida se guarda en el repositorio`() = runBlocking {
        val resultado = guardarRuta(rutaValida)

        assertTrue(resultado.isSuccess)
        assertEquals("ruta-1", resultado.getOrThrow().id)
        assertEquals(1, repository.rutas.size)
    }

    @Test
    fun `ruta sin trayecto devuelve TrayectoInvalidoException y no guarda`() = runBlocking {
        val resultado = guardarRuta(rutaValida.copy(trayecto = emptyList()))

        assertTrue(resultado.exceptionOrNull() is TrayectoInvalidoException)
        assertTrue(repository.rutas.isEmpty())
    }

    @Test
    fun `ruta con coordenadas fuera de rango devuelve TrayectoInvalidoException`() = runBlocking {
        val resultado = guardarRuta(rutaValida.copy(trayecto = listOf(Punto(39.98, -0.04), Punto(200.0, 0.0))))

        assertTrue(resultado.exceptionOrNull() is TrayectoInvalidoException)
        assertTrue(repository.rutas.isEmpty())
    }

    @Test
    fun `sin usuario devuelve UsuarioNoAutenticadoException`() = runBlocking {
        val resultado = guardarRuta(rutaValida.copy(usuarioId = ""))

        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
        assertTrue(repository.rutas.isEmpty())
    }

    @Test
    fun `fallo del servidor se propaga`() = runBlocking {
        repository.falloSimulado = ServidorNoDisponibleException()

        val resultado = guardarRuta(rutaValida)

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }
}
