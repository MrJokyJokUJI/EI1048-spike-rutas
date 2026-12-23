package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.ors.OrsDataSource
import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.RutasRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.CalculoRutaRepositoryImpl
import es.uji.ei1048.rutas.data.repository.LugaresRepositoryImpl
import es.uji.ei1048.rutas.data.repository.RutasRepositoryImpl
import es.uji.ei1048.rutas.domain.model.CriterioOptimizacionNoEspecificadoException
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Modo
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.TipoRuta
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.CalculoRutaRepository
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import es.uji.ei1048.rutas.domain.usecase.SeleccionarTipoRutaUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU20: obtener la ruta más rápida/corta/económica entre dos puntos (ATDD).
 *
 * Sin mocks: se usan los repositorios reales contra el backend de pruebas
 * (Supabase para la sesión y la persistencia de lugares/rutas, OpenRouteService para el cálculo).
 * Las credenciales se leen de `android/local.properties` a través de [BuildConfig].
 *
 * Basadas estrictamente en los escenarios detallados de Entrega 1:
 * - HU20-E1 (válido): puntos Atocha y Puerta de Alcalá con criterio «más rápida» ->
 *   calcula y devuelve la ruta óptima según el criterio «más rápida» sin alterar la base de datos.
 * - HU20-E2 (inválido): puntos Atocha y Puerta de Alcalá sin definir criterio de optimización ->
 *   devuelve error de criterio de optimización no especificado y la base de datos permanece inalterada.
 */
@RunWith(AndroidJUnit4::class)
class Hu20RutaOptimaTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var lugaresRepository: LugaresRepository
    private lateinit var rutasRepository: RutasRepository
    private lateinit var calculoRutaRepository: CalculoRutaRepository
    private lateinit var seleccionarTipoRuta: SeleccionarTipoRutaUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista de antes.
    private val email = "hu20.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase.
    private var token: String? = null

    private val atocha = Punto(latitud = 40.4066, longitud = -3.6892)
    private val puertaDeAlcala = Punto(latitud = 40.4200, longitud = -3.6887)

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        lugaresRepository = LugaresRepositoryImpl(
            remoteDataSource = LugaresRemoteDataSource(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { token },
        )
        rutasRepository = RutasRepositoryImpl(
            remoteDataSource = RutasRemoteDataSource(),
            authTokenProvider = { token },
        )
        calculoRutaRepository = CalculoRutaRepositoryImpl(OrsDataSource())
        seleccionarTipoRuta = SeleccionarTipoRutaUseCase(calculoRutaRepository)
    }

    private suspend fun iniciarSesionConPuntosSeleccionados(): Triple<Sesion, LugarInteres, LugarInteres> {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull("La sesión debe tener token", sesion.token)
        assertNotNull("Debe existir una sesión activa", authRepository.sesionActual())

        val origen = lugaresRepository.altaLugar(
            LugarInteres(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Atocha",
                coordenadas = atocha,
            ),
        ).getOrThrow()

        val destino = lugaresRepository.altaLugar(
            LugarInteres(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Puerta de Alcalá",
                coordenadas = puertaDeAlcala,
            ),
        ).getOrThrow()

        return Triple(sesion, origen, destino)
    }

    /**
     * HU20-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y he seleccionado previamente
     *       los puntos Atocha y Puerta de Alcalá en el mapa,
     * WHEN solicito la ruta óptima entre Atocha y Puerta de Alcalá usando el criterio más rápida,
     * THEN el sistema calcula y devuelve la ruta óptima según el criterio «más rápida»
     *      y no altera el estado de la base de datos.
     */
    @Test
    fun hu20_e1_criterioMasRapida_devuelveRutaOptimaYNoAlteraBD() = runBlocking {
        // GIVEN
        val (sesion, origen, destino) = iniciarSesionConPuntosSeleccionados()
        val lugaresAntes = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        val rutasAntes = rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow()

        // WHEN
        val resultado = seleccionarTipoRuta(
            origen = origen,
            destino = destino,
            modo = Modo.COCHE,
            tipoRuta = TipoRuta.RAPIDA,
        )

        // THEN: calcula y devuelve la ruta óptima según el criterio «más rápida»
        assertTrue(
            "El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )
        val ruta = resultado.getOrThrow()
        assertTrue("La geometría debe tener al menos dos puntos", ruta.puntos.size >= 2)
        assertTrue("La distancia debe ser mayor que cero", ruta.distanciaKm > 0.0)
        assertTrue("La duración debe ser mayor que cero", ruta.duracionMin > 0.0)
        assertEquals(TipoRuta.RAPIDA, ruta.tipoRuta)
        assertEquals(atocha.latitud, ruta.puntos.first().latitud, 0.05)
        assertEquals(atocha.longitud, ruta.puntos.first().longitud, 0.05)
        assertEquals(puertaDeAlcala.latitud, ruta.puntos.last().latitud, 0.05)
        assertEquals(puertaDeAlcala.longitud, ruta.puntos.last().longitud, 0.05)

        // AND: la base de datos no sufre modificaciones
        assertEquals(lugaresAntes, lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow())
        assertEquals(rutasAntes, rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow())
    }

    /**
     * HU20-E2 (inválido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y he seleccionado previamente
     *       los puntos Atocha y Puerta de Alcalá sin definir ningún criterio de optimización,
     * WHEN solicito calcular la ruta sin marcar un criterio,
     * THEN el sistema devuelve un error de criterio de optimización no especificado
     *      y la base de datos permanece inalterada.
     */
    @Test
    fun hu20_e2_sinCriterioOptimizacion_devuelveErrorYNoAlteraBD() = runBlocking {
        // GIVEN
        val (sesion, origen, destino) = iniciarSesionConPuntosSeleccionados()
        val lugaresAntes = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        val rutasAntes = rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow()

        // WHEN: no se especifica criterio de optimización (tipoRuta = null)
        val resultado = seleccionarTipoRuta(
            origen = origen,
            destino = destino,
            modo = Modo.COCHE,
            tipoRuta = null,
        )

        // THEN: error de criterio de optimización no especificado
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion: Throwable? = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba CriterioOptimizacionNoEspecificadoException pero fue ${excepcion?.let { it::class.simpleName }}",
            excepcion is CriterioOptimizacionNoEspecificadoException,
        )

        // AND: la base de datos permanece inalterada
        assertEquals(lugaresAntes, lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow())
        assertEquals(rutasAntes, rutasRepository.consultarRutasGuardadas(sesion.usuarioId).getOrThrow())
    }
}
