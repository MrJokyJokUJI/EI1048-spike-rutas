package es.uji.ei1048.rutas.data.mapper

import es.uji.ei1048.rutas.data.remote.supabase.dto.LugarInteresDto
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Punto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LugarInteresMapperTest {

    @Test
    fun `toDomain convierte correctamente todos los campos del DTO`() {
        val dto = LugarInteresDto(
            id = "lugar-1",
            usuarioId = "user-1",
            nombre = "Mirador de Madrid",
            latitud = 40.4168,
            longitud = -3.7038,
            favorito = true,
            visitas = 3,
        )

        val dominio = dto.toDomain()

        assertEquals("lugar-1", dominio.id)
        assertEquals("user-1", dominio.usuarioId)
        assertEquals("Mirador de Madrid", dominio.nombre)
        assertEquals(40.4168, dominio.coordenadas.latitud, 0.0001)
        assertEquals(-3.7038, dominio.coordenadas.longitud, 0.0001)
        assertEquals(true, dominio.favorito)
        assertEquals(3, dominio.visitas)
    }

    @Test
    fun `toDomain genera un id cuando el DTO trae id nulo`() {
        val dto = LugarInteresDto(
            id = null,
            usuarioId = "user-1",
            nombre = "UJI",
            latitud = 39.9944,
            longitud = -0.0691,
        )

        val dominio = dto.toDomain()

        assertTrue(dominio.id.isNotBlank())
        assertEquals("UJI", dominio.nombre)
    }

    @Test
    fun `toDto convierte correctamente el modelo de dominio a DTO`() {
        val lugar = LugarInteres(
            id = "lugar-2",
            usuarioId = "user-2",
            nombre = "Casa",
            coordenadas = Punto(39.9864, -0.0513),
            favorito = false,
            visitas = 1,
        )

        val dto = lugar.toDto()

        assertEquals("lugar-2", dto.id)
        assertEquals("user-2", dto.usuarioId)
        assertEquals("Casa", dto.nombre)
        assertEquals(39.9864, dto.latitud, 0.0001)
        assertEquals(-0.0513, dto.longitud, 0.0001)
        assertEquals(false, dto.favorito)
        assertEquals(1, dto.visitas)
    }
}
