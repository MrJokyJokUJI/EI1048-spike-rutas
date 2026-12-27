package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.AuthRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.RutasRepositoryImpl
import es.uji.ei1048.rutas.domain.model.CredencialesInvalidasException
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import es.uji.ei1048.rutas.domain.usecase.EliminarCuentaUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas de aceptación de la HU04: eliminación de la cuenta de usuario (ATDD).
 *
 * Sin mocks: se usan los repositorios reales contra el backend de pruebas (Supabase).
 * Para el servidor no disponible se apunta el mismo repositorio real a una dirección
 * en la que no escucha ningún servidor, de modo que la conexión falla de verdad.
 *
 * Escenarios de la Entrega 1:
 * - HU04-E1 (válido): sesión iniciada -> se eliminan la cuenta y sus datos asociados.
 * - HU04-E2 (inválido): servidor no disponible -> error de conexión y la cuenta sigue existiendo.
 */
@RunWith(AndroidJUnit4::class)
class Hu04EliminarCuentaTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var rutasRepository: RutasRepository

    // Email distinto en cada ejecución para que el usuario de prueba no exista de antes
    private val email = "pepito.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Se guarda aparte para poder consultar los datos del usuario después de borrar la cuenta
    private var token: String? = null

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        rutasRepository = RutasRepositoryImpl(authTokenProvider = { token })
    }

    private suspend fun usuarioConUnaRutaGuardada(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        rutasRepository.guardarRuta(
            RutaGuardada(
                usuarioId = sesion.usuarioId,
                origen = "Castellón de la Plana",
                destino = "Valencia",
                modo = "COCHE",
                distanciaKm = 74.0,
                duracionMin = 55.0,
                trayecto = listOf(Punto(39.9864, -0.0499), Punto(39.4699, -0.3763)),
            ),
        ).getOrThrow()
        assertEquals(1, rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow().size)
        return sesion
    }

    /**
     * HU04-E1 (válido):
     * GIVEN el servidor está conectado y tengo la sesión iniciada,
     * WHEN solicito eliminar mi cuenta y confirmo la acción,
     * THEN mi cuenta y mis datos asociados se eliminan del sistema.
     */
    @Test
    fun hu04_e1_sesionIniciada_eliminaCuentaYDatosAsociados() = runBlocking {
        // GIVEN
        val sesion = usuarioConUnaRutaGuardada()

        // WHEN
        EliminarCuentaUseCase(authRepository)()

        // THEN: no queda sesión, no se puede volver a entrar y no quedan datos del usuario
        assertNull(authRepository.sesionActual())
        val acceso = runCatching { authRepository.iniciarSesion(email, password) }
        assertTrue(acceso.exceptionOrNull() is CredencialesInvalidasException)
        assertTrue(rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow().isEmpty())
    }

    /**
     * HU04-E2 (inválido):
     * GIVEN el servidor no está disponible y tengo la sesión iniciada,
     * WHEN solicito eliminar mi cuenta,
     * THEN salta un error de conexión y la cuenta no se elimina.
     */
    @Test
    fun hu04_e2_servidorNoDisponible_devuelveErrorYLaCuentaSigueExistiendo() = runBlocking {
        // GIVEN
        val sesion = usuarioConUnaRutaGuardada()
        val servidorCaido = AuthRepositoryImpl(
            AuthRemoteDataSource(
                supabaseUrl = "http://127.0.0.1:1",
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
        )

        // WHEN
        val resultado = runCatching { EliminarCuentaUseCase(servidorCaido)() }

        // THEN: salta un error de conexión
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is ServidorNoDisponibleException,
        )

        // AND: la cuenta y sus datos siguen existiendo
        assertEquals(sesion.usuarioId, authRepository.iniciarSesion(email, password).usuarioId)
        assertEquals(1, rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow().size)
    }
}
