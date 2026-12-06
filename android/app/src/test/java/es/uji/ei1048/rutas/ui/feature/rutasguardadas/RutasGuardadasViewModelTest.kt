package es.uji.ei1048.rutas.ui.feature.rutasguardadas

import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import es.uji.ei1048.rutas.domain.usecase.ConsultarRutasGuardadasUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RutasGuardadasViewModelTest {

    private class FakeRutasRepository : RutasRepository {
        val rutas = mutableListOf<RutaGuardada>()
        var falloSimulado: Throwable? = null

        override suspend fun guardarRuta(ruta: RutaGuardada): Result<RutaGuardada> =
            Result.success(ruta.also { rutas.add(it) })

        override suspend fun consultarRutasGuardadas(usuarioId: String): Result<List<RutaGuardada>> {
            falloSimulado?.let { return Result.failure(it) }
            return Result.success(rutas.filter { it.usuarioId == usuarioId })
        }
    }

    private lateinit var repository: FakeRutasRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository = FakeRutasRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(usuarioId: String?) = RutasGuardadasViewModel(
        consultarRutasGuardadasUseCase = ConsultarRutasGuardadasUseCase(repository),
        obtenerUsuarioIdActual = { usuarioId },
    )

    @Test
    fun `Cargar muestra las rutas guardadas del usuario`() {
        repository.rutas += RutaGuardada(
            usuarioId = "usuario-1", origen = "Castellón", destino = "Valencia", modo = "COCHE",
            distanciaKm = 74.0, duracionMin = 55.0, trayecto = listOf(Punto(39.98, -0.04), Punto(39.47, -0.37)),
        )
        val vm = viewModel("usuario-1")

        vm.onEvent(RutasGuardadasEvent.Cargar)

        val state = vm.state.value
        assertFalse(state.isLoading)
        assertNull(state.error)
        assertEquals(listOf("Castellón - Valencia"), state.rutas.map { it.nombre })
    }

    @Test
    fun `Cargar sin sesion muestra error`() {
        val vm = viewModel(null)

        vm.onEvent(RutasGuardadasEvent.Cargar)

        assertEquals("Debe iniciar sesión para consultar sus rutas guardadas.", vm.state.value.error)
    }

    @Test
    fun `Cargar con servidor caido muestra el error`() {
        repository.falloSimulado = ServidorNoDisponibleException()
        val vm = viewModel("usuario-1")

        vm.onEvent(RutasGuardadasEvent.Cargar)

        assertEquals("Servidor no disponible", vm.state.value.error)
        assertFalse(vm.state.value.isLoading)
    }
}
