package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.VehiculosRepositoryImpl
import es.uji.ei1048.rutas.domain.model.DatosVehiculoIncompletosException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.Vehiculo
import es.uji.ei1048.rutas.domain.model.VehiculoFactory
import es.uji.ei1048.rutas.domain.usecase.CalcularCosteUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

/**
 * Pruebas de aceptación de la HU18: coste de una ruta en coche (ATDD).
 *
 * Sin mocks: el vehículo se guarda y se lee con los repositorios reales (Supabase).
 *
 * Escenarios de la Entrega 1:
 * - HU18-E1 (válido): Coche gasolina de 5,8 l/100 km a 1,65 €/l, ruta de 74 km -> coste en euros.
 * - HU18-E2 (inválido): Coche gasolina sin consumo medio -> error pidiendo completar sus datos.
 */
@RunWith(AndroidJUnit4::class)
class Hu18CalcularCosteRutaTest {

    private val calcularCoste = CalcularCosteUseCase()

    // Ruta de Castellón de la Plana a Valencia
    private val distanciaKm = 74.0

    /**
     * HU18-E1 (válido):
     * GIVEN el servidor está conectado y el vehículo Coche gasolina tiene registrados un
     *       consumo de 5,8 l/100 km y precio de combustible de 1,65 €/l,
     * WHEN solicito ver el coste de combustible para la ruta de 74 km entre Castellón de la Plana y Valencia,
     * THEN se muestra el coste estimado en euros.
     */
    @Test
    fun hu18_e1_vehiculoConConsumoYPrecio_devuelveCosteEnEuros() = runBlocking {
        // GIVEN
        val authRepository = AuthRepositoryImpl()
        val sesion = authRepository.registrar("pepito.${System.currentTimeMillis()}@email.com", "pepitoPassword")
        assertNotNull(authRepository.sesionActual())
        val vehiculosRepository = VehiculosRepositoryImpl(
            remoteDataSource = VehiculosRemoteDataSource(
                supabaseUrl = BuildConfig.SUPABASE_URL,
                supabaseAnonKey = BuildConfig.SUPABASE_ANON_KEY,
            ),
            authTokenProvider = { sesion.token },
        )
        vehiculosRepository.altaVehiculo(
            VehiculoFactory.crear(
                usuarioId = sesion.usuarioId,
                nombre = "Coche gasolina",
                tipoEnergia = TipoEnergia.COMBUSTIBLE,
                consumo = 5.8,
                precioCarburante = 1.65,
            ),
        ).getOrThrow()
        val cocheGasolina = vehiculosRepository.consultarVehiculos(sesion.usuarioId).getOrThrow().single()

        // WHEN
        val resultado = calcularCoste(distanciaKm, cocheGasolina)

        // THEN: 74 / 100 * 5,8 * 1,65 = 7,08 €
        assertTrue("El resultado debe ser exitoso: ${resultado.exceptionOrNull()?.message}", resultado.isSuccess)
        assertEquals(7.08, resultado.getOrThrow(), 0.01)
    }

    /**
     * HU18-E2 (inválido):
     * GIVEN el servidor está conectado pero el vehículo Coche gasolina no tiene especificado su consumo medio,
     * WHEN solicito calcular el coste de la ruta de Castellón de la Plana a Valencia,
     * THEN salta un error solicitando completar la información del vehículo.
     */
    @Test
    fun hu18_e2_vehiculoSinConsumo_devuelveErrorDatosIncompletos() = runBlocking {
        // GIVEN: consumo 0 = sin especificar (la base de datos no admite guardar un vehículo así)
        val cocheGasolina = Vehiculo(
            id = UUID.randomUUID().toString(),
            usuarioId = UUID.randomUUID().toString(),
            nombre = "Coche gasolina",
            tipoEnergia = TipoEnergia.COMBUSTIBLE,
            consumo = 0.0,
            precioCarburante = 1.65,
        )

        // WHEN
        val resultado = calcularCoste(distanciaKm, cocheGasolina)

        // THEN
        val excepcion = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba DatosVehiculoIncompletosException pero fue ${excepcion?.javaClass?.simpleName}",
            excepcion is DatosVehiculoIncompletosException,
        )
        assertEquals("Complete la información del vehículo: falta el consumo medio.", excepcion?.message)
    }
}
