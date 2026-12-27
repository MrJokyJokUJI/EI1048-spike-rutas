package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.LugaresRepositoryImpl
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.ServidorNoDisponibleException
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import es.uji.ei1048.rutas.domain.usecase.RegistrarPasoPorLugaresUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU10: contador de pasos por lugar de interés (ATDD).
 *
 * Sin mocks: se usan los repositorios reales contra el backend de pruebas (Supabase).
 * Para el servidor no disponible se apunta el mismo repositorio real a una dirección
 * en la que no escucha ningún servidor, de modo que la conexión falla de verdad.
 *
 * Escenarios (servidor / lugar existe / visita registrada):
 * - HU10-E1 (válido): la ruta pasa por la Puerta de Alcalá, que está dada de alta -> se cuenta el paso.
 * - HU10-E2 (inválido): la ruta no pasa por ningún lugar dado de alta -> no se cuenta nada.
 * - HU10-E3 (inválido): servidor no disponible -> error y los contadores no cambian.
 */
@RunWith(AndroidJUnit4::class)
class Hu10ContarPasosPorLugarTest {

    private lateinit var lugaresRepository: LugaresRepository
    private lateinit var usuarioId: String

    private val puertaDeAlcala = Punto(40.4200, -3.6887)
    private val castellon = Punto(39.9864, -0.0499)

    // Ruta de Atocha a la plaza de la Independencia, que termina junto a la Puerta de Alcalá
    private val rutaPorMadrid = listOf(Punto(40.4066, -3.6892), Punto(40.4150, -3.6890), Punto(40.4201, -3.6888))

    @Before
    fun setUp() = runBlocking {
        val sesion = AuthRepositoryImpl()
            .registrar("pepito.${System.currentTimeMillis()}@email.com", "pepitoPassword")
        usuarioId = sesion.usuarioId
        lugaresRepository = LugaresRepositoryImpl()
    }

    private suspend fun darDeAlta(nombre: String, coordenadas: Punto) {
        lugaresRepository.altaLugar(
            LugarInteres(UUID.randomUUID().toString(), usuarioId, nombre, coordenadas),
        ).getOrThrow()
    }

    private suspend fun visitas(): Map<String, Int> =
        lugaresRepository.consultarLugares(usuarioId).getOrThrow().associate { it.nombre to it.visitas }

    /**
     * HU10-E1 (válido):
     * GIVEN el servidor está conectado y los lugares Puerta de Alcalá y Castellón están dados de alta,
     * WHEN realizo dos veces una ruta que pasa por la Puerta de Alcalá,
     * THEN se cuentan dos pasos por la Puerta de Alcalá y ninguno por Castellón.
     */
    @Test
    fun hu10_e1_rutaPasaPorLugar_seCuentaElPaso() = runBlocking {
        // GIVEN
        darDeAlta("Puerta de Alcalá", puertaDeAlcala)
        darDeAlta("Castellón", castellon)
        val registrarPaso = RegistrarPasoPorLugaresUseCase(lugaresRepository)

        // WHEN
        registrarPaso(usuarioId, rutaPorMadrid).getOrThrow()
        val lugares = registrarPaso(usuarioId, rutaPorMadrid).getOrThrow()

        // THEN
        assertEquals(listOf("Puerta de Alcalá"), lugares.map { it.nombre })
        assertEquals(mapOf("Puerta de Alcalá" to 2, "Castellón" to 0), visitas())
    }

    /**
     * HU10-E2 (inválido):
     * GIVEN el servidor está conectado y la Puerta de Alcalá no está dada de alta,
     * WHEN realizo una ruta que pasa por la Puerta de Alcalá,
     * THEN no se registra ninguna visita.
     */
    @Test
    fun hu10_e2_lugarNoDadoDeAlta_noSeCuentaNada() = runBlocking {
        // GIVEN
        darDeAlta("Castellón", castellon)

        // WHEN
        val lugares = RegistrarPasoPorLugaresUseCase(lugaresRepository)(usuarioId, rutaPorMadrid).getOrThrow()

        // THEN
        assertTrue(lugares.isEmpty())
        assertEquals(mapOf("Castellón" to 0), visitas())
    }

    /**
     * HU10-E3 (inválido):
     * GIVEN el servidor no está disponible y la Puerta de Alcalá está dada de alta,
     * WHEN realizo una ruta que pasa por la Puerta de Alcalá,
     * THEN salta un error y la visita no se guarda.
     */
    @Test
    fun hu10_e3_servidorNoDisponible_devuelveErrorYNoCuenta() = runBlocking {
        // GIVEN
        darDeAlta("Puerta de Alcalá", puertaDeAlcala)
        val servidorCaido = LugaresRepositoryImpl(
            LugaresRemoteDataSource(
                supabaseUrl = "http://127.0.0.1:1",
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
        )

        // WHEN
        val resultado = RegistrarPasoPorLugaresUseCase(servidorCaido)(usuarioId, rutaPorMadrid)

        // THEN
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba ServidorNoDisponibleException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is ServidorNoDisponibleException,
        )
        assertEquals(mapOf("Puerta de Alcalá" to 0), visitas())
    }
}
