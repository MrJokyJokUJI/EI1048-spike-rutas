package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.ElementoNoEncontradoException
import es.uji.ei1048.rutas.domain.model.FalloConexionServidorException
import es.uji.ei1048.rutas.domain.model.TipoElementoFavorito
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.repository.FavoritosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tests unitarios para [MarcarFavoritoUseCase] (HU25) con fake en memoria.
 */
class MarcarFavoritoUseCaseTest {

    private data class ClaveElemento(
        val usuarioId: String,
        val tipo: TipoElementoFavorito,
        val elementoId: String,
    )

    private class FakeFavoritosRepository : FavoritosRepository {
        val elementos = mutableMapOf<ClaveElemento, Boolean>()
        var falloSimulado: Throwable? = null
        var llamadas: Int = 0

        override suspend fun marcarFavorito(
            usuarioId: String,
            tipo: TipoElementoFavorito,
            elementoId: String,
            favorito: Boolean,
        ): Result<Unit> {
            llamadas++
            falloSimulado?.let { return Result.failure(it) }
            val clave = ClaveElemento(usuarioId, tipo, elementoId)
            if (!elementos.containsKey(clave)) {
                return Result.failure(ElementoNoEncontradoException())
            }
            elementos[clave] = favorito
            return Result.success(Unit)
        }
    }

    private lateinit var repository: FakeFavoritosRepository
    private lateinit var useCase: MarcarFavoritoUseCase
    private val usuarioId = "user-1"

    @Before
    fun setUp() {
        repository = FakeFavoritosRepository()
        useCase = MarcarFavoritoUseCase(repository)
    }

    @Test
    fun `marca lugar existente como favorito y actualiza el estado`() = runBlocking {
        val clave = ClaveElemento(usuarioId, TipoElementoFavorito.LUGAR_INTERES, "l-matadero")
        repository.elementos[clave] = false

        val resultado = useCase(
            usuarioId = usuarioId,
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = "l-matadero",
            favorito = true,
        )

        assertTrue(resultado.isSuccess)
        assertEquals(true, repository.elementos[clave])
    }

    @Test
    fun `permite desmarcar favorito y soporta vehiculos y rutas guardadas`() = runBlocking {
        val vehiculo = ClaveElemento(usuarioId, TipoElementoFavorito.VEHICULO, "v-1")
        val ruta = ClaveElemento(usuarioId, TipoElementoFavorito.RUTA_GUARDADA, "r-1")
        repository.elementos[vehiculo] = true
        repository.elementos[ruta] = false

        assertTrue(useCase(usuarioId, TipoElementoFavorito.VEHICULO, "v-1", false).isSuccess)
        assertTrue(useCase(usuarioId, TipoElementoFavorito.RUTA_GUARDADA, "r-1", true).isSuccess)
        assertFalse(repository.elementos.getValue(vehiculo))
        assertTrue(repository.elementos.getValue(ruta))
    }

    @Test
    fun `elemento inexistente devuelve ElementoNoEncontradoException sin alterar otros elementos`() = runBlocking {
        val existente = ClaveElemento(usuarioId, TipoElementoFavorito.LUGAR_INTERES, "l-casa")
        repository.elementos[existente] = false

        val resultado = useCase(
            usuarioId = usuarioId,
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = "l-inexistente",
            favorito = true,
        )

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ElementoNoEncontradoException)
        assertEquals(mapOf(existente to false), repository.elementos)
    }

    @Test
    fun `usuario no autenticado devuelve UsuarioNoAutenticadoException sin llamar al repositorio`() = runBlocking {
        val resultado = useCase(
            usuarioId = "  ",
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = "l-1",
            favorito = true,
        )

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is UsuarioNoAutenticadoException)
        assertEquals(0, repository.llamadas)
    }

    @Test
    fun `elementoId vacio devuelve ElementoNoEncontradoException sin llamar al repositorio`() = runBlocking {
        val resultado = useCase(
            usuarioId = usuarioId,
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = "",
            favorito = true,
        )

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is ElementoNoEncontradoException)
        assertEquals(0, repository.llamadas)
    }

    @Test
    fun `propaga FalloConexionServidorException del repositorio`() = runBlocking {
        repository.falloSimulado = FalloConexionServidorException()

        val resultado = useCase(
            usuarioId = usuarioId,
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = "l-1",
            favorito = true,
        )

        assertTrue(resultado.isFailure)
        assertTrue(resultado.exceptionOrNull() is FalloConexionServidorException)
    }
}
