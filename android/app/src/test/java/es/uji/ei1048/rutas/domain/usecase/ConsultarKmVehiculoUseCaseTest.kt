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

class ConsultarKmVehiculoUseCaseTest {

    private class FakeVehiculosRepository(
        private val respuesta: Result<List<Vehiculo>>,
    ) : VehiculosRepository {
        var ultimoUsuarioConsultado: String? = null

        override suspend fun altaVehiculo(vehiculo: Vehiculo): Result<Vehiculo> =
            error("No usado en estos tests")

        override suspend fun consultarVehiculos(usuarioId: String): Result<List<Vehiculo>> {
            ultimoUsuarioConsultado = usuarioId
            return respuesta
        }
    }

    private val ibiza = Vehiculo(
        id = "v-1",
        usuarioId = "user-1",
        nombre = "SEAT Ibiza 2020",
        tipoEnergia = TipoEnergia.COMBUSTIBLE,
        consumo = 5.8,
        kmRecorridos = 125.4,
    )

    @Test
    fun `devuelve los km recorridos cuando el vehiculo existe`() = runBlocking {
        val repo = FakeVehiculosRepository(Result.success(listOf(ibiza)))
        val useCase = ConsultarKmVehiculoUseCase(repo)

        val resultado = useCase("user-1", "v-1")

        assertTrue(resultado.isSuccess)
        assertEquals(125.4, resultado.getOrThrow(), 0.001)
        assertEquals("user-1", repo.ultimoUsuarioConsultado)
    }

    @Test
    fun `devuelve VehiculoNoEncontradoException cuando el vehiculo no existe`() = runBlocking {
        val repo = FakeVehiculosRepository(Result.success(listOf(ibiza)))
        val useCase = ConsultarKmVehiculoUseCase(repo)

        val resultado = useCase("user-1", "inexistente")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is VehiculoNoEncontradoException)
    }

    @Test
    fun `devuelve VehiculoNoEncontradoException cuando vehiculoId esta vacio`() = runBlocking {
        val repo = FakeVehiculosRepository(Result.success(listOf(ibiza)))
        val useCase = ConsultarKmVehiculoUseCase(repo)

        val resultado = useCase("user-1", "  ")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is VehiculoNoEncontradoException)
    }

    @Test
    fun `devuelve UsuarioNoAutenticadoException cuando usuarioId esta vacio`() = runBlocking {
        val repo = FakeVehiculosRepository(Result.success(listOf(ibiza)))
        val useCase = ConsultarKmVehiculoUseCase(repo)

        val resultado = useCase("", "v-1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
    }

    @Test
    fun `propaga ServidorNoDisponibleException si falla el repositorio`() = runBlocking {
        val repo = FakeVehiculosRepository(Result.failure(ServidorNoDisponibleException()))
        val useCase = ConsultarKmVehiculoUseCase(repo)

        val resultado = useCase("user-1", "v-1")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals("Servidor no disponible", resultado.exceptionOrNull()?.message)
    }
}
