package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.combustible.PrecioCarburanteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.PrecioCarburanteRepositoryImpl
import es.uji.ei1048.rutas.data.repository.VehiculosRepositoryImpl
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoFactory
import es.uji.ei1048.rutas.domain.model.VehiculoNoEncontradoException
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.PrecioCarburanteRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import es.uji.ei1048.rutas.domain.usecase.ActualizarPrecioCarburanteUseCase
import es.uji.ei1048.rutas.domain.usecase.ConsultarPrecioCarburanteUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU16: consultar el precio del carburante utilizado por mi vehículo
 * para calcular el coste estimado de mis rutas (ATDD).
 *
 * Sin mocks: se usan los repositorios reales ([AuthRepositoryImpl], [VehiculosRepositoryImpl],
 * [PrecioCarburanteRepositoryImpl]) y los orígenes de datos reales ([VehiculosRemoteDataSource]
 * contra Supabase y [PrecioCarburanteDataSource] contra la API externa de precios con OkHttp).
 * Las credenciales se leen de `android/local.properties` (`combustible.url` y `combustible.api-key`)
 * a través de [BuildConfig.COMBUSTIBLE_URL] y [BuildConfig.COMBUSTIBLE_API_KEY].
 * Para simular que la API externa no responde se apunta el mismo origen de datos real a una
 * dirección local en la que no escucha ningún servidor (`http://127.0.0.1:1`).
 *
 * Contrato seguido (de `ARQUITECTURA.md`):
 * - `PrecioCarburanteRepository` (puerto en `domain/repository`):
 *   `suspend fun obtenerPrecio(tipoEnergia: TipoEnergia): Result<Double>` (€/l para `COMBUSTIBLE`,
 *   €/kWh para `ELECTRICO`).
 * - `PrecioCarburanteDataSource` en `data/remote/combustible`, con constructor
 *   `(client: OkHttpClient = OkHttpClient(), apiKey: String = BuildConfig.COMBUSTIBLE_API_KEY,
 *   baseUrl: String = BuildConfig.COMBUSTIBLE_URL)`; `PrecioCarburanteRepositoryImpl` en
 *   `data/repository`, con constructor `(dataSource: PrecioCarburanteDataSource = PrecioCarburanteDataSource())`
 *   y que traduce los fallos de red a [ServidorNoDisponibleException].
 * - `ConsultarPrecioCarburanteUseCase(vehiculosRepository)` con
 *   `suspend operator fun invoke(usuarioId: String, vehiculoId: String): Result<Double>`:
 *   lee el último precio guardado en `vehiculo.precio_carburante` sin llamar a la API externa
 *   y sin modificar la BD.
 * - `ActualizarPrecioCarburanteUseCase(vehiculosRepository, precioCarburanteRepository)` con
 *   `suspend operator fun invoke(usuarioId: String, vehiculoId: String): Result<Double>`:
 *   obtiene el precio vigente en la API externa para el tipo de energía del vehículo, lo persiste
 *   en `vehiculo.precio_carburante` y lo devuelve. Si la API falla, devuelve
 *   [ServidorNoDisponibleException] (se informa en la UI) y conserva el último precio guardado.
 * - Persistencia adicional requerida en `VehiculosRepository` (y `VehiculosRemoteDataSource`):
 *   `suspend fun actualizarPrecioCarburante(usuarioId: String, vehiculoId: String, precio: Double): Result<Vehiculo>`,
 *   que devuelve `VehiculoNoEncontradoException` si el vehículo no existe o no pertenece al usuario
 *   y `ServidorNoDisponibleException` si Supabase no responde.
 *
 * Escenarios:
 * - HU16-E1 (válido): Servidor = Sí | API carburante = Sí | Vehículo registrado = Sí ->
 *   devuelve el precio vigente (> 0), lo guarda en `vehiculo.precio_carburante` y permite
 *   consultarlo después.
 * - HU16-E2 (válido): Vehículo con último precio guardado -> devuelve ese último precio
 *   guardado sin modificar la base de datos.
 * - HU16-E3 (inválido): Servidor = Sí | API carburante = No | Vehículo registrado = Sí ->
 *   error de servidor no disponible ([ServidorNoDisponibleException]) (se informa en la UI)
 *   y se conserva intacto el último precio guardado en la BD.
 * - HU16-E4 (inválido): Servidor = Sí | Vehículo registrado = No ->
 *   error de vehículo no encontrado ([VehiculoNoEncontradoException]) y la BD no cambia.
 */
