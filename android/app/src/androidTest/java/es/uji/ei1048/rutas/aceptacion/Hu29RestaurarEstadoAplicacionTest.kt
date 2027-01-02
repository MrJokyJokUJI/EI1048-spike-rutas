package es.uji.ei1048.rutas.aceptacion

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.local.AuthLocalDataSource
import es.uji.ei1048.rutas.data.local.PreferenciasLocalDataSource
import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.RutasRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.LugaresRepositoryImpl
import es.uji.ei1048.rutas.data.repository.PreferenciasRepositoryImpl
import es.uji.ei1048.rutas.data.repository.RutasRepositoryImpl
import es.uji.ei1048.rutas.data.repository.VehiculosRepositoryImpl
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Preferencias
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaGuardada
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import es.uji.ei1048.rutas.domain.repository.PreferenciasRepository
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU29: restaurar los contenidos y el aspecto de la aplicación
 * cada vez que se inicia, idénticos a como estaban la última vez que se cerró (ATDD).
 *
 * Sin mocks: se construyen instancias **reales** de todos los repositorios y orígenes de datos
 * ([AuthRepositoryImpl], [VehiculosRepositoryImpl], [LugaresRepositoryImpl],
 * [RutasRepositoryImpl] contra Supabase; [PreferenciasRepositoryImpl] sobre
 * [PreferenciasLocalDataSource] con el DataStore real del dispositivo). El reinicio de la
 * aplicación se simula descartando todas las instancias en memoria y creando un contenedor
 * nuevo, tal como haría [es.uji.ei1048.rutas.App] tras cerrar y volver a abrir el proceso.
 * Para simular que el servidor no está disponible se apunta el origen de datos real a una
 * dirección local en la que no escucha ningún servidor (`http://127.0.0.1:1`).
 *
 * Contrato seguido (de `ARQUITECTURA.md`, R6 – persistencia):
 * - `AuthRepositoryImpl()` sin argumentos restaura del almacenamiento persistente del dispositivo
 *   la [Sesion] activa al iniciar un nuevo proceso: `sesionActual()` devuelve la misma sesión
 *   (mismo `usuarioId`, `email` y `token`) sin volver a registrar ni iniciar sesión;
 *   `cerrarSesion()` borra esa persistencia.
 * - Las entidades (vehículos, lugares, rutas guardadas y sus marcas de favorito) viven en
 *   Supabase y se recuperan con el token de la sesión restaurada mediante las políticas RLS.
 * - `PreferenciasRepository` (puerto en `domain/repository`), implementado por
 *   `PreferenciasRepositoryImpl(localDataSource = PreferenciasLocalDataSource(context))`,
 *   expone `suspend fun obtenerPreferencias(usuarioId: String): Result<Preferencias>` y
 *   `suspend fun guardarPreferencias(preferencias: Preferencias): Result<Unit>`, donde
 *   `Preferencias` contiene `usuarioId`, `temaOscuro`, `vehiculoPorDefectoId` y
 *   `tipoRutaPorDefecto`. El aspecto (tema claro/oscuro) y los valores por defecto se guardan
 *   en DataStore y sobreviven al cierre de la aplicación y a un fallo de red.
 *
 * Escenarios:
 * - HU29-E1 (válido): Servidor = Sí | Sesión iniciada = Sí -> al reabrir la app se restauran
 *   la sesión, los contenidos (con favoritos) y el aspecto (tema y preferencias) idénticos.
 * - HU29-E2 (inválido): Servidor = Sí | Sesión cerrada antes de salir -> al reabrir no se
 *   restaura la sesión ni los contenidos privados del usuario anterior; el aspecto local
 *   configurado se conserva.
 * - HU29-E3 (inválido): Servidor = No al reabrir -> la sesión persistida y el aspecto local
 *   se conservan, y la carga de contenidos remotos devuelve [ServidorNoDisponibleException]
 *   sin alterar la configuración local.
 */
@RunWith(AndroidJUnit4::class)
class Hu29RestaurarEstadoAplicacionTest {

    private lateinit var context: Context
    private lateinit var authRepository: AuthRepository
    private lateinit var vehiculosRepository: VehiculosRepository
    private lateinit var lugaresRepository: LugaresRepository
    private lateinit var rutasRepository: RutasRepository
    private lateinit var preferenciasRepository: PreferenciasRepository

