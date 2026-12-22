package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.ors.OrsDataSource
import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.GeocodingRepositoryImpl
import es.uji.ei1048.rutas.data.repository.LugaresRepositoryImpl
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.UbicacionNoEncontradaException
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.GeocodingRepository
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import es.uji.ei1048.rutas.domain.usecase.AltaLugarPorToponimoUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas de aceptación de la HU07: Alta de lugar de interés usando su topónimo (ATDD).
 *
 * Sin mocks: se usan los repositorios reales contra el backend de pruebas
 * (Supabase para la sesión y los lugares de interés, OpenRouteService para la geocodificación).
 * Las credenciales se leen de `android/local.properties` a través de [BuildConfig].
 *
 * Basadas estrictamente en los escenarios detallados de Entrega 1:
 * - HU07-E1 (válido): topónimo «Matadero Madrid» -> se resuelven sus coordenadas,
 *   se confirma el lugar registrado y se almacena en la base de datos.
 * - HU07-E2 (inválido): topónimo inexistente «LugarInventadoXyz123» ->
 *   error de ubicación no encontrada ([UbicacionNoEncontradaException]) y la BD no cambia.
 */
@RunWith(AndroidJUnit4::class)
class Hu07AltaLugarToponimoTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var lugaresRepository: LugaresRepository
    private lateinit var geocodingRepository: GeocodingRepository
    private lateinit var altaLugarPorToponimo: AltaLugarPorToponimoUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista de antes.
    private val email = "pepito.${System.currentTimeMillis()}@email.com"
    private val password = "pepitoPassword"

    // Token de la sesión del usuario de prueba, necesario para las políticas RLS de Supabase.
    private var token: String? = null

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
        geocodingRepository = GeocodingRepositoryImpl(OrsDataSource())
        altaLugarPorToponimo = AltaLugarPorToponimoUseCase(
            geocodingRepository = geocodingRepository,
            lugaresRepository = lugaresRepository,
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
     * HU07-E1 (válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y el lugar Matadero Madrid
     *       no está dado de alta previamente,
     * WHEN busco y selecciono el topónimo Matadero Madrid y guardo el lugar,
     * THEN el sistema devuelve la confirmación del lugar registrado con sus coordenadas resueltas
     *      y se almacena en la base de datos.
     */
    @Test
    fun hu07_e1_toponimoValido_resuelveCoordenadasYPersisteLugar() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val toponimo = "Matadero Madrid"
        assertTrue(
            "El lugar no debe existir previamente",
            lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow().isEmpty(),
        )

        // WHEN
        val resultado = altaLugarPorToponimo(
            usuarioId = sesion.usuarioId,
            toponimo = toponimo,
        )

        // THEN: confirmación del lugar registrado con coordenadas resueltas (Matadero Madrid ≈ 40.3917, -3.6976)
        assertTrue(
            "El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )
        val lugar = resultado.getOrThrow()
        assertTrue("El ID del lugar debe generarse", lugar.id.isNotBlank())
        assertEquals(sesion.usuarioId, lugar.usuarioId)
        assertEquals(toponimo, lugar.nombre)
        assertTrue("Las coordenadas resueltas deben ser válidas", lugar.coordenadas.sonValidas())
        assertEquals(40.3917, lugar.coordenadas.latitud, 0.1)
        assertEquals(-3.6976, lugar.coordenadas.longitud, 0.1)
        assertEquals(false, lugar.favorito)
        assertEquals(0, lugar.visitas)

        // AND: el lugar queda almacenado en la base de datos del usuario
        val lugaresDelUsuario = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        assertEquals(1, lugaresDelUsuario.size)
        assertEquals(lugar.id, lugaresDelUsuario.first().id)
        assertEquals(lugar.nombre, lugaresDelUsuario.first().nombre)
        assertEquals(lugar.coordenadas, lugaresDelUsuario.first().coordenadas)
    }

    /**
     * HU07-E2 (inválido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y la ubicación LugarInventadoXyz123
     *       no existe previamente en la base de datos,
     * WHEN busco el topónimo inexistente LugarInventadoXyz123,
     * THEN el sistema devuelve un error de ubicación no encontrada y la base de datos
     *      no sufre modificaciones.
     */
    @Test
    fun hu07_e2_toponimoInexistente_devuelveErrorUbicacionNoEncontradaYNoModificaBD() = runBlocking {
        // GIVEN
        val sesion = iniciarSesionDePrueba()
        val toponimoInexistente = "LugarInventadoXyz123"
        val lugaresAntes = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()
        assertTrue("La lista inicial debe estar vacía", lugaresAntes.isEmpty())

        // WHEN
        val resultado = altaLugarPorToponimo(
            usuarioId = sesion.usuarioId,
            toponimo = toponimoInexistente,
        )

        // THEN: error de ubicación no encontrada
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba UbicacionNoEncontradaException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is UbicacionNoEncontradaException,
        )

        // AND: la base de datos no sufre modificaciones
        assertEquals(lugaresAntes, lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow())
    }
}
