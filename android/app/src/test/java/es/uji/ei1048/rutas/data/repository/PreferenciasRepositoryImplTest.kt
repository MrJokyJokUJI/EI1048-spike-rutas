package es.uji.ei1048.rutas.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import es.uji.ei1048.rutas.data.local.PreferenciasLocalDataSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Tests unitarios de [PreferenciasRepositoryImpl] y [PreferenciasLocalDataSource] (HU26)
 * sobre un DataStore real en un fichero temporal de disco.
 */
class PreferenciasRepositoryImplTest {

    @get:Rule
    val carpetaTemporal = TemporaryFolder()

    private lateinit var scope: CoroutineScope
    private lateinit var repository: PreferenciasRepositoryImpl

    @Before
    fun setUp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val archivoDataStore = File(carpetaTemporal.newFolder(), "test_preferencias.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { archivoDataStore },
        )
        repository = PreferenciasRepositoryImpl(
            localDataSource = PreferenciasLocalDataSource(dataStore),
        )
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `sin preferencias guardadas devuelve vehiculoPorDefectoId nulo`() = runBlocking {
        val resultado = repository.obtenerPreferencias("user-1")

        assertTrue(resultado.isSuccess)
        assertNull(resultado.getOrThrow().vehiculoPorDefectoId)
    }

    @Test
    fun `establecerVehiculoPorDefecto persiste y se recupera correctamente`() = runBlocking {
        val guardado = repository.establecerVehiculoPorDefecto("user-1", "vehiculo-electrico-1")

        assertTrue(guardado.isSuccess)
        val preferencias = repository.obtenerPreferencias("user-1").getOrThrow()
        assertEquals("vehiculo-electrico-1", preferencias.vehiculoPorDefectoId)
    }

    @Test
    fun `las preferencias se aislan por usuarioId`() = runBlocking {
        repository.establecerVehiculoPorDefecto("user-1", "v1").getOrThrow()
        repository.establecerVehiculoPorDefecto("user-2", "v2").getOrThrow()

        assertEquals("v1", repository.obtenerPreferencias("user-1").getOrThrow().vehiculoPorDefectoId)
        assertEquals("v2", repository.obtenerPreferencias("user-2").getOrThrow().vehiculoPorDefectoId)
        assertNull(repository.obtenerPreferencias("user-3").getOrThrow().vehiculoPorDefectoId)
    }

    @Test
    fun `actualizar el vehiculo por defecto sobreescribe el valor anterior`() = runBlocking {
        repository.establecerVehiculoPorDefecto("user-1", "v1").getOrThrow()
        repository.establecerVehiculoPorDefecto("user-1", "v2").getOrThrow()

        assertEquals("v2", repository.obtenerPreferencias("user-1").getOrThrow().vehiculoPorDefectoId)
    }
}
