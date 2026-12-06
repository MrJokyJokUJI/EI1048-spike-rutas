package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.RutasRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.RutasRepositoryImpl
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import es.uji.ei1048.rutas.domain.usecase.ConsultarRutasGuardadasUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas de aceptación de la HU22: consulta de la lista de rutas guardadas (ATDD).
 *
 * Sin mocks: se usan los repositorios reales contra el backend de pruebas (Supabase).
 * Para el servidor no disponible se apunta el mismo repositorio real a una dirección
 * en la que no escucha ningún servidor, de modo que la conexión falla de verdad.
 *
 * Escenarios de la Entrega 1:
 * - HU22-E1 (válido): rutas «Castellón - Valencia» y «Atocha - Puerta de Alcalá» guardadas ->
 *   se devuelve la lista y la base de datos no cambia.
 * - HU22-E2 (inválido): servidor no disponible -> error y el almacenamiento no cambia.
 */
@RunWith(AndroidJUnit4::class)
class Hu22ConsultarRutasGuardadasTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var rutasRepository: RutasRepository
    private lateinit var consultarRutasGuardadas: ConsultarRutasGuardadasUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista de antes
    private val email = "pepito.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para la seguridad por usuario (RLS)
    private var token: String? = null

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        rutasRepository = RutasRepositoryImpl(
            remoteDataSource = RutasRemoteDataSource(),
            authTokenProvider = { token },
        )
        consultarRutasGuardadas = ConsultarRutasGuardadasUseCase(rutasRepository)
    }

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull(authRepository.sesionActual())
        return sesion
    }

    private fun ruta(usuarioId: String, origen: String, destino: String, modo: String, km: Double, min: Double,
                     desde: Punto, hasta: Punto) = RutaGuardada(
        usuarioId = usuarioId,
        origen = origen,
        destino = destino,
        modo = modo,
        distanciaKm = km,
        duracionMin = min,
        trayecto = listOf(desde, hasta),
    )

    /**
     * HU22-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y tengo guardadas previamente en mi cuenta
     *       las rutas «Castellón - Valencia» y «Atocha - Puerta de Alcalá»,
     * WHEN accedo a consultar la lista de rutas guardadas,
     * THEN el sistema devuelve la lista con las rutas guardadas solicitadas
     *      y la base de datos no sufre ninguna modificación.
     */
    @Test
    fun hu22_e1_rutasGuardadas_devuelveListaYBaseDeDatosInalterada() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        rutasRepository.guardarRuta(
            ruta(sesion.usuarioId, "Castellón", "Valencia", "COCHE", 74.0, 55.0,
                Punto(39.9864, -0.0499), Punto(39.4699, -0.3763)),
        ).getOrThrow()
        rutasRepository.guardarRuta(
            ruta(sesion.usuarioId, "Atocha", "Puerta de Alcalá", "A_PIE", 1.6, 20.0,
                Punto(40.4066, -3.6892), Punto(40.4200, -3.6887)),
        ).getOrThrow()
        val antes = rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow()

        // WHEN
        val resultado = consultarRutasGuardadas(sesion.usuarioId)

        // THEN: se devuelve la lista con las dos rutas guardadas
        assertTrue("El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}", resultado.isSuccess)
        val rutas = resultado.getOrThrow()
        assertEquals(
            setOf("Castellón - Valencia", "Atocha - Puerta de Alcalá"),
            rutas.map { it.nombre }.toSet(),
        )
        assertEquals(2, rutas.size)

        // AND: la base de datos no sufre ninguna modificación
        assertEquals(antes, rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow())
    }

    /**
     * HU22-E2 (inválido):
     * GIVEN el servidor no está disponible, tengo la sesión iniciada y existen rutas guardadas
     *       previamente en la cuenta,
     * WHEN intento consultar las rutas guardadas,
     * THEN el sistema devuelve un error de servidor no disponible
     *      y el estado del almacenamiento no cambia.
     */
    @Test
    fun hu22_e2_servidorNoDisponible_devuelveErrorYAlmacenamientoInalterado() = runBlocking {
        // GIVEN: hay una ruta guardada en la cuenta
        val sesion = iniciarSesionDePrueba()
        rutasRepository.guardarRuta(
            ruta(sesion.usuarioId, "Castellón", "Valencia", "COCHE", 74.0, 55.0,
                Punto(39.9864, -0.0499), Punto(39.4699, -0.3763)),
        ).getOrThrow()
        val antes = rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow()

        // AND: el servidor no está disponible (nadie escucha en esa dirección)
        val servidorCaido = RutasRepositoryImpl(
            remoteDataSource = RutasRemoteDataSource(
                supabaseUrl = "http://127.0.0.1:1",
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { token },
        )

        // WHEN
        val resultado = ConsultarRutasGuardadasUseCase(servidorCaido)(sesion.usuarioId)

        // THEN: error de servidor no disponible
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is ServidorNoDisponibleException,
        )
        assertEquals("Servidor no disponible", excepcion?.message)

        // AND: el estado del almacenamiento no cambia
        assertEquals(antes, rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow())
    }
}
