package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaRealizada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.HistorialRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de ConsultarHistorialUseCase con un fake manual en memoria (HU24).
 */
class ConsultarHistorialUseCaseTest {

    private class FakeHistorialRepository : HistorialRepository {
        val rutas = mutableListOf<RutaRealizada>()
        var falloSimulado: Throwable? = null

        override suspend fun registrarRutaRealizada(ruta: RutaRealizada): Result<RutaRealizada> {
            rutas.add(ruta)
            return Result.success(ruta)
        }

        override suspend fun consultarHistorial(usuarioId: String): Result<List<RutaRealizada>> {
            falloSimulado?.let { return Result.failure(it) }
            return Result.success(rutas.filter { it.usuarioId == usuarioId })
        }
    }

    private lateinit var repository: FakeHistorialRepository
    private lateinit var consultarHistorial: ConsultarHistorialUseCase

    private fun ruta(usuarioId: String, origen: String, destino: String) = RutaRealizada(
        usuarioId = usuarioId,
        origen = origen,
        destino = destino,
        modo = "COCHE",
        distanciaKm = 10.0,
        duracionMin = 12.0,
        fecha = "2026-12-01T10:00:00Z",
        trayecto = listOf(Punto(39.98, -0.04), Punto(39.47, -0.37)),
    )

    @Before
    fun setUp() {
        repository = FakeHistorialRepository()
        consultarHistorial = ConsultarHistorialUseCase(repository)
    }

    @Test
    fun `devuelve solo el historial del usuario`() = runBlocking {
        repository.rutas += ruta("usuario-1", "Castellón", "Valencia")
        repository.rutas += ruta("usuario-1", "Atocha", "Puerta de Alcalá")
        repository.rutas += ruta("usuario-2", "Benicàssim", "Oropesa")

        val resultado = consultarHistorial("usuario-1")

        assertEquals(
            setOf("Castellón - Valencia", "Atocha - Puerta de Alcalá"),
            resultado.getOrThrow().map { it.nombre }.toSet(),
        )
    }

    @Test
    fun `sin rutas devuelve lista vacia`() = runBlocking {
        assertTrue(consultarHistorial("usuario-1").getOrThrow().isEmpty())
    }

    @Test
    fun `sin usuario devuelve UsuarioNoAutenticadoException`() = runBlocking {
        assertTrue(consultarHistorial("").exceptionOrNull() is UsuarioNoAutenticadoException)
    }

    @Test
    fun `fallo del servidor se propaga sin alterar los registros`() = runBlocking {
        repository.rutas += ruta("usuario-1", "Castellón", "Valencia")
        repository.falloSimulado = ServidorNoDisponibleException()

        val resultado = consultarHistorial("usuario-1")

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals(1, repository.rutas.size)
    }
}
