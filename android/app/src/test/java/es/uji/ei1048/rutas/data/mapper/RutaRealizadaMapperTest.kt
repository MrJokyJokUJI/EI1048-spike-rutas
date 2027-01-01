package es.uji.ei1048.rutas.data.mapper

import es.uji.ei1048.rutas.domain.model.Punto
import es.uji.ei1048.rutas.domain.model.RutaRealizada
import org.junit.Assert.assertEquals
import org.junit.Test

class RutaRealizadaMapperTest {

    @Test
    fun `toDto y toDomain conservan todos los campos de RutaRealizada`() {
        val original = RutaRealizada(
            id = "h-1",
            usuarioId = "user-1",
            origen = "Castellón",
            destino = "Valencia",
            modo = "COCHE",
            distanciaKm = 74.0,
            duracionMin = 55.0,
            fecha = "2026-12-01T10:00:00Z",
            trayecto = listOf(Punto(39.9864, -0.0499), Punto(39.4699, -0.3763)),
            vehiculoId = "v-1",
            precioCarburante = 1.55,
            coste = 7.11,
            favorito = true,
        )

        val roundTrip = original.toDto().toDomain()

        assertEquals(original, roundTrip)
        assertEquals("Castellón - Valencia", roundTrip.nombre)
    }
}