@RunWith(AndroidJUnit4::class)
class Hu16ConsultarPrecioCarburanteTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var vehiculosRepository: VehiculosRepository
    private lateinit var precioCarburanteRepository: PrecioCarburanteRepository
    private lateinit var consultarPrecioCarburante: ConsultarPrecioCarburanteUseCase
    private lateinit var actualizarPrecioCarburante: ActualizarPrecioCarburanteUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista previamente
    private val email = "hu16.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase
    private var token: String? = null

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        vehiculosRepository = repositorioVehiculosEn(BuildConfig.SUPABASE_URL)
        precioCarburanteRepository = PrecioCarburanteRepositoryImpl()
        consultarPrecioCarburante = ConsultarPrecioCarburanteUseCase(vehiculosRepository)
        actualizarPrecioCarburante = ActualizarPrecioCarburanteUseCase(
            vehiculosRepository = vehiculosRepository,
            precioCarburanteRepository = precioCarburanteRepository,
        )
    }

    private fun repositorioVehiculosEn(url: String) = VehiculosRepositoryImpl(
        remoteDataSource = VehiculosRemoteDataSource(
            supabaseUrl = url,
            supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
        ),
        authTokenProvider = { token },
    )

    private fun repositorioCarburanteEn(baseUrl: String) = PrecioCarburanteRepositoryImpl(
        dataSource = PrecioCarburanteDataSource(
            apiKey = BuildConfig.COMBUSTIBLE_API_KEY,
            baseUrl = baseUrl,
        ),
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
        precioCarburante: Double? = null,
    ): Vehiculo = vehiculosRepository.altaVehiculo(
        VehiculoFactory.crear(
            usuarioId = usuarioId,
            nombre = "SEAT Ibiza 2020",
            tipoEnergia = TipoEnergia.COMBUSTIBLE,
            consumo = 5.8,
            precioCarburante = precioCarburante,
        ),
    ).getOrThrow()

    /**
     * HU16-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y tengo registrado el vehículo
     *       «SEAT Ibiza 2020» de combustible sin precio guardado todavía,
     * WHEN solicito consultar el precio del carburante de mi vehículo desde la API externa,
     * THEN el sistema devuelve un precio vigente mayor que cero (€/l), lo guarda en
     *      `vehiculo.precio_carburante` y puedo consultarlo posteriormente para el coste estimado.
     */
    @Test
    fun hu16_e1_vehiculoRegistradoYApiDisponible_devuelvePrecioYPersisteUltimoPrecio() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val vehiculo = registrarVehiculo(sesion.usuarioId, precioCarburante = null)
        assertEquals(
            null,
            vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
                .single { it.id == vehiculo.id }.precioCarburante,
        )

        // WHEN: se actualiza desde la API externa real y se consulta el precio del vehículo
        val resultadoActualizar = actualizarPrecioCarburante(sesion.usuarioId, vehiculo.id)

        // THEN: devuelve un precio válido de carburante (€/l)
        assertTrue(
            "El resultado debe ser exitoso: ${resultadoActualizar.exceptionOrNull()?.message}",
            resultadoActualizar.isSuccess,
        )
        val precio = resultadoActualizar.getOrThrow()
        assertTrue("El precio del carburante debe ser finito y mayor que cero", precio.isFinite() && precio > 0.0)

        // AND: queda persistido en `vehiculo.precio_carburante` en la base de datos
        val vehiculoPersistido = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
            .single { it.id == vehiculo.id }
        assertNotNull("El precio debe haberse guardado en la BD", vehiculoPersistido.precioCarburante)
        assertEquals(precio, vehiculoPersistido.precioCarburante!!, 0.001)
        assertEquals(vehiculo.consumo, vehiculoPersistido.consumo, 0.001)
        assertEquals(vehiculo.nombre, vehiculoPersistido.nombre)

        // AND: la consulta del último precio guardado devuelve el precio persistido
        val resultadoConsulta = consultarPrecioCarburante(sesion.usuarioId, vehiculo.id)
        assertTrue(
            "La consulta debe ser exitosa: ${resultadoConsulta.exceptionOrNull()?.message}",
            resultadoConsulta.isSuccess,
        )
        assertEquals(precio, resultadoConsulta.getOrThrow(), 0.001)
    }

    /**
     * HU16-E2 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y mi vehículo «SEAT Ibiza 2020»
     *       ya tiene guardado un último precio de carburante de 1,65 €/l,
     * WHEN consulto el precio del carburante guardado de mi vehículo,
     * THEN el sistema devuelve 1,65 €/l y la base de datos no sufre ninguna modificación.
     */
    @Test
    fun hu16_e2_ultimoPrecioGuardado_devuelvePrecioSinAlterarBD() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val vehiculo = registrarVehiculo(sesion.usuarioId, precioCarburante = 1.65)
        val antes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()

        // WHEN
        val resultado = consultarPrecioCarburante(sesion.usuarioId, vehiculo.id)

        // THEN: devuelve el último precio guardado
        assertTrue(
            "El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )
        assertEquals(1.65, resultado.getOrThrow(), 0.001)

        // AND: la base de datos no sufre ninguna modificación
        assertEquals(antes, vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow())
    }

    /**
     * HU16-E3 (inválido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada, mi vehículo tiene un último
     *       precio guardado de 1,65 €/l y la API externa de carburantes no está disponible,
     * WHEN intento actualizar el precio del carburante desde la API externa,
     * THEN el sistema devuelve [ServidorNoDisponibleException] (para informar en la UI) y conserva
     *      en la base de datos el último precio guardado (1,65 €/l).
     */
    @Test
    fun hu16_e3_apiCarburanteNoDisponible_devuelveErrorYConservaUltimoPrecioGuardado() = runBlocking {
        // GIVEN: vehículo con último precio conocido y API externa apuntando a un puerto sin servidor
        val sesion = iniciarSesionDePrueba()
        val vehiculo = registrarVehiculo(sesion.usuarioId, precioCarburante = 1.65)
        val antes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
        val actualizarConApiCaida = ActualizarPrecioCarburanteUseCase(
            vehiculosRepository = vehiculosRepository,
            precioCarburanteRepository = repositorioCarburanteEn("http://127.0.0.1:1"),
        )

        // WHEN
        val resultado = actualizarConApiCaida(sesion.usuarioId, vehiculo.id)

        // THEN: se informa del fallo con ServidorNoDisponibleException
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is ServidorNoDisponibleException,
        )
        assertEquals("Servidor no disponible", excepcion?.message)

        // AND: se conserva el último precio guardado (la BD no cambia y se sigue pudiendo consultar 1,65)
        val despues = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
        assertEquals(antes, despues)
        val precioConservado = consultarPrecioCarburante(sesion.usuarioId, vehiculo.id).getOrThrow()
        assertEquals(1.65, precioConservado, 0.001)
    }

    /**
     * HU16-E4 (inválido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el vehículo consultado
     *       no existe en mi cuenta,
     * WHEN intento consultar o actualizar el precio del carburante de ese vehículo,
     * THEN el sistema devuelve [VehiculoNoEncontradoException] y la base de datos no cambia.
     */
    @Test
    fun hu16_e4_vehiculoInexistente_devuelveErrorYNoAlteraBD() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        registrarVehiculo(sesion.usuarioId, precioCarburante = 1.65)
        val antes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
        val vehiculoInexistenteId = UUID.randomUUID().toString()

        // WHEN
        val resultadoConsulta = consultarPrecioCarburante(sesion.usuarioId, vehiculoInexistenteId)
        val resultadoActualizar = actualizarPrecioCarburante(sesion.usuarioId, vehiculoInexistenteId)

        // THEN
        for (resultado in listOf(resultadoConsulta, resultadoActualizar)) {
            assertTrue("El resultado debe ser fallido", resultado.isFailure)
            val excepcion = resultado.exceptionOrNull()
            assertTrue(
                "Se esperaba VehiculoNoEncontradoException pero fue ${excepcion?.javaClass?.simpleName}",
                excepcion is VehiculoNoEncontradoException,
            )
        }

        // AND: la base de datos no cambia
        assertEquals(antes, vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow())
    }
}
