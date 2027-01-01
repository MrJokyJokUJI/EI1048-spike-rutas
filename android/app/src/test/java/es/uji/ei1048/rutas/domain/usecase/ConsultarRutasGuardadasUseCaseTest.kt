package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de ConsultarRutasGuardadasUseCase con un fake manual en memoria (ARQUITECTURA.md).
 */
class ConsultarRutasGuardadasUseCaseTest {

    private class FakeRutasRepository : RutasRepository {
        val rutas = mutableListOf<RutaGuardada>()
        var falloSimulado: Throwable? = null

        override suspend fun guardarRuta(ruta: RutaGuardada): Result<RutaGuardada> {
            falloSimulado?.let { return Result.failure(it) }
            rutas.add(ruta)
            return Result.success(ruta)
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
    private lateinit var consultarRutasGuardadas: ConsultarRutasGuardadasUseCase

    private fun ruta(usuarioId: String, origen: String, destino: String) = RutaGuardada(
        usuarioId = usuarioId,
        origen = origen,
        destino = destino,
        modo = "COCHE",
        distanciaKm = 10.0,
        duracionMin = 12.0,
        trayecto = listOf(Punto(39.98, -0.04), Punto(39.47, -0.37)),
    )

    @Before
    fun setUp() {
        repository = FakeRutasRepository()
        consultarRutasGuardadas = ConsultarRutasGuardadasUseCase(repository)
    }

    @Test
    fun `devuelve solo las rutas del usuario`() = runBlocking {
        repository.rutas += ruta("usuario-1", "Castellón", "Valencia")
        repository.rutas += ruta("usuario-1", "Atocha", "Puerta de Alcalá")
        repository.rutas += ruta("usuario-2", "Benicàssim", "Oropesa")

        val resultado = consultarRutasGuardadas("usuario-1")

        assertEquals(listOf("Castellón - Valencia", "Atocha - Puerta de Alcalá"), resultado.getOrThrow().map { it.nombre })
    }

    @Test
    fun `sin rutas devuelve lista vacia`() = runBlocking {
        assertTrue(consultarRutasGuardadas("usuario-1").getOrThrow().isEmpty())
    }

    @Test
    fun `sin usuario devuelve UsuarioNoAutenticadoException`() = runBlocking {
        assertTrue(consultarRutasGuardadas("").exceptionOrNull() is UsuarioNoAutenticadoException)
    }

    @Test
    fun `fallo del servidor se propaga sin tocar las rutas`() = runBlocking {
        repository.rutas += ruta("usuario-1", "Castellón", "Valencia")
        repository.falloSimulado = ServidorNoDisponibleException()

        val resultado = consultarRutasGuardadas("usuario-1")

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals(1, repository.rutas.size)
    }
}
