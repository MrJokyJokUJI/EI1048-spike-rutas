package es.uji.ei1048.rutas.di

import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.AuthRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.HistorialRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.RutasRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.HistorialRepositoryImpl
import es.uji.ei1048.rutas.data.repository.LugaresRepositoryImpl
import es.uji.ei1048.rutas.data.repository.RutasRepositoryImpl
import es.uji.ei1048.rutas.data.repository.VehiculosRepositoryImpl
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.HistorialRepository
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import es.uji.ei1048.rutas.domain.usecase.AltaLugarPorCoordenadasUseCase
import es.uji.ei1048.rutas.domain.usecase.AltaVehiculoUseCase
import es.uji.ei1048.rutas.domain.usecase.CambiarPasswordUseCase
import es.uji.ei1048.rutas.domain.usecase.CerrarSesionUseCase
import es.uji.ei1048.rutas.domain.usecase.ConsultarHistorialUseCase
import es.uji.ei1048.rutas.domain.usecase.ConsultarKmVehiculoUseCase
import es.uji.ei1048.rutas.domain.usecase.ConsultarRutasGuardadasUseCase
import es.uji.ei1048.rutas.domain.usecase.ConsultarVehiculosUseCase
import es.uji.ei1048.rutas.domain.usecase.EliminarRutaGuardadaUseCase
import es.uji.ei1048.rutas.domain.usecase.GuardarRutaUseCase
import es.uji.ei1048.rutas.domain.usecase.IniciarSesionUseCase
import es.uji.ei1048.rutas.domain.usecase.RegistrarUseCase
import es.uji.ei1048.rutas.ui.feature.auth.AuthViewModelFactory
import es.uji.ei1048.rutas.ui.feature.historial.HistorialViewModelFactory
import es.uji.ei1048.rutas.ui.feature.lugares.LugaresViewModelFactory
import es.uji.ei1048.rutas.ui.feature.rutasguardadas.RutasGuardadasViewModelFactory
import es.uji.ei1048.rutas.ui.feature.vehiculos.VehiculosViewModelFactory
import okhttp3.OkHttpClient

/**
 * Contenedor de inyección de dependencias manual (patrón Singleton).
 *
 * Centraliza la creación de DataSources, repositorios, casos de uso y factorías
 * de ViewModels. Sin frameworks de DI (ver ARQUITECTURA.md, regla 6).
 */
