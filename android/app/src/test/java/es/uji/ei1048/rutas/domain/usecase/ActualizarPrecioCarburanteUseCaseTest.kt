package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.PrecioCarburanteRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActualizarPrecioCarburanteUseCaseTest {

    private class FakeVehiculosRepository(
        inicial: List<Vehiculo>,
    ) : VehiculosRepository {
        val vehiculos = inicial.toMutableList()

        override suspend fun altaVehiculo(vehiculo: Vehiculo): Result<Vehiculo> {
            vehiculos.add(vehiculo)
            return Result.success(vehiculo)
        }

        override suspend fun consultarVehiculos(usuarioId: String): Result<List<Vehiculo>> =
            Result.success(vehiculos.filter { it.usuarioId == usuarioId })

        override suspend fun actualizarPrecioCarburante(
            usuarioId: String,
            vehiculoId: String,
            precio: Double,
        ): Result<Vehiculo> {
            val idx = vehiculos.indexOfFirst { it.id == vehiculoId && it.usuarioId == usuarioId }
            if (idx < 0) return Result.failure(VehiculoNoEncontradoException())
            val actualizado = vehiculos[idx].copy(precioCarburante = precio)
            vehiculos[idx] = actualizado
            return Result.success(actualizado)
        }
    }

    private class FakePrecioCarburanteRepository(
        private val resultado: Result<Double>,
    ) : PrecioCarburanteRepository {
        val tiposSolicitados = mutableListOf<TipoEnergia>()

        override suspend fun obtenerPrecio(tipoEnergia: TipoEnergia): Result<Double> {
            tiposSolicitados.add(tipoEnergia)
            return resultado
        }
    }

    private fun vehiculo(
        id: String = "v1",
        usuarioId: String = "u1",
        tipoEnergia: TipoEnergia = TipoEnergia.COMBUSTIBLE,
        precio: Double? = 1.60,
    ) = Vehiculo(
        id = id,
        usuarioId = usuarioId,
        nombre = "SEAT Ibiza",
        tipoEnergia = tipoEnergia,
        consumo = 5.8,
        precioCarburante = precio,
    )

    @Test
    fun `obtiene precio de la API para el tipo de energia y lo persiste`() = runBlocking {
        val vehRepo = FakeVehiculosRepository(listOf(vehiculo(tipoEnergia = TipoEnergia.ELECTRICO)))
        val precioRepo = FakePrecioCarburanteRepository(Result.success(0.21))
        val useCase = ActualizarPrecioCarburanteUseCase(vehRepo, precioRepo)

        val resultado = useCase("u1", "v1")

        assertTrue(resultado.isSuccess)
        assertEquals(0.21, resultado.getOrThrow(), 0.0001)
        assertEquals(listOf(TipoEnergia.ELECTRICO), precioRepo.tiposSolicitados)
        assertEquals(0.21, vehRepo.vehiculos.single().precioCarburante!!, 0.0001)
    }

    @Test
    fun `si la API externa falla conserva el ultimo precio guardado`() = runBlocking {
        val vehRepo = FakeVehiculosRepository(listOf(vehiculo(precio = 1.65)))
        val precioRepo = FakePrecioCarburanteRepository(Result.failure(ServidorNoDisponibleException()))
        val useCase = ActualizarPrecioCarburanteUseCase(vehRepo, precioRepo)

        val resultado = useCase("u1", "v1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals(1.65, vehRepo.vehiculos.single().precioCarburante!!, 0.0001)
    }

    @Test
    fun `si el vehiculo no existe no llama a la API externa`() = runBlocking {
        val vehRepo = FakeVehiculosRepository(emptyList())
        val precioRepo = FakePrecioCarburanteRepository(Result.success(1.70))
        val useCase = ActualizarPrecioCarburanteUseCase(vehRepo, precioRepo)

        val resultado = useCase("u1", "inexistente")

        assertTrue(resultado.exceptionOrNull() is VehiculoNoEncontradoException)
        assertTrue(precioRepo.tiposSolicitados.isEmpty())
        assertTrue(vehRepo.vehiculos.isEmpty())
    }

    @Test
    fun `precio invalido de la API no se persiste`() = runBlocking {
        val vehRepo = FakeVehiculosRepository(listOf(vehiculo(precio = null)))
        val precioRepo = FakePrecioCarburanteRepository(Result.success(-1.0))
        val useCase = ActualizarPrecioCarburanteUseCase(vehRepo, precioRepo)

        val resultado = useCase("u1", "v1")

        assertTrue(resultado.isFailure)
        assertNull(vehRepo.vehiculos.single().precioCarburante)
    }

    @Test
    fun `usuario en blanco devuelve UsuarioNoAutenticadoException`() = runBlocking {
        val useCase = ActualizarPrecioCarburanteUseCase(
            FakeVehiculosRepository(emptyList()),
            FakePrecioCarburanteRepository(Result.success(1.7)),
        )

        val resultado = useCase("", "v1")
        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
    }
}
