package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.ConsumoVehiculoInvalidoException
import es.uji.ei1048.rutas.domain.model.NombreVehiculoInvalidoException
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
 * Tests unitarios de [ActualizarVehiculoUseCase] (HU14).
 *
 * Sin mocks: utiliza un fake manual de [VehiculosRepository] (ver ARQUITECTURA.md).
 */
class ActualizarVehiculoUseCaseTest {

    private class FakeVehiculosRepository : VehiculosRepository {
        val vehiculos = mutableMapOf<String, Vehiculo>()
        var llamadasActualizacion = 0
        var forzarError: Throwable? = null

        override suspend fun altaVehiculo(vehiculo: Vehiculo): Result<Vehiculo> {
            forzarError?.let { return Result.failure(it) }
            vehiculos[vehiculo.id] = vehiculo
            return Result.success(vehiculo)
        }

        override suspend fun consultarVehiculos(usuarioId: String): Result<List<Vehiculo>> {
            forzarError?.let { return Result.failure(it) }
            return Result.success(vehiculos.values.filter { it.usuarioId == usuarioId })
        }

        override suspend fun actualizarVehiculo(vehiculo: Vehiculo): Result<Vehiculo> {
            llamadasActualizacion++
            forzarError?.let { return Result.failure(it) }
            val existente = vehiculos[vehiculo.id]
            if (existente == null || existente.usuarioId != vehiculo.usuarioId) {
                return Result.failure(VehiculoNoEncontradoException())
            }
            vehiculos[vehiculo.id] = vehiculo
            return Result.success(vehiculo)
        }
    }

    private lateinit var repository: FakeVehiculosRepository
    private lateinit var useCase: ActualizarVehiculoUseCase

    private val vehiculoInicial = Vehiculo(
        id = "veh-1",
        usuarioId = "user-123",
        nombre = "Coche gasolina",
        tipoEnergia = TipoEnergia.COMBUSTIBLE,
        consumo = 5.8,
        precioCarburante = 1.65,
        kmRecorridos = 120.0,
        favorito = true,
    )

    @Before
    fun setUp() {
        repository = FakeVehiculosRepository().apply {
            vehiculos[vehiculoInicial.id] = vehiculoInicial
        }
        useCase = ActualizarVehiculoUseCase(repository)
    }

    @Test
    fun `actualizar consumo con datos validos persiste y devuelve vehiculo actualizado`() = runBlocking {
        val resultado = useCase(
            vehiculoInicial.copy(
                nombre = "  Coche gasolina  ",
                consumo = 6.0,
            ),
        )

        assertTrue(resultado.isSuccess)
        val actualizado = resultado.getOrThrow()
        assertEquals("veh-1", actualizado.id)
        assertEquals("Coche gasolina", actualizado.nombre)
        assertEquals(TipoEnergia.COMBUSTIBLE, actualizado.tipoEnergia)
        assertEquals(6.0, actualizado.consumo, 0.001)
        assertEquals(1.65, actualizado.precioCarburante!!, 0.001)
        assertEquals(120.0, actualizado.kmRecorridos, 0.001)
        assertTrue(actualizado.favorito)
        assertEquals(1, repository.llamadasActualizacion)
        assertEquals(6.0, repository.vehiculos["veh-1"]!!.consumo, 0.001)
    }

    @Test
    fun `actualizar con id vacio falla con VehiculoNoEncontradoException sin llamar al repositorio`() = runBlocking {
        val resultado = useCase(vehiculoInicial.copy(id = "   "))

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is VehiculoNoEncontradoException)
        assertEquals(0, repository.llamadasActualizacion)
    }

    @Test
    fun `actualizar con nombre vacio falla con NombreVehiculoInvalidoException sin llamar al repositorio`() = runBlocking {
        val resultado = useCase(vehiculoInicial.copy(nombre = "   "))

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is NombreVehiculoInvalidoException)
        assertEquals(0, repository.llamadasActualizacion)
    }

    @Test
    fun `actualizar con consumo menor o igual a cero falla con ConsumoVehiculoInvalidoException`() = runBlocking {
        val resultadoCero = useCase(vehiculoInicial.copy(consumo = 0.0))
        val resultadoNegativo = useCase(vehiculoInicial.copy(consumo = -2.5))
        val resultadoNaN = useCase(vehiculoInicial.copy(consumo = Double.NaN))

        assertTrue(resultadoCero.exceptionOrNull() is ConsumoVehiculoInvalidoException)
        assertTrue(resultadoNegativo.exceptionOrNull() is ConsumoVehiculoInvalidoException)
        assertTrue(resultadoNaN.exceptionOrNull() is ConsumoVehiculoInvalidoException)
        assertEquals(0, repository.llamadasActualizacion)
    }

    @Test
    fun `actualizar sin usuario autenticado falla con UsuarioNoAutenticadoException`() = runBlocking {
        val resultado = useCase(vehiculoInicial.copy(usuarioId = ""))

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
        assertEquals(0, repository.llamadasActualizacion)
    }

    @Test
    fun `error de servidor no disponible se propaga y no modifica el vehiculo existente`() = runBlocking {
        repository.forzarError = ServidorNoDisponibleException()

        val resultado = useCase(vehiculoInicial.copy(consumo = 6.0))

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ServidorNoDisponibleException)
        assertEquals(5.8, repository.vehiculos["veh-1"]!!.consumo, 0.001)
    }
}