class AppContainer(
    val okHttpClient: OkHttpClient = OkHttpClient(),
    val supabaseUrl: String = BuildConfig.SUPABASE_URL,
    val supabaseAnonKey: String = BuildConfig.SUPABASE_ANON_KEY,
    private val sesionUsuarioIdProvider: () -> String? = { "demo-user-id" },
    private val authTokenProvider: () -> String? = { null },
) {

    // --- Autenticación (HU01–HU05) ---
    val authRemoteDataSource: AuthRemoteDataSource by lazy {
        AuthRemoteDataSource(
            client = okHttpClient,
            supabaseUrl = supabaseUrl,
            supabaseAnonKey = supabaseAnonKey,
        )
    }

    val authRepository: AuthRepository by lazy {
        AuthRepositoryImpl(remoteDataSource = authRemoteDataSource)
    }

    val registrarUseCase: RegistrarUseCase by lazy {
        RegistrarUseCase(authRepository = authRepository)
    }

    val iniciarSesionUseCase: IniciarSesionUseCase by lazy {
        IniciarSesionUseCase(authRepository = authRepository)
    }

    val cerrarSesionUseCase: CerrarSesionUseCase by lazy {
        CerrarSesionUseCase(authRepository = authRepository)
    }

    val cambiarPasswordUseCase: CambiarPasswordUseCase by lazy {
        CambiarPasswordUseCase(authRepository = authRepository)
    }

    val authViewModelFactory: AuthViewModelFactory by lazy {
        AuthViewModelFactory(
            registrarUseCase = registrarUseCase,
            iniciarSesionUseCase = iniciarSesionUseCase,
            cerrarSesionUseCase = cerrarSesionUseCase,
        )
    }

    // --- Lugares de interés (HU06–HU10) ---
    val lugaresRemoteDataSource: LugaresRemoteDataSource by lazy {
        LugaresRemoteDataSource(
            client = okHttpClient,
            supabaseUrl = supabaseUrl,
            supabaseAnonKey = supabaseAnonKey,
        )
    }

    val lugaresRepository: LugaresRepository by lazy {
        LugaresRepositoryImpl(
            remoteDataSource = lugaresRemoteDataSource,
            authTokenProvider = authTokenProvider,
        )
    }

    val altaLugarPorCoordenadasUseCase: AltaLugarPorCoordenadasUseCase by lazy {
        AltaLugarPorCoordenadasUseCase(lugaresRepository = lugaresRepository)
    }

    val lugaresViewModelFactory: LugaresViewModelFactory by lazy {
        LugaresViewModelFactory(
            altaLugarPorCoordenadasUseCase = altaLugarPorCoordenadasUseCase,
            obtenerUsuarioIdActual = sesionUsuarioIdProvider,
        )
    }

    // --- Vehículos (HU11–HU16) ---
    val vehiculosRemoteDataSource: VehiculosRemoteDataSource by lazy {
        VehiculosRemoteDataSource(
            client = okHttpClient,
            supabaseUrl = supabaseUrl,
            supabaseAnonKey = supabaseAnonKey,
        )
    }

    val vehiculosRepository: VehiculosRepository by lazy {
        VehiculosRepositoryImpl(
            remoteDataSource = vehiculosRemoteDataSource,
            authTokenProvider = authTokenProvider,
        )
    }

    val altaVehiculoUseCase: AltaVehiculoUseCase by lazy {
        AltaVehiculoUseCase(vehiculosRepository = vehiculosRepository)
    }

    val consultarVehiculosUseCase: ConsultarVehiculosUseCase by lazy {
        ConsultarVehiculosUseCase(vehiculosRepository = vehiculosRepository)
    }

    val consultarKmVehiculoUseCase: ConsultarKmVehiculoUseCase by lazy {
        ConsultarKmVehiculoUseCase(vehiculosRepository = vehiculosRepository)
    }

    val vehiculosViewModelFactory: VehiculosViewModelFactory by lazy {
        VehiculosViewModelFactory(
            altaVehiculoUseCase = altaVehiculoUseCase,
            consultarVehiculosUseCase = consultarVehiculosUseCase,
            obtenerUsuarioIdActual = sesionUsuarioIdProvider,
        )
    }

    // --- Rutas guardadas (HU21–HU23) ---
    val rutasRemoteDataSource: RutasRemoteDataSource by lazy {
        RutasRemoteDataSource(
            client = okHttpClient,
            supabaseUrl = supabaseUrl,
            supabaseAnonKey = supabaseAnonKey,
        )
    }

    val rutasRepository: RutasRepository by lazy {
        RutasRepositoryImpl(
            remoteDataSource = rutasRemoteDataSource,
            authTokenProvider = authTokenProvider,
        )
    }

    val guardarRutaUseCase: GuardarRutaUseCase by lazy {
        GuardarRutaUseCase(rutasRepository = rutasRepository)
    }

    val consultarRutasGuardadasUseCase: ConsultarRutasGuardadasUseCase by lazy {
        ConsultarRutasGuardadasUseCase(rutasRepository = rutasRepository)
    }

    val eliminarRutaGuardadaUseCase: EliminarRutaGuardadaUseCase by lazy {
        EliminarRutaGuardadaUseCase(rutasRepository = rutasRepository)
    }

    val rutasGuardadasViewModelFactory: RutasGuardadasViewModelFactory by lazy {
        RutasGuardadasViewModelFactory(
            consultarRutasGuardadasUseCase = consultarRutasGuardadasUseCase,
            eliminarRutaGuardadaUseCase = eliminarRutaGuardadaUseCase,
            obtenerUsuarioIdActual = sesionUsuarioIdProvider,
        )
    }

    // --- Historial de rutas realizadas (HU24) ---
    val historialRemoteDataSource: HistorialRemoteDataSource by lazy {
        HistorialRemoteDataSource(
            client = okHttpClient,
            supabaseUrl = supabaseUrl,
            supabaseAnonKey = supabaseAnonKey,
        )
    }

    val historialRepository: HistorialRepository by lazy {
        HistorialRepositoryImpl(
            remoteDataSource = historialRemoteDataSource,
            authTokenProvider = authTokenProvider,
        )
    }

    val consultarHistorialUseCase: ConsultarHistorialUseCase by lazy {
        ConsultarHistorialUseCase(historialRepository = historialRepository)
    }

    val historialViewModelFactory: HistorialViewModelFactory by lazy {
        HistorialViewModelFactory(
            consultarHistorialUseCase = consultarHistorialUseCase,
            obtenerUsuarioIdActual = sesionUsuarioIdProvider,
        )
    }
}
