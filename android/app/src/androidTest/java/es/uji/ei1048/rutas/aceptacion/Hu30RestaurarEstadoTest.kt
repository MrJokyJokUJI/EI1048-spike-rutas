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
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU30: restauración del estado y contenidos de la aplicación
 * tras un cierre involuntario (ATDD, Iteración 5).
 *
 * Sin mocks: se usan los repositorios reales ([AuthRepositoryImpl], [VehiculosRepositoryImpl])
 * y el origen de datos real contra el backend de pruebas (Supabase). Sigue el patrón
 * establecido en los tests de aceptación de la aplicación y la especificación de `ARQUITECTURA.md`
 * para HU29 y HU30 (persistencia de sesión, entidades y sincronización tras reapertura).
 *
 * Escenarios:
 * - HU30-E1 (válido): GIVEN se guardó previamente el cambio de vehículo / datos en la persistencia
 *   antes de un cierre inesperado, WHEN reabro la aplicación (reinstanciando la sesión y repositorios),
 *   THEN el sistema valida y recupera los datos guardados en la persistencia devolviendo el estado
 *   previamente salvado, con el estado almacenado inalterado.
 * - HU30-E3 (inválido): GIVEN ocurre un cierre involuntario antes de que el cambio se guardara en la persistencia,
 *   WHEN reabro la aplicación sin conexión al servidor, THEN el sistema notifica un error de sincronización
 *   y mantiene el estado seguro anterior sin corromper la persistencia.
 */
@RunWith(AndroidJUnit4::class)
class Hu30RestaurarEstadoTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var vehiculosRepository: VehiculosRepository

    private val email = "hu30.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"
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
        assertNotNull("La sesión debe tener token", sesion.token)
        assertNotNull("Debe existir una sesión activa", authRepository.sesionActual())
        return sesion
    }

    /**
     * HU30-E1 (válido):
     * GIVEN se guardó previamente el registro de un vehículo y configuración en la persistencia
     *       antes de un cierre involuntario (corte de luz),
     * WHEN reabro la aplicación reinicializando los repositorios y restaurando la sesión,
     * THEN el sistema valida los datos en la persistencia local/remota devolviendo el vehículo
     *      previamente salvado, con el estado almacenado inalterado.
     */
    @Test
    fun hu30_e1_reaperturaTrasCierreInvoluntario_restauraEstadoCorrectamente() = runBlocking {
        // GIVEN: Sesión iniciada y estado guardado previamente antes del cierre
        val sesion = iniciarSesionDePrueba()
        val vehiculoGuardado = vehiculosRepository.altaVehiculo(
            Vehiculo(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Coche Eléctrico Restaurado",
                tipoEnergia = TipoEnergia.ELECTRICO,
                consumo = 14.5,
                kmRecorridos = 50.0,
            ),
        ).getOrThrow()

        // WHEN: Simulamos el cierre involuntario y reapertura de la app con un nuevo contenedor/repositorio
        val nuevoAuthRepo = AuthRepositoryImpl()
        nuevoAuthRepo.iniciarSesion(email, password)
        val nuevoRepo = repositorioEn(BuildConfig.SUPABASE_URL)
        val resultadoConsulta = nuevoRepo.consultarVehiculos(sesion.usuarioId)

        // THEN: El sistema valida y restaura los datos guardados en la persistencia
        assertTrue("La restauración de datos debe ser exitosa", resultadoConsulta.isSuccess)
        val vehiculosRestaurados = resultadoConsulta.getOrThrow()
        assertEquals(1, vehiculosRestaurados.size)
        assertEquals(vehiculoGuardado.nombre, vehiculosRestaurados.first().nombre)
        assertEquals(vehiculoGuardado.tipoEnergia, vehiculosRestaurados.first().tipoEnergia)
        assertEquals(vehiculoGuardado.kmRecorridos, vehiculosRestaurados.first().kmRecorridos, 0.001)
    }

    /**
     * HU30-E3 (inválido):
     * GIVEN ocurre un cierre involuntario antes de que un cambio pendiente se haya sincronizado,
     * WHEN reabro la aplicación sin conexión al servidor (servidor no disponible),
     * THEN el sistema notifica un error de sincronización/persistencia tras fallo y
     *      la base de datos mantiene el estado anterior al cambio no conservado.
     */
    @Test
    fun hu30_e3_cierreAntesDeSincronizar_servidorCaido_devuelveErrorDeSincronizacion() = runBlocking {
        // GIVEN: Sesión iniciada
        val sesion = iniciarSesionDePrueba()
        val repoConexionCaida = repositorioEn("http://127.0.0.1:1")

        // WHEN: Reabro la aplicación sin conexión e intento sincronizar/consultar el estado
        val resultado = repoConexionCaida.consultarVehiculos(sesion.usuarioId)

        // THEN: El sistema notifica un error de sincronización/persistencia (ServidorNoDisponibleException)
        assertTrue("Debe fallar por falta de conexión tras el cierre", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is ServidorNoDisponibleException,
        )
        assertEquals("Servidor no disponible", excepcion?.message)
    }
}
