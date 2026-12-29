package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.local.PreferenciasLocalDataSource
import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.PreferenciasRepositoryImpl
import es.uji.ei1048.rutas.data.repository.VehiculosRepositoryImpl
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoInvalidoException
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.PreferenciasRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import es.uji.ei1048.rutas.domain.usecase.EstablecerVehiculoPorDefectoUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU26: establecer un vehículo/modo de transporte por defecto
 * para el cálculo de rutas (ATDD).
 *
 * Sin mocks: utiliza los repositorios reales ([AuthRepositoryImpl], [VehiculosRepositoryImpl]
 * contra Supabase y [PreferenciasRepositoryImpl] sobre [PreferenciasLocalDataSource] con DataStore
 * del contexto de instrumentación real), siguiendo los contratos de `ARQUITECTURA.md`.
 *
 * Basadas estrictamente en los escenarios detallados de Entrega 1:
 * - HU26-E1 (válido): servidor conectado, sesión iniciada y «Coche eléctrico» registrado en el garaje ->
 *   al fijarlo como modo de transporte por defecto se confirma la actualización y se persiste la preferencia.
 * - HU26-E2 (inválido): servidor conectado, sesión iniciada y «VehículoInexistente» no registrado ->
 *   devuelve un error de opción/vehículo inválido ([VehiculoInvalidoException]) y la preferencia no se modifica.
 */
@RunWith(AndroidJUnit4::class)
class Hu26VehiculoPorDefectoTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var vehiculosRepository: VehiculosRepository
    private lateinit var preferenciasRepository: PreferenciasRepository
    private lateinit var establecerVehiculoPorDefecto: EstablecerVehiculoPorDefectoUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista previamente.
    private val email = "hu26.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase.
    private var token: String? = null

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        authRepository = AuthRepositoryImpl()
        vehiculosRepository = VehiculosRepositoryImpl(
            remoteDataSource = VehiculosRemoteDataSource(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { token },
        )
        preferenciasRepository = PreferenciasRepositoryImpl(
            localDataSource = PreferenciasLocalDataSource(context),
        )
        establecerVehiculoPorDefecto = EstablecerVehiculoPorDefectoUseCase(
            preferenciasRepository = preferenciasRepository,
            vehiculosRepository = vehiculosRepository,
        )
    }

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull("La sesión debe tener token", sesion.token)
        assertNotNull("Debe existir una sesión activa", authRepository.sesionActual())
        return sesion
    }

    /**
     * HU26-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el vehículo Coche eléctrico
     *       está registrado previamente en el garaje,
     * WHEN fijo el vehículo Coche eléctrico como modo de transporte por defecto,
     * THEN el sistema responde con una confirmación de actualización de preferencia y se actualiza
     *      el vehículo por defecto del usuario en la persistencia.
     */
    @Test
    fun hu26_e1_vehiculoRegistrado_estableceVehiculoPorDefectoYPersiste() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val cocheElectrico = vehiculosRepository.altaVehiculo(
            Vehiculo(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Coche eléctrico",
                tipoEnergia = TipoEnergia.ELECTRICO,
                consumo = 15.0,
            ),
        ).getOrThrow()

        // WHEN
        val resultado = establecerVehiculoPorDefecto(
            usuarioId = sesion.usuarioId,
            vehiculoId = cocheElectrico.id,
        )

        // THEN: confirmación de actualización de preferencia
        assertTrue(
            "La actualización del vehículo por defecto debe ser exitosa: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )

        // AND: el vehículo por defecto queda persistido en las preferencias del usuario
        val preferenciasDespues = preferenciasRepository.obtenerPreferencias(sesion.usuarioId).getOrThrow()
        assertEquals(cocheElectrico.id, preferenciasDespues.vehiculoPorDefectoId)
    }

    /**
     * HU26-E2 (inválido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el vehículo VehículoInexistente
     *       no está registrado previamente en el sistema,
     * WHEN intento fijar como vehículo por defecto el vehículo no registrado VehículoInexistente,
     * THEN el sistema devuelve un error de opción/vehículo inválido y la preferencia no se modifica.
     */
    @Test
    fun hu26_e2_vehiculoNoRegistrado_devuelveErrorYNoModificaPreferencia() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val preferenciasAntes = preferenciasRepository.obtenerPreferencias(sesion.usuarioId).getOrThrow()
        val vehiculoInexistenteId = "VehículoInexistente"
        val vehiculosRegistrados = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
        assertTrue(
            "«VehículoInexistente» no debe estar registrado en el garaje",
            vehiculosRegistrados.none { it.id == vehiculoInexistenteId || it.nombre == vehiculoInexistenteId },
        )

        // WHEN
        val resultado = establecerVehiculoPorDefecto(
            usuarioId = sesion.usuarioId,
            vehiculoId = vehiculoInexistenteId,
        )

        // THEN: error de opción/vehículo inválido
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion: Throwable? = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba VehiculoInvalidoException pero fue ${excepcion?.let { it::class.simpleName }}",
            excepcion is VehiculoInvalidoException,
        )

        // AND: la preferencia no se modifica
        val preferenciasDespues = preferenciasRepository.obtenerPreferencias(sesion.usuarioId).getOrThrow()
        assertEquals(preferenciasAntes, preferenciasDespues)
    }
}
