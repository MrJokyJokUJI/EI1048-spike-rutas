package es.uji.ei1048.rutas.di

import es.uji.ei1048.rutas.BuildConfig
import es.uji.ei1048.rutas.data.remote.supabase.AuthRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.LugaresRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.RutasRemoteDataSource
import es.uji.ei1048.rutas.data.remote.supabase.VehiculosRemoteDataSource
import es.uji.ei1048.rutas.data.repository.AuthRepositoryImpl
import es.uji.ei1048.rutas.data.repository.CalculoRutaRepositoryImpl
import es.uji.ei1048.rutas.data.repository.LugaresRepositoryImpl
import es.uji.ei1048.rutas.data.repository.RutasRepositoryImpl
import es.uji.ei1048.rutas.data.repository.VehiculosRepositoryImpl
import es.uji.ei1048.rutas.domain.repository.AuthRepository
import es.uji.ei1048.rutas.domain.repository.CalculoRutaRepository
import es.uji.ei1048.rutas.domain.repository.LugaresRepository
import es.uji.ei1048.rutas.domain.repository.RutasRepository
import es.uji.ei1048.rutas.domain.repository.VehiculosRepository
import es.uji.ei1048.rutas.data.remote.ors.OrsDataSource
import es.uji.ei1048.rutas.domain.usecase.AltaLugarPorCoordenadasUseCase
import es.uji.ei1048.rutas.domain.usecase.AltaVehiculoUseCase
import es.uji.ei1048.rutas.domain.usecase.CalcularCosteUseCase
import es.uji.ei1048.rutas.domain.usecase.CalcularRutaUseCase
import es.uji.ei1048.rutas.domain.usecase.CerrarSesionUseCase
import es.uji.ei1048.rutas.domain.usecase.ConsultarRutasGuardadasUseCase
import es.uji.ei1048.rutas.domain.usecase.EliminarCuentaUseCase
import es.uji.ei1048.rutas.domain.usecase.EliminarVehiculoUseCase
import es.uji.ei1048.rutas.domain.usecase.GuardarRutaUseCase
import es.uji.ei1048.rutas.domain.usecase.IniciarSesionUseCase
import es.uji.ei1048.rutas.domain.usecase.RegistrarPasoPorLugaresUseCase
import es.uji.ei1048.rutas.domain.usecase.RegistrarUseCase
import es.uji.ei1048.rutas.ui.feature.auth.AuthViewModelFactory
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
    private val authTokenProvider: () -> String? = { AuthRepositoryImpl.tokenActual() },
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

    val eliminarCuentaUseCase: EliminarCuentaUseCase by lazy {
        EliminarCuentaUseCase(authRepository = authRepository)
    }

    val authViewModelFactory: AuthViewModelFactory by lazy {
        AuthViewModelFactory(
            registrarUseCase = registrarUseCase,
            iniciarSesionUseCase = iniciarSesionUseCase,
            cerrarSesionUseCase = cerrarSesionUseCase,
            eliminarCuentaUseCase = eliminarCuentaUseCase,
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

    val registrarPasoPorLugaresUseCase: RegistrarPasoPorLugaresUseCase by lazy {
        RegistrarPasoPorLugaresUseCase(lugaresRepository = lugaresRepository)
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

    val eliminarVehiculoUseCase: EliminarVehiculoUseCase by lazy {
        EliminarVehiculoUseCase(vehiculosRepository = vehiculosRepository)
    }

    val vehiculosViewModelFactory: VehiculosViewModelFactory by lazy {
        VehiculosViewModelFactory(
            altaVehiculoUseCase = altaVehiculoUseCase,
            obtenerUsuarioIdActual = sesionUsuarioIdProvider,
        )
    }

    // --- Rutas / cálculo (HU17–HU20) ---
    val orsDataSource: OrsDataSource by lazy {
        OrsDataSource(client = okHttpClient)
    }

    val calculoRutaRepository: CalculoRutaRepository by lazy {
        CalculoRutaRepositoryImpl(orsDataSource = orsDataSource)
    }

    val calcularRutaUseCase: CalcularRutaUseCase by lazy {
        CalcularRutaUseCase(calculoRutaRepository = calculoRutaRepository)
    }

    val calcularCosteUseCase: CalcularCosteUseCase by lazy { CalcularCosteUseCase() }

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

    val rutasGuardadasViewModelFactory: RutasGuardadasViewModelFactory by lazy {
        RutasGuardadasViewModelFactory(
            consultarRutasGuardadasUseCase = consultarRutasGuardadasUseCase,
            obtenerUsuarioIdActual = sesionUsuarioIdProvider,
        )
    }
}
