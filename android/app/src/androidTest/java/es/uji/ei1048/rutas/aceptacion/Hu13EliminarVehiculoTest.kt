package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.VehiculosRepositoryImpl
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoFactory
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import es.uji.ei1048.rutas.domain.usecase.EliminarVehiculoUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas de aceptación de la HU13: eliminación de un vehículo (ATDD).
 *
 * Sin mocks: se usan los repositorios reales contra el backend de pruebas (Supabase).
 * Para el servidor no disponible se apunta el mismo repositorio real a una dirección
 * en la que no escucha ningún servidor, de modo que la conexión falla de verdad.
 *
 * Escenarios de la Entrega 1:
 * - HU13-E1 (válido): SEAT Ibiza 2020 registrado -> se elimina del sistema.
 * - HU13-E2 (inválido): servidor no disponible -> error y no se elimina nada.
 */
@RunWith(AndroidJUnit4::class)
class Hu13EliminarVehiculoTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var vehiculosRepository: VehiculosRepository

    // Email distinto en cada ejecución para que el usuario de prueba no exista de antes
    private val email = "pepito.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para la seguridad por usuario (RLS)
    private var token: String? = null

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        vehiculosRepository = repositorioEn(BuildConfig.SUPABASE_URL)
    }

    private fun repositorioEn(url: String) = VehiculosRepositoryImpl(
        remoteDataSource = VehiculosRemoteDataSource(
            supabaseUrl = url,
            supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
        ),
        authTokenProvider = { token },
    )

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull(authRepository.sesionActual())
        return sesion
    }

    private suspend fun registrarSeatIbiza(usuarioId: String): Vehiculo =
        vehiculosRepository.altaVehiculo(
            VehiculoFactory.crear(
                usuarioId = usuarioId,
                nombre = "SEAT Ibiza 2020",
                tipoEnergia = TipoEnergia.COMBUSTIBLE,
                consumo = 5.8,
            ),
        ).getOrThrow()

    /**
     * HU13-E1 (válido):
     * GIVEN el servidor está conectado y tengo registrado el vehículo SEAT Ibiza 2020,
     * WHEN solicito eliminar el vehículo SEAT Ibiza 2020,
     * THEN el vehículo se elimina del sistema con éxito.
     */
    @Test
    fun hu13_e1_vehiculoRegistrado_seEliminaDelSistema() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val seatIbiza = registrarSeatIbiza(sesion.usuarioId)
        assertEquals(
            listOf("SEAT Ibiza 2020"),
            vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow().map { it.nombre },
        )

        // WHEN
        val resultado = EliminarVehiculoUseCase(vehiculosRepository)(sesion.usuarioId, seatIbiza.id)

        // THEN
        assertTrue("El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}", resultado.isSuccess)
        assertTrue(vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow().isEmpty())
    }

    /**
     * HU13-E2 (inválido):
     * GIVEN el servidor no está disponible,
     * WHEN intento eliminar un vehículo,
     * THEN salta un error y no se procede con la eliminación.
     */
    @Test
    fun hu13_e2_servidorNoDisponible_devuelveErrorYNoElimina() = runBlocking {
        // GIVEN: un vehículo registrado y un servidor en el que no escucha nadie
        val sesion = iniciarSesionDePrueba()
        val seatIbiza = registrarSeatIbiza(sesion.usuarioId)
        val antes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
        val servidorCaido = repositorioEn("http://127.0.0.1:1")

        // WHEN
        val resultado = EliminarVehiculoUseCase(servidorCaido)(sesion.usuarioId, seatIbiza.id)

        // THEN: salta un error
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is ServidorNoDisponibleException,
        )
        assertEquals("Servidor no disponible", excepcion?.message)

        // AND: no se procede con la eliminación
        assertEquals(antes, vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow())
    }
}
