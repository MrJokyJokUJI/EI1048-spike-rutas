package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.local.PreferenciasLocalStore
import es.uji.ei1048.rutas.domain.model.Preferencias
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferenciasRepositoryImplTest {

    private class PreferenciasEnMemoria : PreferenciasLocalStore {
        val datos = mutableMapOf<String, Preferencias>()

        override suspend fun obtener(usuarioId: String): Preferencias =
            datos[usuarioId] ?: Preferencias(usuarioId = usuarioId)

        override suspend fun guardar(preferencias: Preferencias) {
            datos[preferencias.usuarioId] = preferencias
        }

        override suspend fun borrar(usuarioId: String) {
            datos.remove(usuarioId)
        }
    }

    @Test
    fun `guardar preferencias las conserva para una nueva instancia del repositorio`() = runBlocking {
        val store = PreferenciasEnMemoria()
        val preferencias = Preferencias(
            usuarioId = "u1",
            temaOscuro = true,
            vehiculoPorDefectoId = "vehiculo-1",
            tipoRutaPorDefecto = "RAPIDA",
        )

        assertTrue(PreferenciasRepositoryImpl(store).guardarPreferencias(preferencias).isSuccess)

        val reiniciado = PreferenciasRepositoryImpl(store)
        assertEquals(preferencias, reiniciado.obtenerPreferencias("u1").getOrThrow())
    }

    @Test
    fun `sin preferencias guardadas devuelve los valores por defecto`() = runBlocking {
        val resultado = PreferenciasRepositoryImpl(PreferenciasEnMemoria()).obtenerPreferencias("u2")

        assertTrue(resultado.isSuccess)
        assertEquals(Preferencias(usuarioId = "u2"), resultado.getOrThrow())
    }
}
