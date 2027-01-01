package es.uji.ei1048.rutas.ui.feature.historial

import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaRealizada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.repository.HistorialRepository
import es.uji.ei1048.rutas.domain.usecase.ConsultarHistorialUseCase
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
class HistorialViewModelTest {

    private class FakeHistorialRepository : HistorialRepository {
        val rutas = mutableListOf<RutaRealizada>()
        var falloSimulado: Throwable? = null

        override suspend fun registrarRutaRealizada(ruta: RutaRealizada): Result<RutaRealizada> =
            Result.success(ruta.also { rutas.add(it) })

        override suspend fun consultarHistorial(usuarioId: String): Result<List<RutaRealizada>> {
            falloSimulado?.let { return Result.failure(it) }
            return Result.success(rutas.filter { it.usuarioId == usuarioId })
        }
    }

    private lateinit var repository: FakeHistorialRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        repository = FakeHistorialRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(usuarioId: String?) = HistorialViewModel(
        consultarHistorialUseCase = ConsultarHistorialUseCase(repository),
        obtenerUsuarioIdActual = { usuarioId },
    )

    @Test
    fun `Cargar muestra las rutas realizadas del usuario`() {
        repository.rutas += RutaRealizada(
            usuarioId = "usuario-1",
            origen = "Castellón",
            destino = "Valencia",
            modo = "COCHE",
            distanciaKm = 74.0,
            duracionMin = 55.0,
            fecha = "2026-12-01T10:00:00Z",
            trayecto = listOf(Punto(39.98, -0.04), Punto(39.47, -0.37)),
        )
        val vm = viewModel("usuario-1")

        vm.onEvent(HistorialEvent.Cargar)

        val state = vm.state.value
        assertFalse(state.isLoading)
        assertNull(state.error)
        assertEquals(listOf("Castellón - Valencia"), state.rutas.map { it.nombre })
    }

    @Test
    fun `Cargar sin sesion muestra error`() {
        val vm = viewModel(null)

        vm.onEvent(HistorialEvent.Cargar)

        assertEquals("Debe iniciar sesión para consultar su historial.", vm.state.value.error)
    }

    @Test
    fun `Cargar con servidor caido muestra el error`() {
        repository.falloSimulado = ServidorNoDisponibleException()
        val vm = viewModel("usuario-1")

        vm.onEvent(HistorialEvent.Cargar)

        assertEquals("Servidor no disponible", vm.state.value.error)
        assertFalse(vm.state.value.isLoading)
    }
}
