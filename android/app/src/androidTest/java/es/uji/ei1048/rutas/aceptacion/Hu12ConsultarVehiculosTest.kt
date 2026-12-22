package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.VehiculosRepositoryImpl
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.UsuarioNoAutenticadoException
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU12: consultar la lista de vehículos dados de alta (ATDD).
 *
 * Sin mocks: utiliza los repositorios reales ([AuthRepositoryImpl], [VehiculosRepositoryImpl])
 * y el origen de datos real ([VehiculosRemoteDataSource]) contra el backend configurado (Supabase).
 * Para simular servidor no disponible se apunta el repositorio real a una dirección local
 * en la que no escucha ningún servidor (`http://127.0.0.1:1`).
 *
 * Escenarios de la Entrega 1 (numerada allí como HU21 antes de la renumeración vigente HU01–HU30):
 * - HU12-E1 (válido): Servidor = Sí | Sesión iniciada = Sí ->
 *   devuelve la lista con los vehículos registrados y la base de datos no cambia.
 * - HU12-E2 (inválido): Servidor = Sí | Sesión iniciada = No ->
 *   error de autenticación ([UsuarioNoAutenticadoException]) requiriendo iniciar sesión.
 * - HU12-E3 (inválido): Servidor = No | Sesión iniciada = Sí ->
 *   error de conexión y el estado del almacenamiento no cambia.
 *
 * Nota ATDD: `ConsultarVehiculosUseCase` aún no existe en `main`; se invoca directamente
 * [VehiculosRepository.consultarVehiculos] para compilar en fase roja sin crear código de producción.
 */
@RunWith(AndroidJUnit4::class)
class Hu12ConsultarVehiculosTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var vehiculosRepository: VehiculosRepository

    // Email distinto en cada ejecución para que el usuario de prueba no exista previamente
    private val email = "hu12.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase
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
    }

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull(authRepository.sesionActual())
        return sesion
    }

    private fun crearVehiculo(
        usuarioId: String,
        nombre: String,
        tipoEnergia: TipoEnergia,
        consumo: Double,
    ) = Vehiculo(
        id = UUID.randomUUID().toString(),
        usuarioId = usuarioId,
        nombre = nombre,
        tipoEnergia = tipoEnergia,
        consumo = consumo,
    )

    /**
     * HU12-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y tengo dados de alta
     *       previamente los vehículos «Seat León 1.5 TSI» y «Tesla Model 3»,
     * WHEN solicito consultar la lista de vehículos,
     * THEN el sistema devuelve la lista con los vehículos registrados
     *      y la base de datos no sufre ninguna modificación.
     */
    @Test
    fun hu12_e1_servidorDisponibleYSesionIniciada_devuelveListaYBaseDeDatosInalterada() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        vehiculosRepository.altaVehiculo(
            crearVehiculo(sesion.usuarioId, "Seat León 1.5 TSI", TipoEnergia.COMBUSTIBLE, 6.2),
        ).getOrThrow()
        vehiculosRepository.altaVehiculo(
            crearVehiculo(sesion.usuarioId, "Tesla Model 3", TipoEnergia.ELECTRICO, 14.8),
        ).getOrThrow()
        val antes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()

        // WHEN
        val resultado = vehiculosRepository.consultarVehiculos(sesion.usuarioId)

        // THEN: se devuelve la lista con los dos vehículos registrados
        assertTrue("El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}", resultado.isSuccess)
        val vehiculos = resultado.getOrThrow()
        assertEquals(2, vehiculos.size)
        assertEquals(
            setOf("Seat León 1.5 TSI", "Tesla Model 3"),
            vehiculos.map { it.nombre }.toSet(),
        )

        // AND: la base de datos no sufre ninguna modificación
        assertEquals(antes, vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow())
    }

    /**
     * HU12-E2 (inválido):
     * GIVEN el servidor está conectado pero no tengo la sesión iniciada,
     * WHEN intento consultar la lista de vehículos,
     * THEN salta un error de autenticación ([UsuarioNoAutenticadoException])
     *      requiriendo iniciar sesión.
     */
    @Test
    fun hu12_e2_sinSesionIniciada_fallaConErrorAutenticacion() = runBlocking {
        // GIVEN: no hay sesión iniciada
        token = null
        assertNull(authRepository.sesionActual())

        // WHEN
        val resultado = vehiculosRepository.consultarVehiculos(usuarioId = "")

        // THEN
        assertTrue("La consulta debe fallar sin sesión iniciada", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba UsuarioNoAutenticadoException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is UsuarioNoAutenticadoException,
        )
    }

    /**
     * HU12-E3 (inválido):
     * GIVEN el servidor no está disponible, tengo la sesión iniciada y existe un vehículo
     *       registrado previamente en la cuenta,
     * WHEN intento consultar la lista de vehículos,
     * THEN el sistema devuelve un error de conexión y el estado del almacenamiento no cambia.
     */
    @Test
    fun hu12_e3_servidorNoDisponible_devuelveErrorYAlmacenamientoInalterado() = runBlocking {
        // GIVEN: hay un vehículo registrado en la cuenta
        val sesion = iniciarSesionDePrueba()
        vehiculosRepository.altaVehiculo(
            crearVehiculo(sesion.usuarioId, "Seat León 1.5 TSI", TipoEnergia.COMBUSTIBLE, 6.2),
        ).getOrThrow()
        val antes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()

        // AND: el servidor no está disponible (nadie escucha en esa dirección)
        val servidorCaido = VehiculosRepositoryImpl(
            remoteDataSource = VehiculosRemoteDataSource(
                supabaseUrl = "http://127.0.0.1:1",
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { token },
        )

        // WHEN
        val resultado = servidorCaido.consultarVehiculos(sesion.usuarioId)

        // THEN: debe devolver un fallo real en lugar de caer silenciosamente en cacheLocal
        assertTrue("El resultado debe ser fallido cuando el servidor no está disponible", resultado.isFailure)

        // AND: el estado del almacenamiento real no cambia
        assertEquals(antes, vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow())
    }
}
