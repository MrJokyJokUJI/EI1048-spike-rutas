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
import org.junit.Test

class ConsultarPrecioCarburanteUseCaseTest {

    private class FakeVehiculosRepository(
        private val vehiculos: List<Vehiculo>,
        private val error: Throwable? = null,
    ) : VehiculosRepository {
        var vecesActualizado = 0

        override suspend fun altaVehiculo(vehiculo: Vehiculo): Result<Vehiculo> = Result.success(vehiculo)

        override suspend fun consultarVehiculos(usuarioId: String): Result<List<Vehiculo>> =
            error?.let { Result.failure(it) }
                ?: Result.success(vehiculos.filter { it.usuarioId == usuarioId })

        override suspend fun actualizarPrecioCarburante(
            usuarioId: String,
            vehiculoId: String,
            precio: Double,
        ): Result<Vehiculo> {
            vecesActualizado++
            return Result.failure(UnsupportedOperationException())
        }
    }

    private fun vehiculo(id: String, usuarioId: String = "u1", precio: Double? = 1.65) = Vehiculo(
        id = id,
        usuarioId = usuarioId,
        nombre = "SEAT Ibiza",
        tipoEnergia = TipoEnergia.COMBUSTIBLE,
        consumo = 5.8,
        precioCarburante = precio,
    )

    @Test
    fun `devuelve el ultimo precio guardado sin modificar nada`() = runBlocking {
        val repo = FakeVehiculosRepository(listOf(vehiculo("v1", precio = 1.65)))
        val resultado = ConsultarPrecioCarburanteUseCase(repo)("u1", "v1")

        assertTrue(resultado.isSuccess)
        assertEquals(1.65, resultado.getOrThrow(), 0.0001)
        assertEquals(0, repo.vecesActualizado)
    }

    @Test
    fun `vehiculo inexistente o de otro usuario devuelve VehiculoNoEncontradoException`() = runBlocking {
        val repo = FakeVehiculosRepository(listOf(vehiculo("v1", usuarioId = "otro")))
        val resultado = ConsultarPrecioCarburanteUseCase(repo)("u1", "v1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is VehiculoNoEncontradoException)
    }

    @Test
    fun `sin precio guardado devuelve fallo`() = runBlocking {
        val repo = FakeVehiculosRepository(listOf(vehiculo("v1", precio = null)))
        val resultado = ConsultarPrecioCarburanteUseCase(repo)("u1", "v1")

        assertTrue(resultado.isFailure)
    }

    @Test
    fun `usuario en blanco devuelve UsuarioNoAutenticadoException`() = runBlocking {
        val resultado = ConsultarPrecioCarburanteUseCase(FakeVehiculosRepository(emptyList()))(" ", "v1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
    }

    @Test
    fun `propaga error de servidor del repositorio`() = runBlocking {
        val repo = FakeVehiculosRepository(emptyList(), error = ServidorNoDisponibleException())
        val resultado = ConsultarPrecioCarburanteUseCase(repo)("u1", "v1")

        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
    }
}
