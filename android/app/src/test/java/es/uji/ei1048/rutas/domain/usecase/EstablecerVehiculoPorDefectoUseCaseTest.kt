package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.Preferencias
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoInvalidoException
import es.uji.ei1048.rutas.domain.repository.PreferenciasRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/**
 * Tests unitarios de [EstablecerVehiculoPorDefectoUseCase] (HU26) con fakes en memoria.
 */
class EstablecerVehiculoPorDefectoUseCaseTest {

    private class FakeVehiculosRepository : VehiculosRepository {
        val vehiculos = mutableListOf<Vehiculo>()
        var falloConsulta: Throwable? = null

        override suspend fun altaVehiculo(vehiculo: Vehiculo): Result<Vehiculo> {
            vehiculos.add(vehiculo)
            return Result.success(vehiculo)
        }

        override suspend fun consultarVehiculos(usuarioId: String): Result<List<Vehiculo>> {
            falloConsulta?.let { return Result.failure(it) }
            return Result.success(vehiculos.filter { it.usuarioId == usuarioId })
        }
    }

    private class FakePreferenciasRepository : PreferenciasRepository {
        private val mapa = mutableMapOf<String, Preferencias>()
        var llamadasGuardar: Int = 0

        override suspend fun obtenerPreferencias(usuarioId: String): Result<Preferencias> =
            Result.success(mapa[usuarioId] ?: Preferencias())

        override suspend fun establecerVehiculoPorDefecto(
            usuarioId: String,
            vehiculoId: String,
        ): Result<Unit> {
            llamadasGuardar++
            val actuales = mapa[usuarioId] ?: Preferencias()
            mapa[usuarioId] = actuales.copy(vehiculoPorDefectoId = vehiculoId)
            return Result.success(Unit)
        }
    }

    private lateinit var vehiculosRepository: FakeVehiculosRepository
    private lateinit var preferenciasRepository: FakePreferenciasRepository
    private lateinit var useCase: EstablecerVehiculoPorDefectoUseCase

    private val usuarioId = "user-1"
    private val cocheElectrico = Vehiculo(
        id = "v-electrico",
        usuarioId = usuarioId,
        nombre = "Coche eléctrico",
        tipoEnergia = TipoEnergia.ELECTRICO,
        consumo = 15.0,
    )
    private val cocheCombustion = Vehiculo(
        id = "v-combustion",
        usuarioId = usuarioId,
        nombre = "SEAT Ibiza",
        tipoEnergia = TipoEnergia.COMBUSTIBLE,
        consumo = 5.5,
    )

    @Before
    fun setUp() {
        vehiculosRepository = FakeVehiculosRepository()
        preferenciasRepository = FakePreferenciasRepository()
        useCase = EstablecerVehiculoPorDefectoUseCase(
            preferenciasRepository = preferenciasRepository,
            vehiculosRepository = vehiculosRepository,
        )
    }

    @Test
    fun `vehiculo registrado se guarda como vehiculo por defecto`() = runBlocking {
        vehiculosRepository.vehiculos.add(cocheElectrico)

        val resultado = useCase(usuarioId = usuarioId, vehiculoId = cocheElectrico.id)

        assertTrue(resultado.isSuccess)
        val prefs = preferenciasRepository.obtenerPreferencias(usuarioId).getOrThrow()
        assertEquals(cocheElectrico.id, prefs.vehiculoPorDefectoId)
    }

    @Test
    fun `puede cambiar el vehiculo por defecto a otro vehiculo registrado`() = runBlocking {
        vehiculosRepository.vehiculos.addAll(listOf(cocheElectrico, cocheCombustion))
        useCase(usuarioId = usuarioId, vehiculoId = cocheElectrico.id).getOrThrow()

        val resultado = useCase(usuarioId = usuarioId, vehiculoId = cocheCombustion.id)

        assertTrue(resultado.isSuccess)
        assertEquals(
            cocheCombustion.id,
            preferenciasRepository.obtenerPreferencias(usuarioId).getOrThrow().vehiculoPorDefectoId,
        )
    }

    @Test
    fun `vehiculo no registrado devuelve VehiculoInvalidoException y no altera preferencia previa`() = runBlocking {
        vehiculosRepository.vehiculos.add(cocheElectrico)
        useCase(usuarioId = usuarioId, vehiculoId = cocheElectrico.id).getOrThrow()

        val resultado = useCase(usuarioId = usuarioId, vehiculoId = "VehículoInexistente")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is VehiculoInvalidoException)
        assertEquals(
            cocheElectrico.id,
            preferenciasRepository.obtenerPreferencias(usuarioId).getOrThrow().vehiculoPorDefectoId,
        )
        assertEquals(1, preferenciasRepository.llamadasGuardar)
    }

    @Test
    fun `vehiculo de otro usuario devuelve VehiculoInvalidoException`() = runBlocking {
        vehiculosRepository.vehiculos.add(cocheElectrico.copy(usuarioId = "otro-usuario"))

        val resultado = useCase(usuarioId = usuarioId, vehiculoId = cocheElectrico.id)

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is VehiculoInvalidoException)
        assertNull(preferenciasRepository.obtenerPreferencias(usuarioId).getOrThrow().vehiculoPorDefectoId)
    }

    @Test
    fun `usuario no autenticado devuelve UsuarioNoAutenticadoException sin guardar`() = runBlocking {
        val resultado = useCase(usuarioId = "  ", vehiculoId = cocheElectrico.id)

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
        assertEquals(0, preferenciasRepository.llamadasGuardar)
    }

    @Test
    fun `vehiculoId vacio devuelve VehiculoInvalidoException sin guardar`() = runBlocking {
        val resultado = useCase(usuarioId = usuarioId, vehiculoId = "")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is VehiculoInvalidoException)
        assertEquals(0, preferenciasRepository.llamadasGuardar)
    }

    @Test
    fun `propaga error al consultar vehiculos sin modificar preferencias`() = runBlocking {
        vehiculosRepository.falloConsulta = IOException("Sin conexión")

        val resultado = useCase(usuarioId = usuarioId, vehiculoId = cocheElectrico.id)

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is IOException)
        assertEquals(0, preferenciasRepository.llamadasGuardar)
    }
}
