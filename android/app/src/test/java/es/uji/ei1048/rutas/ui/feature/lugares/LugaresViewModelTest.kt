package es.uji.ei1048.rutas.ui.feature.lugares

import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import es.uji.ei1048.rutas.domain.usecase.AltaLugarPorCoordenadasUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LugaresViewModelTest {

    private class FakeLugaresRepository : LugaresRepository {
        val guardados = mutableListOf<LugarInteres>()

        override suspend fun altaLugar(lugar: LugarInteres): Result<LugarInteres> {
            guardados.add(lugar)
            return Result.success(lugar)
        }

        override suspend fun consultarLugares(usuarioId: String): Result<List<LugarInteres>> {
            return Result.success(guardados.filter { it.usuarioId == usuarioId })
        }

        override suspend fun existePorNombre(usuarioId: String, nombre: String): Result<Boolean> {
            return Result.success(guardados.any { it.usuarioId == usuarioId && it.nombre.equals(nombre, ignoreCase = true) })
        }

        override suspend fun eliminarLugar(usuarioId: String, lugarId: String): Result<Unit> =
            Result.success(Unit)
    }

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var repository: FakeLugaresRepository
    private lateinit var useCase: AltaLugarPorCoordenadasUseCase
    private lateinit var viewModel: LugaresViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = FakeLugaresRepository()
        useCase = AltaLugarPorCoordenadasUseCase(repository)
        viewModel = LugaresViewModel(
            altaLugarPorCoordenadasUseCase = useCase,
            obtenerUsuarioIdActual = { "usuario-test" },
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `al cambiar campos se actualiza el estado`() {
        viewModel.onEvent(LugaresEvent.NombreCambiado("Mirador de Madrid"))
        viewModel.onEvent(LugaresEvent.LatitudCambiada("40.4168"))
        viewModel.onEvent(LugaresEvent.LongitudCambiada("-3.7038"))

        val state = viewModel.state.value
        assertEquals("Mirador de Madrid", state.nombre)
        assertEquals("40.4168", state.latitud)
        assertEquals("-3.7038", state.longitud)
    }

    @Test
    fun `guardar lugar con datos validos limpia formulario y muestra exito`() = runTest(testDispatcher) {
        viewModel.onEvent(LugaresEvent.NombreCambiado("Mirador de Madrid"))
        viewModel.onEvent(LugaresEvent.LatitudCambiada("40.4168"))
        viewModel.onEvent(LugaresEvent.LongitudCambiada("-3.7038"))

        viewModel.onEvent(LugaresEvent.GuardarLugar)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertNull(state.error)
        assertNotNull(state.ultimoLugarCreado)
        assertEquals("Mirador de Madrid", state.ultimoLugarCreado?.nombre)
        assertNotNull(state.mensajeExito)
        assertEquals("", state.nombre)
        assertEquals("", state.latitud)
        assertEquals("", state.longitud)
    }

    @Test
    fun `guardar lugar con coordenadas fuera de rango asigna error`() = runTest(testDispatcher) {
        viewModel.onEvent(LugaresEvent.NombreCambiado("Lugar invalido"))
        viewModel.onEvent(LugaresEvent.LatitudCambiada("999.0"))
        viewModel.onEvent(LugaresEvent.LongitudCambiada("-3.7038"))

        viewModel.onEvent(LugaresEvent.GuardarLugar)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertNotNull(state.error)
        assertNull(state.ultimoLugarCreado)
    }
}
