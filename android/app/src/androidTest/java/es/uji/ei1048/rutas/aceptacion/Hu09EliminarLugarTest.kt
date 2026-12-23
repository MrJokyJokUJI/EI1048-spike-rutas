package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.LugaresRepositoryImpl
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.LugarNoEncontradoException
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import es.uji.ei1048.rutas.domain.usecase.EliminarLugarUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU09: eliminar un lugar de interés cuando ya no se va a utilizar más (ATDD).
 *
 * Sin mocks: utiliza los repositorios reales ([AuthRepositoryImpl], [LugaresRepositoryImpl])
 * y el origen de datos real ([LugaresRemoteDataSource]) contra el backend configurado (Supabase,
 * tabla `lugar_interes`). Las credenciales se leen de `android/local.properties` vía [BuildConfig].
 *
 * Basadas estrictamente en los escenarios detallados de Entrega 1:
 * - HU09-E1 (válido): servidor conectado, sesión iniciada y «Matadero Madrid» registrado previamente ->
 *   el sistema confirma el borrado y elimina el registro de la base de datos.
 * - HU09-E2 (inválido): servidor conectado, sesión iniciada y «Matadero Madrid» no existe previamente ->
 *   el sistema devuelve un error de elemento inexistente ([LugarNoEncontradoException]) y la base de datos
 *   permanece inalterada.
 */
@RunWith(AndroidJUnit4::class)
class Hu09EliminarLugarTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var lugaresRepository: LugaresRepository
    private lateinit var eliminarLugar: EliminarLugarUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista previamente.
    private val email = "hu09.${System.currentTimeMillis()}@email.com"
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
        eliminarLugar = EliminarLugarUseCase(lugaresRepository)
    }

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull("La sesión debe tener token", sesion.token)
        assertNotNull("Debe existir una sesión activa", authRepository.sesionActual())
        return sesion
    }

    /**
     * HU09-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el lugar Matadero Madrid
     *       está registrado previamente en mi lista,
     * WHEN solicito eliminar el lugar Matadero Madrid,
     * THEN el sistema responde con una confirmación de borrado y el registro del lugar
     *      «Matadero Madrid» es eliminado de la base de datos.
     */
    @Test
    fun hu09_e1_lugarExistente_eliminaLugarYActualizaBD() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val mataderoMadrid = lugaresRepository.altaLugar(
            LugarInteres(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Matadero Madrid",
                coordenadas = coordenadasMataderoMadrid,
            ),
        ).getOrThrow()

        val lugaresAntes = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        assertTrue(
            "El lugar «Matadero Madrid» debe existir previamente en la BD",
            lugaresAntes.any { it.id == mataderoMadrid.id && it.nombre == "Matadero Madrid" },
        )

        // WHEN
        val resultado = eliminarLugar(
            usuarioId = sesion.usuarioId,
            lugarId = mataderoMadrid.id,
        )

        // THEN: confirmación de borrado
        assertTrue(
            "El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )

        // AND: el registro «Matadero Madrid» es eliminado de la base de datos
        val lugaresDespues = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        assertTrue(
            "«Matadero Madrid» no debe seguir existiendo en la base de datos",
            lugaresDespues.none { it.id == mataderoMadrid.id || it.nombre == "Matadero Madrid" },
        )
    }

    /**
     * HU09-E2 (inválido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el lugar Matadero Madrid
     *       no existe previamente en mi lista,
     * WHEN intento eliminar el lugar Matadero Madrid,
     * THEN el sistema devuelve un error de elemento inexistente y la base de datos
     *      permanece inalterada.
     */
    @Test
    fun hu09_e2_lugarInexistente_devuelveErrorYNoAlteraBD() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val lugaresAntes = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        assertTrue(
            "El lugar «Matadero Madrid» no debe existir previamente en la lista",
            lugaresAntes.none { it.nombre == "Matadero Madrid" },
        )
        val lugarInexistenteId = UUID.randomUUID().toString()

        // WHEN
        val resultado = eliminarLugar(
            usuarioId = sesion.usuarioId,
            lugarId = lugarInexistenteId,
        )

        // THEN: error de elemento inexistente
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion: Throwable? = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba LugarNoEncontradoException pero fue ${excepcion?.let { it::class.simpleName }}",
            excepcion is LugarNoEncontradoException,
        )

        // AND: la base de datos permanece inalterada
        val lugaresDespues = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        assertEquals(lugaresAntes, lugaresDespues)
    }
}
