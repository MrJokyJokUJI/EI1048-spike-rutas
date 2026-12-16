package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios de EliminarVehiculoUseCase con un fake manual en memoria (ARQUITECTURA.md).
 */
class EliminarVehiculoUseCaseTest {

    private class FakeVehiculosRepository : VehiculosRepository {
        val vehiculos = mutableListOf<Vehiculo>()
        var falloSimulado: Throwable? = null

        override suspend fun altaVehiculo(vehiculo: Vehiculo): Result<Vehiculo> =
            Result.success(vehiculo.also { vehiculos.add(it) })

        override suspend fun consultarVehiculos(usuarioId: String): Result<List<Vehiculo>> =
            Result.success(vehiculos.filter { it.usuarioId == usuarioId })

        override suspend fun eliminarVehiculo(usuarioId: String, vehiculoId: String): Result<Unit> {
            falloSimulado?.let { return Result.failure(it) }
            val eliminado = vehiculos.removeAll { it.id == vehiculoId && it.usuarioId == usuarioId }
            return if (eliminado) Result.success(Unit) else Result.failure(VehiculoNoEncontradoException())
        }
    }

    private lateinit var repository: FakeVehiculosRepository
    private lateinit var eliminarVehiculo: EliminarVehiculoUseCase

    private val seatIbiza = Vehiculo("v1", "usuario-1", "SEAT Ibiza 2020", TipoEnergia.COMBUSTIBLE, 5.8)
    private val tesla = Vehiculo("v2", "usuario-1", "Tesla Model 3", TipoEnergia.ELECTRICO, 14.8)

    @Before
    fun setUp() {
        repository = FakeVehiculosRepository()
        repository.vehiculos += listOf(seatIbiza, tesla)
        eliminarVehiculo = EliminarVehiculoUseCase(repository)
    }

    @Test
    fun `elimina solo el vehiculo indicado`() = runBlocking {
        assertTrue(eliminarVehiculo("usuario-1", "v1").isSuccess)
        assertEquals(listOf(tesla), repository.vehiculos)
    }

    @Test
    fun `sin sesion devuelve UsuarioNoAutenticadoException`() = runBlocking {
        assertTrue(eliminarVehiculo("", "v1").exceptionOrNull() is UsuarioNoAutenticadoException)
        assertEquals(2, repository.vehiculos.size)
    }

    @Test
    fun `sin vehiculo indicado devuelve VehiculoNoEncontradoException`() = runBlocking {
        assertTrue(eliminarVehiculo("usuario-1", " ").exceptionOrNull() is VehiculoNoEncontradoException)
        assertEquals(2, repository.vehiculos.size)
    }

    @Test
    fun `no elimina el vehiculo de otro usuario`() = runBlocking {
        assertTrue(eliminarVehiculo("usuario-2", "v1").exceptionOrNull() is VehiculoNoEncontradoException)
        assertEquals(2, repository.vehiculos.size)
    }

    @Test
    fun `fallo del servidor se propaga y no elimina nada`() = runBlocking {
        repository.falloSimulado = ServidorNoDisponibleException()

        assertTrue(eliminarVehiculo("usuario-1", "v1").exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals(2, repository.vehiculos.size)
    }
}
