package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.RutaNoEncontradaException
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de EliminarRutaGuardadaUseCase con un fake manual en memoria (HU23).
 */
class EliminarRutaGuardadaUseCaseTest {

    private class FakeRutasRepository : RutasRepository {
        val rutas = mutableListOf<RutaGuardada>()
        var falloSimulado: Throwable? = null

        override suspend fun guardarRuta(ruta: RutaGuardada): Result<RutaGuardada> {
            rutas.add(ruta)
            return Result.success(ruta)
        }

        override suspend fun consultarRutasGuardadas(usuarioId: String): Result<List<RutaGuardada>> =
            Result.success(rutas.filter { it.usuarioId == usuarioId })

        override suspend fun eliminarRutaGuardada(usuarioId: String, rutaId: String): Result<Unit> {
            falloSimulado?.let { return Result.failure(it) }
            val eliminada = rutas.removeIf { it.usuarioId == usuarioId && it.id == rutaId }
            return if (eliminada) Result.success(Unit) else Result.failure(RutaNoEncontradaException())
        }
    }

    private lateinit var repository: FakeRutasRepository
    private lateinit var eliminarRutaGuardada: EliminarRutaGuardadaUseCase

    @Before
    fun setUp() {
        repository = FakeRutasRepository()
        eliminarRutaGuardada = EliminarRutaGuardadaUseCase(repository)
        repository.rutas += RutaGuardada(
            id = "ruta-1",
            usuarioId = "usuario-1",
            origen = "Castellón",
            destino = "Valencia",
            modo = "COCHE",
            distanciaKm = 74.0,
            duracionMin = 55.0,
            trayecto = listOf(Punto(39.9864, -0.0499), Punto(39.4699, -0.3763)),
        )
    }

    @Test
    fun `elimina la ruta cuando existe y pertenece al usuario`() = runBlocking {
        val resultado = eliminarRutaGuardada("usuario-1", "ruta-1")

        assertTrue(resultado.isSuccess)
        assertTrue(repository.rutas.isEmpty())
    }

    @Test
    fun `devuelve RutaNoEncontradaException cuando la ruta no existe`() = runBlocking {
        val resultado = eliminarRutaGuardada("usuario-1", "no-existe")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is RutaNoEncontradaException)
        assertEquals(1, repository.rutas.size)
    }

    @Test
    fun `devuelve RutaNoEncontradaException cuando rutaId esta vacio`() = runBlocking {
        val resultado = eliminarRutaGuardada("usuario-1", " ")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is RutaNoEncontradaException)
        assertEquals(1, repository.rutas.size)
    }

    @Test
    fun `devuelve UsuarioNoAutenticadoException cuando usuarioId esta vacio`() = runBlocking {
        val resultado = eliminarRutaGuardada("", "ruta-1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
        assertEquals(1, repository.rutas.size)
    }

    @Test
    fun `propaga ServidorNoDisponibleException sin eliminar la ruta`() = runBlocking {
        repository.falloSimulado = ServidorNoDisponibleException()

        val resultado = eliminarRutaGuardada("usuario-1", "ruta-1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals(1, repository.rutas.size)
    }
}
