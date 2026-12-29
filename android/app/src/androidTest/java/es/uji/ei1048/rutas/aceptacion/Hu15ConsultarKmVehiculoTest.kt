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
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import es.uji.ei1048.rutas.domain.usecase.ConsultarKmVehiculoUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU15: consultar el número de km recorridos con un vehículo (ATDD).
 *
 * Sin mocks: se usan los repositorios reales ([AuthRepositoryImpl], [VehiculosRepositoryImpl])
 * y el origen de datos real ([VehiculosRemoteDataSource]) contra el backend de pruebas (Supabase,
 * tabla `vehiculo`, columna `km_recorridos`). Sigue los contratos definidos en `ARQUITECTURA.md`
 * (`ConsultarKmVehiculoUseCase`) y las excepciones de dominio del equipo
 * (`VehiculoNoEncontradoException` en `origin/h-13`, `ServidorNoDisponibleException`).
 * Para simular el servidor no disponible se apunta el mismo repositorio real a una dirección
 * local en la que no escucha ningún servidor (`http://127.0.0.1:1`).
 *
 * Escenarios:
 * - HU15-E1 (válido): Servidor = Sí | Vehículo registrado = Sí ->
 *   devuelve el número de km recorridos acumulado en `km_recorridos` y la base de datos no cambia.
 * - HU15-E2 (inválido): Servidor = Sí | Vehículo registrado = No ->
 *   error de vehículo no encontrado ([VehiculoNoEncontradoException]) y la base de datos no cambia.
 * - HU15-E3 (inválido): Servidor = No | Vehículo registrado = Sí ->
 *   error de servidor no disponible ([ServidorNoDisponibleException]) y la base de datos no cambia.
 */
@RunWith(AndroidJUnit4::class)
class Hu15ConsultarKmVehiculoTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var vehiculosRepository: VehiculosRepository
    private lateinit var consultarKmVehiculo: ConsultarKmVehiculoUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista previamente
    private val email = "hu15.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase
    private var token: String? = null

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        vehiculosRepository = repositorioEn(BuildConfig.SUPABASE_URL)
        consultarKmVehiculo = ConsultarKmVehiculoUseCase(vehiculosRepository)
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

    private suspend fun registrarVehiculo(
        usuarioId: String,
        nombre: String = "SEAT Ibiza 2020",
        kmRecorridos: Double = 125.4,
    ): Vehiculo = vehiculosRepository.altaVehiculo(
        Vehiculo(
            id = UUID.randomUUID().toString(),
            usuarioId = usuarioId,
            nombre = nombre,
            tipoEnergia = TipoEnergia.COMBUSTIBLE,
            consumo = 5.8,
            kmRecorridos = kmRecorridos,
        ),
    ).getOrThrow()

    /**
     * HU15-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el vehículo «SEAT Ibiza 2020»
     *       está registrado con 125,4 km recorridos,
     * WHEN consulto los km recorridos con ese vehículo,
     * THEN el sistema devuelve 125,4 km y la base de datos no sufre ninguna modificación.
     */
    @Test
    fun hu15_e1_vehiculoRegistrado_devuelveKmRecorridosYNoAlteraBD() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val vehiculo = registrarVehiculo(sesion.usuarioId, kmRecorridos = 125.4)
        val antes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()

        // WHEN
        val resultado = consultarKmVehiculo(sesion.usuarioId, vehiculo.id)

        // THEN: devuelve los km recorridos registrados para el vehículo
        assertTrue(
            "El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )
        assertEquals(125.4, resultado.getOrThrow(), 0.001)

        // AND: la base de datos no sufre ninguna modificación
        assertEquals(antes, vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow())
    }

    /**
     * HU15-E2 (inválido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el vehículo consultado
     *       no existe en mi cuenta,
     * WHEN intento consultar los km recorridos de ese vehículo,
     * THEN el sistema devuelve [VehiculoNoEncontradoException] y la base de datos no cambia.
     */
    @Test
    fun hu15_e2_vehiculoInexistente_devuelveErrorYNoAlteraBD() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val antes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
        val vehiculoInexistenteId = UUID.randomUUID().toString()

        // WHEN
        val resultado = consultarKmVehiculo(sesion.usuarioId, vehiculoInexistenteId)

        // THEN
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba VehiculoNoEncontradoException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is VehiculoNoEncontradoException,
        )

        // AND: la base de datos no sufre ninguna modificación
        assertEquals(antes, vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow())
    }

    /**
     * HU15-E3 (inválido):
     * GIVEN el servidor no está disponible, tengo la sesión iniciada y existe un vehículo
     *       registrado en mi cuenta,
     * WHEN intento consultar los km recorridos de ese vehículo,
     * THEN salta un error de servidor no disponible ([ServidorNoDisponibleException])
     *      y el almacenamiento no cambia.
     */
    @Test
    fun hu15_e3_servidorNoDisponible_devuelveErrorYAlmacenamientoInalterado() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val vehiculo = registrarVehiculo(sesion.usuarioId, kmRecorridos = 125.4)
        val antes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
        val servidorCaido = repositorioEn("http://127.0.0.1:1")

        // WHEN
        val resultado = ConsultarKmVehiculoUseCase(servidorCaido)(sesion.usuarioId, vehiculo.id)

        // THEN
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is ServidorNoDisponibleException,
        )
        assertEquals("Servidor no disponible", excepcion?.message)

        // AND: el almacenamiento no cambia
        assertEquals(antes, vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow())
    }
}