    // Email distinto en cada ejecución para que el usuario de prueba no exista previamente
    private val email = "hu29.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase
    private var token: String? = null
    private var usuarioIdCreado: String? = null

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        authRepository = AuthRepositoryImpl()
        vehiculosRepository = repositorioVehiculosEn(BuildConfig.SUPABASE_URL) { token }
        lugaresRepository = repositorioLugaresEn(BuildConfig.SUPABASE_URL) { token }
        rutasRepository = repositorioRutasEn(BuildConfig.SUPABASE_URL) { token }
        preferenciasRepository = PreferenciasRepositoryImpl(PreferenciasLocalDataSource(context))
    }

    private fun repositorioVehiculosEn(
        url: String,
        proveedorToken: () -> String?,
    ): VehiculosRepository = VehiculosRepositoryImpl(
        remoteDataSource = VehiculosRemoteDataSource(
            supabaseUrl = url,
            supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
        ),
        authTokenProvider = proveedorToken,
    )

    private fun repositorioLugaresEn(
        url: String,
        proveedorToken: () -> String?,
    ): LugaresRepository = LugaresRepositoryImpl(
        remoteDataSource = LugaresRemoteDataSource(
            supabaseUrl = url,
            supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
        ),
        authTokenProvider = proveedorToken,
    )

    private fun repositorioRutasEn(
        url: String,
        proveedorToken: () -> String?,
    ): RutasRepository = RutasRepositoryImpl(
        remoteDataSource = RutasRemoteDataSource(
            supabaseUrl = url,
            supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
        ),
        authTokenProvider = proveedorToken,
    )

    /** Construye un contenedor nuevo como el que crea la app al arrancar un nuevo proceso. */
    private suspend fun reiniciarAplicacion(supabaseUrl: String = BuildConfig.SUPABASE_URL): AplicacionReiniciada {
        val authReiniciada = AuthRepositoryImpl()
        val sesionReiniciada = authReiniciada.sesionActual()
        val tokenReiniciado = sesionReiniciada?.token
        val proveedorToken: () -> String? = { tokenReiniciado }
        return AplicacionReiniciada(
            auth = authReiniciada,
            sesion = sesionReiniciada,
            vehiculos = repositorioVehiculosEn(supabaseUrl, proveedorToken),
            lugares = repositorioLugaresEn(supabaseUrl, proveedorToken),
            rutas = repositorioRutasEn(supabaseUrl, proveedorToken),
            preferencias = PreferenciasRepositoryImpl(PreferenciasLocalDataSource(context)),
        )
    }

    private class AplicacionReiniciada(
        val auth: AuthRepository,
        val sesion: Sesion?,
        val vehiculos: VehiculosRepository,
        val lugares: LugaresRepository,
        val rutas: RutasRepository,
        val preferencias: PreferenciasRepository,
    )

    /** Limpia el estado local persistido para no afectar a otras pruebas del mismo proceso. */
    @After
    fun tearDown() = runBlocking {
        AuthLocalDataSource(context).borrar()
        usuarioIdCreado?.let { PreferenciasLocalDataSource(context).borrar(it) }
    }

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        usuarioIdCreado = sesion.usuarioId
        assertNotNull("La sesión debe tener token", sesion.token)
        assertNotNull("Debe existir una sesión activa", authRepository.sesionActual())
        return sesion
    }

    private suspend fun configurarContenidosYAspecto(sesion: Sesion): Vehiculo {
        val vehiculo = vehiculosRepository.altaVehiculo(
            Vehiculo(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Seat León 1.5 TSI",
                tipoEnergia = TipoEnergia.COMBUSTIBLE,
                consumo = 6.2,
                favorito = true,
            ),
        ).getOrThrow()
        lugaresRepository.altaLugar(
            LugarInteres(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Matadero Madrid",
                coordenadas = Punto(40.3916, -3.6976),
                favorito = true,
            ),
        ).getOrThrow()
        rutasRepository.guardarRuta(
            RutaGuardada(
                usuarioId = sesion.usuarioId,
                origen = "Castellón",
                destino = "Valencia",
                modo = "COCHE",
                distanciaKm = 74.0,
                duracionMin = 55.0,
                trayecto = listOf(Punto(39.9864, -0.0499), Punto(39.4699, -0.3763)),
            ),
        ).getOrThrow()
        preferenciasRepository.guardarPreferencias(
            Preferencias(
                usuarioId = sesion.usuarioId,
                temaOscuro = true,
                vehiculoPorDefectoId = vehiculo.id,
                tipoRutaPorDefecto = "RAPIDA",
            ),
        ).getOrThrow()
        return vehiculo
    }

    /**
     * HU29-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y he configurado mis vehículos,
     *       lugares, rutas guardadas, favoritos y el aspecto (tema oscuro y vehículo por defecto),
     * WHEN cierro y vuelvo a abrir la aplicación (nuevo contenedor de dependencias),
     * THEN la sesión sigue activa y se restauran exactamente los mismos contenidos y el mismo
     *      aspecto que tenía antes de cerrarla.
     */
    @Test
    fun hu29_e1_conSesionIniciada_restauraContenidosYAspectoAlReabrir() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val vehiculo = configurarContenidosYAspecto(sesion)
        val vehiculosAntes = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow()
        val lugaresAntes = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        val rutasAntes = rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow()
        val preferenciasAntes = preferenciasRepository.obtenerPreferencias(sesion.usuarioId).getOrThrow()

        // WHEN: se descarta todo el estado en memoria y arranca una instancia nueva de la app
        val appReiniciada = reiniciarAplicacion()

        // THEN: la sesión persistida se restaura sin volver a autenticarse
        assertEquals(sesion, appReiniciada.sesion)
        assertEquals(sesion.usuarioId, appReiniciada.auth.sesionActual()?.usuarioId)

        // AND: los contenidos (incluidos los favoritos) son idénticos a los del último cierre
        assertEquals(vehiculosAntes, appReiniciada.vehiculos.consultarVehiculos(sesion.usuarioId).getOrThrow())
        assertEquals(lugaresAntes, appReiniciada.lugares.consultarLugares(sesion.usuarioId).getOrThrow())
        assertEquals(rutasAntes, appReiniciada.rutas.consultarRutasGuardadas(sesion.usuarioId).getOrThrow())
        assertTrue(
            "El favorito del vehículo debe conservarse tras reabrir",
            appReiniciada.vehiculos.consultarVehiculos(sesion.usuarioId).getOrThrow().single { it.id == vehiculo.id }.favorito,
        )
        assertTrue(
            "El favorito del lugar debe conservarse tras reabrir",
            appReiniciada.lugares.consultarLugares(sesion.usuarioId).getOrThrow().single().favorito,
        )

        // AND: el aspecto (tema y preferencias) es idéntico al del último cierre
        assertEquals(preferenciasAntes, appReiniciada.preferencias.obtenerPreferencias(sesion.usuarioId).getOrThrow())
        assertTrue(appReiniciada.preferencias.obtenerPreferencias(sesion.usuarioId).getOrThrow().temaOscuro)
        assertEquals(vehiculo.id, appReiniciada.preferencias.obtenerPreferencias(sesion.usuarioId).getOrThrow().vehiculoPorDefectoId)
    }

    /**
     * HU29-E2 (inválido):
     * GIVEN el servidor está conectado y el usuario cerró sesión antes de cerrar la aplicación,
     *       tenía configurado el tema oscuro,
     * WHEN vuelvo a abrir la aplicación,
     * THEN no se restaura ninguna sesión ni se muestran los contenidos privados del usuario
     *      anterior, pero se conserva el aspecto configurado localmente.
     */
    @Test
    fun hu29_e2_sesionCerradaAlSalir_noRestauraSesionNiContenidosPeroConservaAspecto() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        configurarContenidosYAspecto(sesion)
        authRepository.cerrarSesion()
        token = null
        assertNull(authRepository.sesionActual())

        // WHEN
        val appReiniciada = reiniciarAplicacion()

        // THEN: no hay sesión activa al arrancar, por lo que no se cargan contenidos privados
        assertNull("No debe restaurarse la sesión cerrada", appReiniciada.sesion)
        assertNull(appReiniciada.auth.sesionActual())

        // AND: el aspecto local permanece idéntico
        val preferencias = appReiniciada.preferencias.obtenerPreferencias(sesion.usuarioId).getOrThrow()
        assertTrue("El tema oscuro debe conservarse tras cerrar sesión", preferencias.temaOscuro)
    }

    /**
     * HU29-E3 (inválido):
     * GIVEN el usuario cerró la aplicación con sesión iniciada, contenidos y tema oscuro,
     *       y al volver a abrirla el servidor no está disponible,
     * WHEN la aplicación intenta cargar los contenidos del usuario,
     * THEN se informa del fallo con [ServidorNoDisponibleException] y se conservan intactos
     *      la sesión persistida y el aspecto local (no se pierde la configuración).
     */
    @Test
    fun hu29_e3_servidorNoDisponibleAlReabrir_conservaSesionYAspectoYInformaError() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val vehiculo = configurarContenidosYAspecto(sesion)
        val preferenciasAntes = preferenciasRepository.obtenerPreferencias(sesion.usuarioId).getOrThrow()

        // WHEN: la app arranca con el servidor caído e intenta recuperar los contenidos
        val appReiniciada = reiniciarAplicacion(supabaseUrl = "http://127.0.0.1:1")
        val resultado = appReiniciada.rutas.consultarRutasGuardadas(sesion.usuarioId)

        // THEN: se informa del fallo sin ocultarlo con datos en memoria
        assertTrue("La carga de contenidos debe fallar sin servidor", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is ServidorNoDisponibleException,
        )

        // AND: la sesión y el aspecto persistidos no se alteran
        assertEquals(sesion, appReiniciada.sesion)
        assertEquals(preferenciasAntes, appReiniciada.preferencias.obtenerPreferencias(sesion.usuarioId).getOrThrow())
        assertEquals(vehiculo.id, appReiniciada.preferencias.obtenerPreferencias(sesion.usuarioId).getOrThrow().vehiculoPorDefectoId)
    }
}
