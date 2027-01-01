package es.uji.ei1048.rutas.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import es.uji.ei1048.rutas.App
import es.uji.ei1048.rutas.di.AppContainer
import es.uji.ei1048.rutas.ui.feature.auth.AuthScreen
import es.uji.ei1048.rutas.ui.feature.auth.AuthViewModel
import es.uji.ei1048.rutas.ui.feature.auth.AuthViewModelFactory
import es.uji.ei1048.rutas.ui.feature.historial.HistorialScreen
import es.uji.ei1048.rutas.ui.feature.historial.HistorialViewModel
import es.uji.ei1048.rutas.ui.feature.historial.HistorialViewModelFactory
import es.uji.ei1048.rutas.ui.feature.lugares.LugaresScreen
import es.uji.ei1048.rutas.ui.feature.lugares.LugaresViewModel
import es.uji.ei1048.rutas.ui.feature.lugares.LugaresViewModelFactory
import es.uji.ei1048.rutas.ui.feature.rutasguardadas.RutasGuardadasScreen
import es.uji.ei1048.rutas.ui.feature.rutasguardadas.RutasGuardadasViewModel
import es.uji.ei1048.rutas.ui.feature.rutasguardadas.RutasGuardadasViewModelFactory
import es.uji.ei1048.rutas.ui.feature.vehiculos.VehiculosScreen
import es.uji.ei1048.rutas.ui.feature.vehiculos.VehiculosViewModel
import es.uji.ei1048.rutas.ui.feature.vehiculos.VehiculosViewModelFactory

/**
 * Todas las rutas de la aplicación se declaran aquí (constantes + NavHost).
 * Cada feature expone su XxxScreen y se registra en este fichero.
 */
object Destinos {
    const val AUTH = "auth"
    const val INICIO = "inicio"
    const val LUGARES = "lugares"
    const val VEHICULOS = "vehiculos"
    const val RUTAS_GUARDADAS = "rutas_guardadas"
    const val HISTORIAL = "historial"
}

@Composable
fun AppNav(
    appContainer: AppContainer? = null,
) {
    val context = LocalContext.current
    val container = appContainer
        ?: (context.applicationContext as? App)?.container
        ?: AppContainer()

    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Destinos.AUTH,
    ) {
        composable(Destinos.AUTH) {
            AuthRoute(
                factory = container.authViewModelFactory,
                onContinuar = { navController.navigate(Destinos.INICIO) },
            )
        }

        composable(Destinos.INICIO) {
            InicioScreen(
                onVolver = { navController.navigate(Destinos.AUTH) },
                onIrALugares = { navController.navigate(Destinos.LUGARES) },
                onIrAVehiculos = { navController.navigate(Destinos.VEHICULOS) },
                onIrARutasGuardadas = { navController.navigate(Destinos.RUTAS_GUARDADAS) },
                onIrAHistorial = { navController.navigate(Destinos.HISTORIAL) },
            )
        }

        composable(Destinos.LUGARES) {
            LugaresRoute(factory = container.lugaresViewModelFactory)
        }

        composable(Destinos.VEHICULOS) {
            VehiculosRoute(factory = container.vehiculosViewModelFactory)
        }

        composable(Destinos.RUTAS_GUARDADAS) {
            RutasGuardadasRoute(factory = container.rutasGuardadasViewModelFactory)
        }

        composable(Destinos.HISTORIAL) {
            HistorialRoute(factory = container.historialViewModelFactory)
        }
    }
}

@Composable
fun AuthRoute(
    factory: AuthViewModelFactory,
    onContinuar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val viewModel: AuthViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    AuthScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onContinuar = onContinuar,
        modifier = modifier,
    )
}

@Composable
fun InicioScreen(
    onVolver: () -> Unit,
    onIrALugares: () -> Unit = {},
    onIrAVehiculos: () -> Unit = {},
    onIrARutasGuardadas: () -> Unit = {},
    onIrAHistorial: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "RutasApp",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onIrALugares) {
            Text("Alta de lugar por coordenadas (HU06)")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onIrAVehiculos) {
            Text("Dar de alta vehículo (HU11)")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onIrARutasGuardadas) {
            Text("Rutas guardadas (HU22)")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onIrAHistorial) {
            Text("Historial de rutas (HU24)")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onVolver) {
            Text("Volver al registro")
        }
    }
}

@Composable
fun LugaresRoute(
    factory: LugaresViewModelFactory,
    modifier: Modifier = Modifier,
) {
    val viewModel: LugaresViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    LugaresScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

@Composable
fun RutasGuardadasRoute(
    factory: RutasGuardadasViewModelFactory,
    modifier: Modifier = Modifier,
) {
    val viewModel: RutasGuardadasViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    RutasGuardadasScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

@Composable
fun VehiculosRoute(
    factory: VehiculosViewModelFactory,
    modifier: Modifier = Modifier,
) {
    val viewModel: VehiculosViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    VehiculosScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

@Composable
fun HistorialRoute(
    factory: HistorialViewModelFactory,
    modifier: Modifier = Modifier,
) {
    val viewModel: HistorialViewModel = viewModel(factory = factory)
    val state by viewModel.state.collectAsStateWithLifecycle()

    HistorialScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}
