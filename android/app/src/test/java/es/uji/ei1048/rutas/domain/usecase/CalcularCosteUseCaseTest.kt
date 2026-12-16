package es.uji.ei1048.rutas.domain.usecase

import es.uji.ei1048.rutas.domain.model.DatosVehiculoIncompletosException
import es.uji.ei1048.rutas.domain.model.DistanciaInvalidaException
import es.uji.ei1048.rutas.domain.model.PrecioCarburanteInvalidoException
import es.uji.ei1048.rutas.domain.model.TipoEnergia
import es.uji.ei1048.rutas.domain.model.Vehiculo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcularCosteUseCaseTest {

    private val calcularCoste = CalcularCosteUseCase()

    private val gasolina = Vehiculo(
        id = "v1", usuarioId = "usuario-1", nombre = "Coche gasolina",
        tipoEnergia = TipoEnergia.COMBUSTIBLE, consumo = 5.8, precioCarburante = 1.65,
    )
    private val electrico = gasolina.copy(
        nombre = "Coche eléctrico", tipoEnergia = TipoEnergia.ELECTRICO, consumo = 15.0, precioCarburante = 0.30,
    )

    @Test
    fun `coche de gasolina usa litros y precio guardado`() = runBlocking {
        assertEquals(7.0818, calcularCoste(74.0, gasolina).getOrThrow(), 0.0001)
    }

    @Test
    fun `coche electrico usa kWh y precio guardado`() = runBlocking {
        assertEquals(4.5, calcularCoste(100.0, electrico).getOrThrow(), 0.0001)
    }

    @Test
    fun `sin precio guardado usa el de su tipo de energia`() = runBlocking {
        assertEquals(9.57, calcularCoste(100.0, gasolina.copy(precioCarburante = null)).getOrThrow(), 0.0001)
        assertEquals(3.0, calcularCoste(100.0, electrico.copy(precioCarburante = null)).getOrThrow(), 0.0001)
    }

    @Test
    fun `sin consumo pide completar los datos del vehiculo`() = runBlocking {
        val error = calcularCoste(74.0, gasolina.copy(consumo = 0.0)).exceptionOrNull()
        assertTrue(error is DatosVehiculoIncompletosException)
    }

    @Test
    fun `precio negativo devuelve error`() = runBlocking {
        val error = calcularCoste(74.0, gasolina.copy(precioCarburante = -1.653)).exceptionOrNull()
        assertTrue(error is PrecioCarburanteInvalidoException)
    }

    @Test
    fun `distancia no positiva o no numerica devuelve error`() = runBlocking {
        listOf(0.0, -5.0, Double.NaN).forEach {
            assertTrue(calcularCoste(it, gasolina).exceptionOrNull() is DistanciaInvalidaException)
        }
    }
}
