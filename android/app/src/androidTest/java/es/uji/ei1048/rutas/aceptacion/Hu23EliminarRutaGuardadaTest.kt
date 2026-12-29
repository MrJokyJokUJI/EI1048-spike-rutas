package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.RutasRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.RutasRepositoryImpl
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.RutaNoEncontradaException
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import es.uji.ei1048.rutas.domain.usecase.EliminarRutaGuardadaUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU23: eliminar una ruta guardada (ATDD).
 *
 * Sin mocks: se usan los repositorios reales ([AuthRepositoryImpl], [RutasRepositoryImpl])
 * y el origen de datos real ([RutasRemoteDataSource]) contra el backend de pruebas (Supabase,
 * tabla `ruta_guardada`). Sigue exactamente el patrón de [Hu22ConsultarRutasGuardadasTest]
 * y los contratos definidos en `ARQUITECTURA.md` (`EliminarRutaGuardadaUseCase`).
 * Para simular el servidor no disponible se apunta el mismo repositorio real a una dirección
 * local en la que no escucha ningún servidor (`http://127.0.0.1:1`).
 *
 * Escenarios de la Entrega 1 (numerada allí como HU34 antes de la renumeración vigente HU01–HU30):
 * - HU23-E1 (válido): Servidor = Sí | Ruta existe = Sí -> Ruta eliminada = Sí
 *   (la ruta se borra de la lista y de la base de datos).
 * - HU23-E2 (inválido): Servidor = Sí | Ruta existe = No -> Ruta eliminada = No
 *   (salta [RutaNoEncontradaException] y la base de datos no cambia).
 * - HU23-E3 (inválido): Servidor = No | Ruta existe = Sí -> Ruta eliminada = No
 *   (salta [ServidorNoDisponibleException] y el almacenamiento no cambia).
 */
@RunWith(AndroidJUnit4::class)
class Hu23EliminarRutaGuardadaTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var rutasRepository: RutasRepository
    private lateinit var eliminarRutaGuardada: EliminarRutaGuardadaUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista de antes
    private val email = "hu23.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase
    private var token: String? = null

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        rutasRepository = repositorioEn(BuildConfig.SUPABASE_URL)
        eliminarRutaGuardada = EliminarRutaGuardadaUseCase(rutasRepository)
    }

    private fun repositorioEn(url: String) = RutasRepositoryImpl(
        remoteDataSource = RutasRemoteDataSource(
            supabaseUrl = url,
            supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
        ),
        authTokenProvider = { token },
    )

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull("La sesión debe tener token", sesion.token)
        assertNotNull("Debe existir una sesión activa", authRepository.sesionActual())
        return sesion
    }

    private suspend fun guardarRutaCastellonValencia(usuarioId: String): RutaGuardada =
        rutasRepository.guardarRuta(
            RutaGuardada(
                usuarioId = usuarioId,
                origen = "Castellón",
                destino = "Valencia",
                modo = "COCHE",
                distanciaKm = 74.0,
                duracionMin = 55.0,
                trayecto = listOf(Punto(39.9864, -0.0499), Punto(39.4699, -0.3763)),
            ),
        ).getOrThrow()

    /**
     * HU23-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y existe la ruta guardada
     *       «Castellón - Valencia» en mi lista,
     * WHEN solicito eliminar la ruta guardada,
     * THEN la ruta se borra de mi lista y de la base de datos correctamente.
     */
    @Test
    fun hu23_e1_rutaExistente_seEliminaDeLaBaseDeDatos() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val ruta = guardarRutaCastellonValencia(sesion.usuarioId)
        val rutaId = requireNotNull(ruta.id) { "La ruta guardada debe tener id" }
        assertEquals(
            listOf("Castellón - Valencia"),
            rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow().map { it.nombre },
        )

        // WHEN
        val resultado = eliminarRutaGuardada(sesion.usuarioId, rutaId)

        // THEN
        assertTrue(
            "El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )
        assertTrue(
            "La ruta «Castellón - Valencia» debe haber sido eliminada",
            rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow().isEmpty(),
        )
    }

    /**
     * HU23-E2 (inválido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada e intento eliminar una ruta
     *       guardada que no existe,
     * WHEN ejecuto la eliminación,
     * THEN salta [RutaNoEncontradaException] y la base de datos permanece inalterada.
     */
    @Test
    fun hu23_e2_rutaInexistente_devuelveErrorYNoAlteraBD() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val antes = rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow()
        val rutaInexistenteId = UUID.randomUUID().toString()

        // WHEN
        val resultado = eliminarRutaGuardada(sesion.usuarioId, rutaInexistenteId)

        // THEN
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba RutaNoEncontradaException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is RutaNoEncontradaException,
        )

        // AND: la base de datos no cambia
        assertEquals(antes, rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow())
    }

    /**
     * HU23-E3 (inválido):
     * GIVEN el servidor no está disponible, tengo la sesión iniciada y existe una ruta guardada
     *       en mi cuenta,
     * WHEN intento eliminar la ruta guardada,
     * THEN salta [ServidorNoDisponibleException] y el estado del almacenamiento no cambia.
     */
    @Test
    fun hu23_e3_servidorNoDisponible_devuelveErrorYNoElimina() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val ruta = guardarRutaCastellonValencia(sesion.usuarioId)
        val rutaId = requireNotNull(ruta.id) { "La ruta guardada debe tener id" }
        val antes = rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow()
        val servidorCaido = repositorioEn("http://127.0.0.1:1")

        // WHEN
        val resultado = EliminarRutaGuardadaUseCase(servidorCaido)(sesion.usuarioId, rutaId)

        // THEN
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is ServidorNoDisponibleException,
        )
        assertEquals("Servidor no disponible", excepcion?.message)

        // AND: el almacenamiento no cambia
        assertEquals(antes, rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow())
    }
}
