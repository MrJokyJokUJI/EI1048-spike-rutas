package es.uji.ei1048.rutas.data.repository

import es.uji.ei1048.rutas.data.local.AuthLocalDataSource
import es.uji.ei1048.rutas.data.local.SesionLocalDataSource
import es.uji.ei1048.rutas.data.mapper.toDomain
import es.uji.ei1048.rutas.data.remote.supabase.AuthRemoteDataSource
import es.uji.ei1048.rutas.domain.model.AuthException
import es.uji.ei1048.rutas.domain.model.CredencialesInvalidasException
import es.uji.ei1048.rutas.domain.model.EmailYaRegistradoException
import es.uji.ei1048.rutas.domain.model.FormatoEmailInvalidoException
import es.uji.ei1048.rutas.domain.model.Sesion
import es.uji.ei1048.rutas.domain.model.SinSesionActivaException
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Implementación del puerto [AuthRepository] sobre Supabase Auth (patrón Repository).
 *
 * La sesión se persiste en [SesionLocalDataSource] (DataStore) para que una nueva
 * instancia creada al abrir la aplicación recupere el estado anterior sin volver a
 * iniciar sesión (HU29); `cerrarSesion()` borra esa persistencia (HU03).
 */
class AuthRepositoryImpl(
    private val remoteDataSource: AuthRemoteDataSource = AuthRemoteDataSource(),
    private val localDataSource: SesionLocalDataSource = AuthLocalDataSource(),
) : AuthRepository {

    @Volatile
    private var sesion: Sesion? = null

    override suspend fun registrar(email: String, password: String): Sesion = withContext(Dispatchers.IO) {
        try {
            val dto = remoteDataSource.registrar(email, password)
            val nuevaSesion = dto.toDomain(email)
            localDataSource.borrar()
            guardarSesion(nuevaSesion)
        } catch (e: EmailYaRegistradoException) {
            throw e
        } catch (e: FormatoEmailInvalidoException) {
            throw e
        } catch (e: Exception) {
            throw AuthException(e.message ?: "Error al registrar el usuario")
        }
    }

    override suspend fun iniciarSesion(email: String, password: String): Sesion = withContext(Dispatchers.IO) {
        try {
            val dto = remoteDataSource.iniciarSesion(email, password)
            guardarSesion(dto.toDomain(email))
        } catch (e: Exception) {
            sesion = null
            localDataSource.borrar()
            throw CredencialesInvalidasException()
        }
    }

    override suspend fun cerrarSesion() = withContext(Dispatchers.IO) {
        val actual = sesionActual() ?: throw SinSesionActivaException()
        runCatching { remoteDataSource.cerrarSesion(actual.token) }
        sesion = null
        localDataSource.borrar()
    }

    override suspend fun sesionActual(): Sesion? = withContext(Dispatchers.IO) {
        sesion ?: localDataSource.obtener().also { sesion = it }
    }

    private suspend fun guardarSesion(nueva: Sesion): Sesion {
        localDataSource.guardar(nueva)
        sesion = nueva
        return nueva
    }
}
