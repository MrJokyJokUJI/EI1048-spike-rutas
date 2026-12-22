package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.data.remote.supabase.RutasRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.RutasRepositoryImpl
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.TrayectoInvalidoException
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import es.uji.ei1048.rutas.domain.usecase.GuardarRutaUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas de aceptación de la HU21: guardado de ruta (ATDD).
 *
 * Sin mocks: se usan los repositorios reales contra el backend de pruebas (Supabase).
 * Las credenciales se leen de android/local.properties a través de BuildConfig.
 *
 * Escenarios de la Entrega 1:
 * - HU21-E1 (válido): ruta Castellón - Valencia calculada y no guardada -> se guarda y se almacena.
 * - HU21-E2 (inválido): ruta sin coordenadas de trayecto válidas -> error y no se guarda nada.
 */
@RunWith(AndroidJUnit4::class)
class Hu21GuardarRutaTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var rutasRepository: RutasRepository
    private lateinit var guardarRuta: GuardarRutaUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista de antes
    private val email = "pepito.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para la seguridad por usuario (RLS)
    private var token: String? = null

    private val castellon = Punto(latitud = 39.9864, longitud = -0.0499)
    private val valencia = Punto(latitud = 39.4699, longitud = -0.3763)

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        rutasRepository = RutasRepositoryImpl(
            remoteDataSource = RutasRemoteDataSource(),
            authTokenProvider = { token },
        )
        guardarRuta = GuardarRutaUseCase(rutasRepository)
    }

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull(authRepository.sesionActual())
        return sesion
    }

    /**
     * HU21-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada, la ruta de 74 km entre
     *       Castellón de la Plana y Valencia está calculada en pantalla y no está guardada previamente,
     * WHEN presiono el botón Guardar ruta,
     * THEN el sistema responde confirmando la creación de la ruta guardada
     *      y se almacena la ruta en la base de datos del usuario.
     */
    @Test
    fun hu21_e1_rutaCalculadaNoGuardada_seGuardaYSeAlmacena() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val ruta = RutaGuardada(
            usuarioId = sesion.usuarioId,
            origen = "Castellón de la Plana",
            destino = "Valencia",
            modo = "COCHE",
            distanciaKm = 74.0,
            duracionMin = 55.0,
            trayecto = listOf(castellon, valencia),
        )
        assertTrue(rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow().isEmpty())

        // WHEN
        val resultado = guardarRuta(ruta)

        // THEN: se confirma la creación de la ruta guardada
        assertTrue("El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}", resultado.isSuccess)
        val guardada = resultado.getOrThrow()
        assertNotNull(guardada.id)
        assertEquals("Castellón de la Plana - Valencia", guardada.nombre)
        assertEquals(74.0, guardada.distanciaKm, 0.001)

        // AND: la ruta queda almacenada en la base de datos del usuario
        val rutasDelUsuario = rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow()
        assertEquals(1, rutasDelUsuario.size)
        assertEquals(guardada.id, rutasDelUsuario.first().id)
        assertEquals(listOf(castellon, valencia), rutasDelUsuario.first().trayecto)
    }

    /**
     * HU21-E2 (inválido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y la ruta actual en pantalla
     *       carece de coordenadas de trayecto válidas,
     * WHEN solicito guardar la ruta,
     * THEN el sistema devuelve un error de coordenadas o trayecto inválido
     *      y no se guarda ninguna ruta en la base de datos.
     */
    @Test
    fun hu21_e2_rutaSinTrayectoValido_devuelveErrorYNoGuarda() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val rutaSinTrayecto = RutaGuardada(
            usuarioId = sesion.usuarioId,
            origen = "Castellón de la Plana",
            destino = "Valencia",
            modo = "COCHE",
            distanciaKm = 74.0,
            duracionMin = 55.0,
            trayecto = emptyList(),
        )

        // WHEN
        val resultado = guardarRuta(rutaSinTrayecto)

        // THEN: error de coordenadas o trayecto inválido
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba TrayectoInvalidoException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is TrayectoInvalidoException,
        )
        assertEquals("Coordenadas o trayecto de la ruta inválidos", excepcion?.message)

        // AND: no se guarda ninguna ruta en la base de datos
        assertTrue(rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow().isEmpty())
    }
}
