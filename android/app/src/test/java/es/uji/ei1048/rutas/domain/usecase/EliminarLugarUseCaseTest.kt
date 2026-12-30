package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.FalloConexionServidorException
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.LugarNoEncontradoException
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios para [EliminarLugarUseCase] (HU09) con fake en memoria.
 */
class EliminarLugarUseCaseTest {

    private class FakeLugaresRepository : LugaresRepository {
        val lugares = mutableListOf<LugarInteres>()
        var falloSimulado: Throwable? = null
        var llamadasEliminar: Int = 0

        override suspend fun altaLugar(lugar: LugarInteres): Result<LugarInteres> {
            lugares.add(lugar)
            return Result.success(lugar)
        }

        override suspend fun consultarLugares(usuarioId: String): Result<List<LugarInteres>> =
            Result.success(lugares.filter { it.usuarioId == usuarioId })

        override suspend fun existePorNombre(usuarioId: String, nombre: String): Result<Boolean> =
            Result.success(lugares.any { it.usuarioId == usuarioId && it.nombre.equals(nombre, ignoreCase = true) })

        override suspend fun eliminarLugar(usuarioId: String, lugarId: String): Result<Unit> {
            llamadasEliminar++
            falloSimulado?.let { return Result.failure(it) }
            val eliminado = lugares.removeAll { it.usuarioId == usuarioId && it.id == lugarId }
            return if (eliminado) Result.success(Unit) else Result.failure(LugarNoEncontradoException())
        }
    }

    private lateinit var repository: FakeLugaresRepository
    private lateinit var useCase: EliminarLugarUseCase

    private val usuarioId = "user-1"
    private val matadero = LugarInteres(
        id = "l-matadero",
        usuarioId = usuarioId,
        nombre = "Matadero Madrid",
        coordenadas = Punto(40.3916, -3.6976),
    )
    private val casa = LugarInteres(
        id = "l-casa",
        usuarioId = usuarioId,
        nombre = "Casa",
        coordenadas = Punto(39.9864, -0.0513),
    )

    @Before
    fun setUp() {
        repository = FakeLugaresRepository()
        useCase = EliminarLugarUseCase(repository)
    }

    @Test
    fun `elimina lugar existente y conserva los demas`() = runBlocking {
        repository.lugares.addAll(listOf(matadero, casa))

        val resultado = useCase(usuarioId = usuarioId, lugarId = matadero.id)

        assertTrue(resultado.isSuccess)
        assertEquals(listOf(casa), repository.lugares)
    }

    @Test
    fun `lugar inexistente devuelve LugarNoEncontradoException sin alterar persistencia`() = runBlocking {
        repository.lugares.add(casa)

        val resultado = useCase(usuarioId = usuarioId, lugarId = "id-inexistente")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is LugarNoEncontradoException)
        assertEquals(listOf(casa), repository.lugares)
    }

    @Test
    fun `usuario no autenticado devuelve UsuarioNoAutenticadoException sin llamar al repositorio`() = runBlocking {
        val resultado = useCase(usuarioId = "   ", lugarId = matadero.id)

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
        assertEquals(0, repository.llamadasEliminar)
    }

    @Test
    fun `lugarId vacio devuelve LugarNoEncontradoException sin llamar al repositorio`() = runBlocking {
        val resultado = useCase(usuarioId = usuarioId, lugarId = " ")

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is LugarNoEncontradoException)
        assertEquals(0, repository.llamadasEliminar)
    }

    @Test
    fun `propaga FalloConexionServidorException sin eliminar el lugar`() = runBlocking {
        repository.lugares.add(matadero)
        repository.falloSimulado = FalloConexionServidorException()

        val resultado = useCase(usuarioId = usuarioId, lugarId = matadero.id)

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is FalloConexionServidorException)
        assertEquals(listOf(matadero), repository.lugares)
    }
}
