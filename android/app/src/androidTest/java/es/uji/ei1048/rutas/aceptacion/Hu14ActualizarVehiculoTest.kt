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
import es.uji.ei1048.rutas.domain.usecase.ActualizarVehiculoUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU14: cambiar los datos de un vehículo para actualizar su información (ATDD).
 *
 * Sin mocks: utiliza los repositorios reales ([AuthRepositoryImpl], [VehiculosRepositoryImpl])
 * y el origen de datos real ([VehiculosRemoteDataSource]) contra el backend configurado (Supabase,
 * tabla `vehiculo`). Para simular el servidor no disponible se apunta el mismo repositorio real
 * a una dirección local en la que no escucha ningún servidor (`http://127.0.0.1:1`).
 *
 * Basadas estrictamente en los escenarios detallados de Entrega 1:
 * - HU14-E1 (válido): servidor conectado, sesión iniciada y «Coche gasolina» registrado con consumo 5,8 l/100 km ->
 *   al modificar el consumo a 6,0 l/100 km devuelve los datos actualizados y modifica el registro en la BD.
 * - HU14-E2 (inválido): servidor no disponible, sesión iniciada y vehículo registrado previamente ->
 *   devuelve un error de servicio no disponible ([ServidorNoDisponibleException]) y la BD no cambia.
 */
@RunWith(AndroidJUnit4::class)
class Hu14ActualizarVehiculoTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var vehiculosRepository: VehiculosRepository
    private lateinit var actualizarVehiculo: ActualizarVehiculoUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista previamente.
    private val email = "hu14.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase.
    private var token: String? = null

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        vehiculosRepository = VehiculosRepositoryImpl(
            remoteDataSource = VehiculosRemoteDataSource(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { token },
        )
        actualizarVehiculo = ActualizarVehiculoUseCase(vehiculosRepository)
    }

    private suspend fun iniciarSesionConVehiculoRegistrado(): Pair<Sesion, Vehiculo> {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull("La sesión debe tener token", sesion.token)
        assertNotNull("Debe existir una sesión activa", authRepository.sesionActual())

        val cocheGasolina = vehiculosRepository.altaVehiculo(
            Vehiculo(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Coche gasolina",
                tipoEnergia = TipoEnergia.COMBUSTIBLE,
                consumo = 5.8,
            ),
        ).getOrThrow()

        return sesion to cocheGasolina
    }

    /**
     * HU14-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el vehículo Coche gasolina
     *       está registrado previamente con un consumo medio de 5,8 l/100 km,
     * WHEN modifico el consumo medio a 6,0 l/100 km y guardo los cambios,
     * THEN el sistema devuelve los datos del vehículo actualizados y se modifican
     *      los campos correspondientes en la base de datos.
     */
    @Test
    fun hu14_e1_servidorDisponible_actualizaConsumoYPersisteEnBD() = runBlocking {
        // GIVEN
        val (sesion, cocheGasolina) = iniciarSesionConVehiculoRegistrado()

        // WHEN
        val resultado = actualizarVehiculo(
            vehiculo = cocheGasolina.copy(consumo = 6.0),
        )

        // THEN: devuelve los datos del vehículo actualizados
        assertTrue(
            "El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )
        val actualizado = resultado.getOrThrow()
        assertEquals(cocheGasolina.id, actualizado.id)
        assertEquals(sesion.usuarioId, actualizado.usuarioId)
        assertEquals("Coche gasolina", actualizado.nombre)
        assertEquals(TipoEnergia.COMBUSTIBLE, actualizado.tipoEnergia)
        assertEquals(6.0, actualizado.consumo, 0.001)

        // AND: se modifican los campos correspondientes en la base de datos
        val vehiculosDespues = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
        val persistido = vehiculosDespues.find { it.id == cocheGasolina.id }
        assertNotNull("El vehículo debe seguir existiendo en la base de datos", persistido)
        assertEquals("Coche gasolina", persistido!!.nombre)
        assertEquals(TipoEnergia.COMBUSTIBLE, persistido.tipoEnergia)
        assertEquals(6.0, persistido.consumo, 0.001)
    }

    /**
     * HU14-E2 (inválido):
     * GIVEN el servidor no está disponible, tengo la sesión iniciada y el vehículo existe
     *       previamente en la base de datos,
     * WHEN intento actualizar los datos de un vehículo,
     * THEN el sistema devuelve un error de servicio no disponible y los datos del vehículo
     *      en la base de datos no sufren ningún cambio.
     */
    @Test
    fun hu14_e2_servidorNoDisponible_devuelveErrorYNoModificaBD() = runBlocking {
        // GIVEN: el vehículo existe previamente en la base de datos
        val (sesion, cocheGasolina) = iniciarSesionConVehiculoRegistrado()
        val vehiculosAntes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()

        // AND: el servidor no está disponible (nadie escucha en esa dirección)
        val servidorCaido = VehiculosRepositoryImpl(
            remoteDataSource = VehiculosRemoteDataSource(
                supabaseUrl = "http://127.0.0.1:1",
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { token },
        )

        // WHEN
        val resultado = ActualizarVehiculoUseCase(servidorCaido)(
            vehiculo = cocheGasolina.copy(consumo = 6.0),
        )

        // THEN: error de servicio no disponible
        assertTrue(
            "El resultado debe ser fallido cuando el servidor no está disponible",
            resultado.isFailure,
        )
        val excepcion: Throwable? = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.let { it::class.simpleName }}",
            excepcion is ServidorNoDisponibleException,
        )

        // AND: los datos del vehículo en la base de datos no sufren ningún cambio
        val vehiculosDespues = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
        assertEquals(vehiculosAntes, vehiculosDespues)
        val persistido = vehiculosDespues.first { it.id == cocheGasolina.id }
        assertEquals(5.8, persistido.consumo, 0.001)
    }
}
