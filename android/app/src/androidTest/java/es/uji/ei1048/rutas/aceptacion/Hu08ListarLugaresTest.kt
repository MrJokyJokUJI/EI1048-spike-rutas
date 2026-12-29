package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.LugaresRepositoryImpl
import es.uji.ei1048.rutas.domain.model.FalloConexionServidorException
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import es.uji.ei1048.rutas.domain.usecase.ConsultarLugaresUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU08: consulta de la lista de lugares de interés dados de alta (ATDD).
 *
 * Sin mocks: utiliza los repositorios reales ([AuthRepositoryImpl], [LugaresRepositoryImpl])
 * y el origen de datos real ([LugaresRemoteDataSource]) contra el backend configurado (Supabase,
 * tabla `lugar_interes`). Para simular el servidor no disponible se apunta el mismo repositorio
 * real a una dirección local en la que no escucha ningún servidor (`http://127.0.0.1:1`).
 *
 * Basadas estrictamente en el análisis de escenarios de Entrega 1:
 * - HU08-E1 (Válido): servidor conectado, sesión iniciada y lugares dados de alta (Casa y Trabajo) ->
 *   el sistema devuelve la lista completa de lugares y la base de datos se mantiene inalterada.
 * - HU08-E2 (Inválido): servidor no disponible, sesión iniciada ->
 *   el sistema devuelve un error de fallo de conexión con el servidor y la persistencia no cambia.
 */
@RunWith(AndroidJUnit4::class)
class Hu08ListarLugaresTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var lugaresRepository: LugaresRepository
    private lateinit var consultarLugares: ConsultarLugaresUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista de antes.
    private val email = "hu08.${System.currentTimeMillis()}@email.com"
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
        consultarLugares = ConsultarLugaresUseCase(lugaresRepository)
    }

    private suspend fun iniciarSesionDePrueba(): Sesion {
        val sesion = authRepository.registrar(email, password)
        token = sesion.token
        assertNotNull("La sesión debe tener token", sesion.token)
        assertNotNull("Debe existir una sesión activa", authRepository.sesionActual())
        return sesion
    }

    /**
     * HU08-E1 (Válido):
     * GIVEN el servidor está conectado, tengo la sesión iniciada y tengo dados de alta previamente
     *       los lugares Casa y Trabajo,
     * WHEN solicito consultar la lista de lugares de interés,
     * THEN el sistema devuelve la lista completa de lugares registrados (Casa y Trabajo)
     *      y la base de datos se mantiene inalterada.
     */
    @Test
    fun hu08_e1_consultaListaLugares_devuelveListaCompletaYPersistenciaInalterada() = runBlocking {
        // GIVEN: dados de alta previamente Casa y Trabajo en Supabase
        val sesion = iniciarSesionDePrueba()
        lugaresRepository.altaLugar(
            LugarInteres(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Casa",
                coordenadas = Punto(39.9864, -0.0513),
            ),
        ).getOrThrow()
        lugaresRepository.altaLugar(
            LugarInteres(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Trabajo",
                coordenadas = Punto(39.9920, -0.0680),
            ),
        ).getOrThrow()
        val antes = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()

        // WHEN
        val resultado = consultarLugares(usuarioId = sesion.usuarioId)

        // THEN
        assertTrue(
            "El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )
        val lista = resultado.getOrThrow()
        assertEquals(2, lista.size)
        assertEquals(setOf("Casa", "Trabajo"), lista.map { it.nombre }.toSet())

        // AND: persistencia inalterada
        assertEquals(antes, lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow())
    }

    /**
     * HU08-E2 (Inválido):
     * GIVEN el servidor no está disponible, tengo la sesión iniciada y existen lugares registrados
     *       previamente en la cuenta,
     * WHEN solicito consultar la lista de lugares,
     * THEN el sistema devuelve un error de fallo de conexión con el servidor y el estado de la
     *      persistencia no cambia.
     */
    @Test
    fun hu08_e2_servidorNoDisponible_devuelveErrorDeConexion() = runBlocking {
        // GIVEN: existe al menos un lugar registrado previamente en la cuenta
        val sesion = iniciarSesionDePrueba()
        lugaresRepository.altaLugar(
            LugarInteres(
                id = UUID.randomUUID().toString(),
                usuarioId = sesion.usuarioId,
                nombre = "Casa",
                coordenadas = Punto(39.9864, -0.0513),
            ),
        ).getOrThrow()
        val antes = lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow()

        // AND: el servidor no está disponible (nadie escucha en esa dirección)
        val servidorCaido = LugaresRepositoryImpl(
            remoteDataSource = LugaresRemoteDataSource(
                supabaseUrl = "http://127.0.0.1:1",
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { token },
        )

        // WHEN
        val resultado = ConsultarLugaresUseCase(servidorCaido)(usuarioId = sesion.usuarioId)

        // THEN
        assertTrue("El resultado debe ser fallido", resultado.isFailure)
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba FalloConexionServidorException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is FalloConexionServidorException,
        )

        // AND: el estado de la persistencia real no cambia
        assertEquals(antes, lugaresRepository.consultarLugares(sesion.usuarioId).getOrThrow())
    }
}
