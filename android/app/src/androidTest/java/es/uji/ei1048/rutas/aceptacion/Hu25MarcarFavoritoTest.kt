package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.FavoritosRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.FavoritosRepositoryImpl
import es.uji.ei1048.rutas.data.repository.LugaresRepositoryImpl
import es.uji.ei1048.rutas.domain.model.ElementoNoEncontradoException
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.TipoElementoFavorito
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.FavoritosRepository
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import es.uji.ei1048.rutas.domain.usecase.MarcarFavoritoUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU25: marcar como favorito un elemento de la aplicación
 * (lugares de interés, vehículos y rutas) para que aparezca primero al listarse (ATDD).
 *
 * Sin mocks: utiliza los repositorios reales ([AuthRepositoryImpl], [LugaresRepositoryImpl],
 * [FavoritosRepositoryImpl]) y sus orígenes de datos reales contra el backend configurado
 * (Supabase, columna `favorito` de `lugar_interes`).
 *
 * Basadas estrictamente en los escenarios detallados de Entrega 1:
 * - HU25-E1 (válido): servidor conectado, sesión iniciada y «Matadero Madrid» guardado sin marcar
 *   como favorito -> confirma el cambio y actualiza `favorito = true` en la base de datos.
 * - HU25-E2 (inválido): servidor conectado, sesión iniciada y el lugar no existe previamente ->
 *   devuelve un error de elemento no encontrado ([ElementoNoEncontradoException]) y la BD no cambia.
 */
@RunWith(AndroidJUnit4::class)
class Hu25MarcarFavoritoTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var lugaresRepository: LugaresRepository
    private lateinit var favoritosRepository: FavoritosRepository
    private lateinit var marcarFavorito: MarcarFavoritoUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista previamente.
    private val email = "hu25.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase.
    private var token: String? = null

    private val coordenadasMataderoMadrid = Punto(latitud = 40.3916, longitud = -3.6976)

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        lugaresRepository = LugaresRepositoryImpl(
            remoteDataSource = LugaresRemoteDataSource(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { token },
        )
        favoritosRepository = FavoritosRepositoryImpl(
            remoteDataSource = FavoritosRemoteDataSource(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { token },
        )
        marcarFavorito = MarcarFavoritoUseCase(favoritosRepository)
    }

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull("La sesión debe tener token", sesion.token)
        assertNotNull("Debe existir una sesión activa", authRepository.sesionActual())
        return sesion
    }

    /**
     * HU25-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el lugar Matadero Madrid
     *       está guardado previamente en mi lista sin marcar como favorito,
     * WHEN marco como favorito el lugar Matadero Madrid,
     * THEN el sistema confirma el cambio de estado del elemento y se actualiza la marca
     *      de favorito a verdadero en la base de datos.
     */
    @Test
    fun hu25_e1_lugarExistente_marcaComoFavoritoYActualizaBD() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val mataderoMadrid = lugaresRepository.altaLugar(
            LugarInteres(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Matadero Madrid",
                coordenadas = coordenadasMataderoMadrid,
                favorito = false,
            ),
        ).getOrThrow()
        assertFalse("El lugar debe empezar sin marcar como favorito", mataderoMadrid.favorito)

        // WHEN
        val resultado = marcarFavorito(
            usuarioId = sesion.usuarioId,
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = mataderoMadrid.id,
            favorito = true,
        )

        // THEN: confirma el cambio de estado
        assertTrue(
            "El marcado como favorito debe ser exitoso: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )

        // AND: se actualiza la marca de favorito a verdadero en la base de datos
        val lugaresDespues = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        val persistido = lugaresDespues.find { it.id == mataderoMadrid.id }
        assertNotNull("«Matadero Madrid» debe seguir existiendo en la base de datos", persistido)
        assertTrue("La marca de favorito debe estar actualizada a true en la BD", persistido!!.favorito)
    }

    /**
     * HU25-E2 (inválido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el lugar consultado
     *       no existe previamente en mi cuenta,
     * WHEN intento marcar como favorito el lugar,
     * THEN el sistema devuelve un error de elemento no encontrado y la base de datos
     *      se mantiene inalterada.
     */
    @Test
    fun hu25_e2_lugarInexistente_devuelveErrorYNoAlteraBD() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val lugaresAntes = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        val lugarInexistenteId = UUID.randomUUID().toString()
        assertTrue(
            "El lugar inexistente no debe existir en la BD",
            lugaresAntes.none { it.id == lugarInexistenteId },
        )

        // WHEN
        val resultado = marcarFavorito(
            usuarioId = sesion.usuarioId,
            tipo = TipoElementoFavorito.LUGAR_INTERES,
            elementoId = lugarInexistenteId,
            favorito = true,
        )

        // THEN: error de elemento no encontrado
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion: Throwable? = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ElementoNoEncontradoException pero fue ${excepcion?.let { it::class.simpleName }}",
            excepcion is ElementoNoEncontradoException,
        )

        // AND: la base de datos se mantiene inalterada
        val lugaresDespues = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        assertEquals(lugaresAntes, lugaresDespues)
    }
}
