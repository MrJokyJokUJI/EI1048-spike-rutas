package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de [ConsultarVehiculosUseCase] con un fake manual en memoria (ARQUITECTURA.md).
 */
class ConsultarVehiculosUseCaseTest {

    private class FakeVehiculosRepository : VehiculosRepository {
        val vehiculos = mutableListOf<Vehiculo>()
        var falloSimulado: Throwable? = null

        override suspend fun altaVehiculo(vehiculo: Vehiculo): Result<Vehiculo> {
            falloSimulado?.let { return Result.failure(it) }
            vehiculos.add(vehiculo)
            return Result.success(vehiculo)
        }

        override suspend fun consultarVehiculos(usuarioId: String): Result<List<Vehiculo>> {
            falloSimulado?.let { return Result.failure(it) }
            return Result.success(vehiculos.filter { it.usuarioId == usuarioId })
        }
    }

    private lateinit var repository: FakeVehiculosRepository
    private lateinit var consultarVehiculos: ConsultarVehiculosUseCase

    @Before
    fun setUp() {
        repository = FakeVehiculosRepository()
        consultarVehiculos = ConsultarVehiculosUseCase(repository)
    }

    @Test
    fun `devuelve solo los vehiculos del usuario autenticado`() = runBlocking {
        repository.vehiculos += Vehiculo("v1", "u1", "Seat León", TipoEnergia.COMBUSTIBLE, 6.2)
        repository.vehiculos += Vehiculo("v2", "u1", "Tesla Model 3", TipoEnergia.ELECTRICO, 14.8)
        repository.vehiculos += Vehiculo("v3", "u2", "Ford Fiesta", TipoEnergia.COMBUSTIBLE, 5.5)

        val resultado = consultarVehiculos("u1")

        assertTrue(resultado.isSuccess)
        assertEquals(listOf("Seat León", "Tesla Model 3"), resultado.getOrThrow().map { it.nombre })
    }

    @Test
    fun `sin vehiculos devuelve lista vacia`() = runBlocking {
        val resultado = consultarVehiculos("u1")

        assertTrue(resultado.isSuccess)
        assertTrue(resultado.getOrThrow().isEmpty())
    }

    @Test
    fun `sin usuario autenticado devuelve UsuarioNoAutenticadoException`() = runBlocking {
        val resultado = consultarVehiculos("   ")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
    }

    @Test
    fun `fallo del servidor se propaga sin alterar datos`() = runBlocking {
        repository.vehiculos += Vehiculo("v1", "u1", "Seat León", TipoEnergia.COMBUSTIBLE, 6.2)
        repository.falloSimulado = ServidorNoDisponibleException()

        val resultado = consultarVehiculos("u1")

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals(1, repository.vehiculos.size)
    }
}
