package es.uji.ei1048.rutas.aceptacion

import androidx.test.ext.junit.runners.AndroidJUnit4
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.domain.model.CodigoVerificacionIncorrectoException
import es.uji.ei1048.rutas.domain.model.CredencialesInvalidasException
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.usecase.CambiarPasswordUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas de aceptación de la HU05: cambiar la contraseña cuando el usuario no la recuerda o la pierde (ATDD).
 *
 * Sin mocks: utiliza el repositorio real ([AuthRepositoryImpl]) contra el backend de pruebas
 * configurado (Supabase Auth), siguiendo el mismo patrón que [Hu01RegistroTest] y
 * [Hu04EliminarCuentaTest].
 *
 * Basadas estrictamente en los escenarios detallados de Entrega 1:
 * - HU05-E6 (válido): usuario existente con restablecimiento solicitado, código de seguridad correcto
 *   y nueva contraseña válida repetida correctamente -> el sistema confirma el cambio y actualiza
 *   la contraseña en la base de datos.
 * - HU05-E3 (inválido): usuario existente con restablecimiento solicitado y código de seguridad
 *   incorrecto (`000000`) -> el sistema devuelve un error de código de verificación incorrecto
 *   y la contraseña en la base de datos se mantiene inalterada.
 */
@RunWith(AndroidJUnit4::class)
class Hu05CambiarPasswordTest {

    private lateinit var authRepository: AuthRepository
    private lateinit var cambiarPassword: CambiarPasswordUseCase

    // Email distinto en cada ejecución para que el usuario de prueba no exista previamente.
    private val email = "pepito.${System.currentTimeMillis()}@email.com"
    private val passwordActual = "pepitoPassword"
    private val nuevaPassword = "NuevaClave"

    @Before
    fun setUp() {
        authRepository = AuthRepositoryImpl()
        cambiarPassword = CambiarPasswordUseCase(authRepository)
    }

    private suspend fun registrarUsuarioYSolicitarRestablecimiento(): String {
        authRepository.registrar(email, passwordActual)
        authRepository.cerrarSesion()
        assertNull("No debe haber sesión activa antes del restablecimiento", authRepository.sesionActual())
        val codigoSeguridad = authRepository.solicitarRestablecimientoPassword(email)
        assertTrue("Debe haberse generado un código de seguridad", codigoSeguridad.isNotBlank())
        return codigoSeguridad
    }

    /**
     * HU05-E6 (válido):
     * GIVEN el servidor está conectado, el usuario con email pepito@email.com existe en el sistema
     *       y se ha solicitado previamente el restablecimiento de contraseña generando el código de seguridad,
     * WHEN introduzco el email, el código de seguridad correcto, la nueva contraseña NuevaClave
     *      y repito correctamente la contraseña NuevaClave,
     * THEN el sistema confirma el cambio de contraseña y se actualiza el hash de la contraseña
     *      en la base de datos.
     */
    @Test
    fun hu05_e6_datosYCodigoValidos_actualizaPasswordEnBD() = runBlocking {
        // GIVEN
        val codigoSeguridad = registrarUsuarioYSolicitarRestablecimiento()

        // WHEN
        val resultado = runCatching {
            cambiarPassword(
                email = email,
                codigoSeguridad = codigoSeguridad,
                nuevaPassword = nuevaPassword,
                confirmarPassword = nuevaPassword,
            )
        }

        // THEN: el sistema confirma el cambio de contraseña
        assertTrue(
            "El cambio de contraseña debe completarse con éxito: ${resultado.exceptionOrNull()?.message}",
            resultado.isSuccess,
        )

        // AND: la contraseña anterior ya no es válida y la nueva sí autentica contra la BD
        val accesoConAnterior = runCatching { authRepository.iniciarSesion(email, passwordActual) }
        assertTrue(
            "No debería poderse iniciar sesión con la contraseña antigua",
            accesoConAnterior.exceptionOrNull() is CredencialesInvalidasException,
        )

        val sesionConNueva = authRepository.iniciarSesion(email, nuevaPassword)
        assertEquals(email, sesionConNueva.email)
        assertNotNull("La nueva sesión debe tener token", sesionConNueva.token)
    }

    /**
     * HU05-E3 (inválido):
     * GIVEN el servidor está conectado, el usuario con email pepito@email.com existe en el sistema
     *       y se ha solicitado previamente el restablecimiento de contraseña,
     * WHEN introduzco el código de seguridad incorrecto 000000,
     * THEN el sistema devuelve un error de código de verificación incorrecto y la contraseña
     *      en la base de datos se mantiene inalterada.
     */
    @Test
    fun hu05_e3_codigoSeguridadIncorrecto_devuelveErrorYNoModificaPassword() = runBlocking {
        // GIVEN
        registrarUsuarioYSolicitarRestablecimiento()
        val codigoIncorrecto = "000000"

        // WHEN
        val resultado = runCatching {
            cambiarPassword(
                email = email,
                codigoSeguridad = codigoIncorrecto,
                nuevaPassword = nuevaPassword,
                confirmarPassword = nuevaPassword,
            )
        }

        // THEN: error de código de verificación incorrecto
        assertTrue("El cambio de contraseña debe fallar con código incorrecto", resultado.isFailure)
        val excepcion: Throwable? = resultado.exceptionOrNull()
        assertTrue(
            "Se esperaba CodigoVerificacionIncorrectoException pero fue ${excepcion?.let { it::class.simpleName }}",
            excepcion is CodigoVerificacionIncorrectoException,
        )

        // AND: la contraseña en la base de datos se mantiene inalterada
        val sesionConActual = authRepository.iniciarSesion(email, passwordActual)
        assertEquals(email, sesionConActual.email)
        assertNotNull("Debe seguir funcionando la contraseña original", sesionConActual.token)
        authRepository.cerrarSesion()

        val accesoConNueva = runCatching { authRepository.iniciarSesion(email, nuevaPassword) }
        assertTrue(
            "La nueva contraseña no debe haberse guardado en la BD",
            accesoConNueva.exceptionOrNull() is CredencialesInvalidasException,
        )
    }
}
