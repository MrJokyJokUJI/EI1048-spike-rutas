package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.domain.model.LugarInteres
import es.uji.ei1048.rutas.domain.model.Punto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LugaresRepositoryImplTest {

    private lateinit var dataSource: LugaresRemoteDataSource
    private lateinit var repository: LugaresRepositoryImpl

    @Before
    fun setUp() {
        // Sin URL configurada opera en memoria local (modo demo/offline)
        dataSource = LugaresRemoteDataSource(supabaseUrl = "", supabaseAnonKey = "")
        repository = LugaresRepositoryImpl(remoteDataSource = dataSource)
    }

    @Test
    fun `altaLugar guarda y consultarLugares devuelve el lugar guardado`() = runBlocking {
        val lugar = LugarInteres(
            id = "l1",
            usuarioId = "user-1",
            nombre = "Mirador de Madrid",
            coordenadas = Punto(40.4168, -3.7038),
        )

        val alta = repository.altaLugar(lugar)
        assertTrue(alta.isSuccess)
        assertEquals("Mirador de Madrid", alta.getOrThrow().nombre)

        val consulta = repository.consultarLugares("user-1")
        assertTrue(consulta.isSuccess)
        assertEquals(1, consulta.getOrThrow().size)
        assertEquals("Mirador de Madrid", consulta.getOrThrow().first().nombre)
    }

    @Test
    fun `existePorNombre distingue por usuario e ignora mayusculas`() = runBlocking {
        val lugar = LugarInteres(
            id = "l1",
            usuarioId = "user-1",
            nombre = "Casa",
            coordenadas = Punto(39.9864, -0.0513),
        )
        repository.altaLugar(lugar)

        assertTrue(repository.existePorNombre("user-1", "casa").getOrThrow())
        assertFalse(repository.existePorNombre("user-2", "Casa").getOrThrow())
    }
}
