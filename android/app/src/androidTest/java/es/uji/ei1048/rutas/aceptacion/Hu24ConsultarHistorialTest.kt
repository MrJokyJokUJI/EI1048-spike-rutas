package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.HistorialRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.HistorialRepositoryImpl
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaRealizada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.HistorialRepository
import es.uji.ei1048.rutas.domain.usecase.ConsultarHistorialUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas de aceptación de la HU24: consulta del historial de rutas realizadas (ATDD).
 *
 * Sin mocks: se usan los repositorios reales contra el backend de pruebas (Supabase,
 * tabla `ruta_realizada`), siguiendo exactamente el patrón de [Hu22ConsultarRutasGuardadasTest]
 * y los contratos definidos en `ARQUITECTURA.md` (`HistorialRemoteDataSource`,
 * `HistorialRepository`, `HistorialRepositoryImpl`, `RutaRealizada`, `ConsultarHistorialUseCase`).
 * Para simular el servidor no disponible se apunta el mismo repositorio real a una dirección
 * local en la que no escucha ningún servidor (`http://127.0.0.1:1`).
 *
 * Escenarios de la Entrega 1 (numerada allí como HU37 antes de la renumeración vigente HU01–HU30):
 * - HU24-E1 (válido): Servidor = Sí -> Historial mostrado = Sí
 *   (se despliega la lista con los desplazamientos pasados y la base de datos no cambia).
 * - HU24-E2 (inválido): Servidor = No -> Historial mostrado = No
 *   (salta un error de carga del historial y el almacenamiento no cambia).
 */
@RunWith(AndroidJUnit4::class)
class Hu24ConsultarHistorialTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var historialRepository: HistorialRepository
    private lateinit var consultarHistorial: ConsultarHistorialUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista de antes
    private val email = "hu24.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase
    private var token: String? = null

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        historialRepository = HistorialRepositoryImpl(
            remoteDataSource = HistorialRemoteDataSource(),
            authTokenProvider = { token },
        )
        consultarHistorial = ConsultarHistorialUseCase(historialRepository)
    }

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull(authRepository.sesionActual())
        return sesion
    }

    private fun rutaRealizada(
        usuarioId: String,
        origen: String,
        destino: String,
        modo: String,
        km: Double,
        min: Double,
        fecha: String,
        desde: Punto,
        hasta: Punto,
        vehiculoId: String? = null,
        precioCarburante: Double? = null,
        coste: Double? = null,
    ) = RutaRealizada(
        usuarioId = usuarioId,
        origen = origen,
        destino = destino,
        modo = modo,
        distanciaKm = km,
        duracionMin = min,
        fecha = fecha,
        trayecto = listOf(desde, hasta),
        vehiculoId = vehiculoId,
        precioCarburante = precioCarburante,
        coste = coste,
    )

    /**
     * HU24-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y existen rutas realizadas
     *       previamente en mi cuenta («Castellón - Valencia» y «Atocha - Puerta de Alcalá»),
     * WHEN accedo a mi historial de rutas realizadas,
     * THEN se despliega la lista con mis desplazamientos pasados
     *      y la base de datos no sufre ninguna modificación.
     */
    @Test
    fun hu24_e1_servidorDisponible_devuelveHistorialYBaseDeDatosInalterada() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        historialRepository.registrarRutaRealizada(
            rutaRealizada(
                usuarioId = sesion.usuarioId,
                origen = "Castellón",
                destino = "Valencia",
                modo = "COCHE",
                km = 74.0,
                min = 55.0,
                fecha = "2026-12-01T10:00:00Z",
                desde = Punto(39.9864, -0.0499),
                hasta = Punto(39.4699, -0.3763),
                precioCarburante = 1.55,
                coste = 7.11,
            ),
        ).getOrThrow()
        historialRepository.registrarRutaRealizada(
            rutaRealizada(
                usuarioId = sesion.usuarioId,
                origen = "Atocha",
                destino = "Puerta de Alcalá",
                modo = "A_PIE",
                km = 1.6,
                min = 20.0,
                fecha = "2026-12-02T18:30:00Z",
                desde = Punto(40.4066, -3.6892),
                hasta = Punto(40.4200, -3.6887),
            ),
        ).getOrThrow()
        val antes = historialRepository.consultarHistorial(sesion.usuarioId).getOrThrow()

        // WHEN
        val resultado = consultarHistorial(sesion.usuarioId)

        // THEN: se devuelve la lista con las dos rutas realizadas
        assertTrue("El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}", resultado.isSuccess)
        val historial = resultado.getOrThrow()
        assertEquals(2, historial.size)
        assertEquals(
            setOf("Castellón - Valencia", "Atocha - Puerta de Alcalá"),
            historial.map { it.nombre }.toSet(),
        )

        // AND: la base de datos no sufre ninguna modificación
        assertEquals(antes, historialRepository.consultarHistorial(sesion.usuarioId).getOrThrow())
    }

    /**
     * HU24-E2 (inválido):
     * GIVEN el servidor no está disponible, tengo la sesión iniciada y existe un desplazamiento
     *       registrado previamente en mi historial,
     * WHEN intento consultar mi historial de rutas realizadas,
     * THEN salta un error de carga del historial ([ServidorNoDisponibleException])
     *      y el estado del almacenamiento no cambia.
     */
    @Test
    fun hu24_e2_servidorNoDisponible_devuelveErrorYAlmacenamientoInalterado() = runBlocking {
        // GIVEN: existe una ruta realizada en la cuenta
        val sesion = iniciarSesionDePrueba()
        historialRepository.registrarRutaRealizada(
            rutaRealizada(
                usuarioId = sesion.usuarioId,
                origen = "Castellón",
                destino = "Valencia",
                modo = "COCHE",
                km = 74.0,
                min = 55.0,
                fecha = "2026-12-01T10:00:00Z",
                desde = Punto(39.9864, -0.0499),
                hasta = Punto(39.4699, -0.3763),
                precioCarburante = 1.55,
                coste = 7.11,
            ),
        ).getOrThrow()
        val antes = historialRepository.consultarHistorial(sesion.usuarioId).getOrThrow()

        // AND: el servidor no está disponible (nadie escucha en esa dirección)
        val servidorCaido = HistorialRepositoryImpl(
            remoteDataSource = HistorialRemoteDataSource(
                supabaseUrl = "http://127.0.0.1:1",
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { token },
        )

        // WHEN
        val resultado = ConsultarHistorialUseCase(servidorCaido)(sesion.usuarioId)

        // THEN: error de carga del historial por servidor no disponible
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is ServidorNoDisponibleException,
        )
        assertEquals("Servidor no disponible", excepcion?.message)

        // AND: el estado del almacenamiento no cambia
        assertEquals(antes, historialRepository.consultarHistorial(sesion.usuarioId).getOrThrow())
    }
}
