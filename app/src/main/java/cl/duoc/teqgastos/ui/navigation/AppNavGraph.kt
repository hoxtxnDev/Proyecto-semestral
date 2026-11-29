package cl.duoc.teqgastos.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cl.duoc.teqgastos.data.local.entities.UsuarioEntity
import cl.duoc.teqgastos.data.repository.TeqGastosRepository
import cl.duoc.teqgastos.ui.screens.api.ApiConfigViewModel
import cl.duoc.teqgastos.ui.screens.api.ApiConfigViewModelFactory
import cl.duoc.teqgastos.ui.screens.auth.AuthViewModel
import cl.duoc.teqgastos.ui.screens.auth.AuthViewModelFactory
import cl.duoc.teqgastos.ui.screens.auth.LoginScreen
import cl.duoc.teqgastos.ui.screens.finanzas.FinanzasScreen
import cl.duoc.teqgastos.ui.screens.finanzas.FinanzasViewModel
import cl.duoc.teqgastos.ui.screens.finanzas.FinanzasViewModelFactory
import cl.duoc.teqgastos.ui.screens.jefatura.JefaturaScreen
import cl.duoc.teqgastos.ui.screens.jefatura.JefaturaViewModel
import cl.duoc.teqgastos.ui.screens.jefatura.JefaturaViewModelFactory
import cl.duoc.teqgastos.ui.screens.tecnico.FormularioGastoScreen
import cl.duoc.teqgastos.ui.screens.tecnico.TecnicoHomeScreen
import cl.duoc.teqgastos.ui.screens.tecnico.TecnicoViewModel
import cl.duoc.teqgastos.ui.screens.tecnico.TecnicoViewModelFactory

/**
 * Rutas declarativas del grafo de navegación de TeqGastos.
 */
object AppRoutes {
    const val LOGIN = "login"
    const val TECNICO_HOME = "tecnico/{usuarioId}"
    const val FORMULARIO_GASTO = "tecnico/{usuarioId}/formulario?rendicionId={rendicionId}"
    const val JEFATURA = "jefatura"
    const val FINANZAS = "finanzas"

    fun rutaTecnicoHome(usuarioId: Int) = "tecnico/$usuarioId"

    fun rutaFormularioGasto(usuarioId: Int, rendicionId: Int? = null): String {
        val idParam = rendicionId ?: -1
        return "tecnico/$usuarioId/formulario?rendicionId=$idParam"
    }
}

/**
 * Grafo principal de navegación Compose (`AppNavGraph`).
 * Comparte el mismo [TeqGastosRepository] y [ApiConfigViewModel] entre Login, Técnico, Jefatura
 * y Finanzas para que cualquier cambio de endpoint **ngrok** o sincronización API aplique al instante
 * en toda la aplicación.
 */
@Composable
fun AppNavGraph(
    repository: TeqGastosRepository,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModelFactory(repository)
    )
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()

    val apiConfigViewModel: ApiConfigViewModel = viewModel(
        factory = ApiConfigViewModelFactory(repository)
    )

    // ViewModel compartido para el flujo del Técnico en terreno (Home + FormularioGasto)
    val tecnicoViewModel: TecnicoViewModel = viewModel(
        factory = TecnicoViewModelFactory(
            repository = repository,
            tecnicoId = 1,
            nombreTecnico = "Carlos Muñoz"
        )
    )

    NavHost(
        navController = navController,
        startDestination = AppRoutes.LOGIN,
        modifier = modifier,
        enterTransition = {
            fadeIn(animationSpec = tween(280)) +
                slideInHorizontally(initialOffsetX = { fullWidth -> fullWidth / 5 }, animationSpec = tween(280))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(220)) +
                slideOutHorizontally(targetOffsetX = { fullWidth -> -fullWidth / 5 }, animationSpec = tween(220))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(260)) +
                slideInHorizontally(initialOffsetX = { fullWidth -> -fullWidth / 5 }, animationSpec = tween(260))
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(220)) +
                slideOutHorizontally(targetOffsetX = { fullWidth -> fullWidth / 5 }, animationSpec = tween(220))
        }
    ) {
        composable(route = AppRoutes.LOGIN) {
            LoginScreen(
                viewModel = authViewModel,
                apiConfigViewModel = apiConfigViewModel,
                onLoginSuccess = { usuario ->
                    if (usuario.rol == UsuarioEntity.ROL_TECNICO) {
                        tecnicoViewModel.configurarTecnicoActivo(
                            tecnicoId = usuario.id,
                            nombreTecnico = usuario.nombre.substringBefore(" (").trim(),
                            email = usuario.email,
                            centroCostoAutorizado = usuario.centroCostoAutorizado
                        )
                    }
                    val destino = when (usuario.rol) {
                        UsuarioEntity.ROL_TECNICO -> AppRoutes.rutaTecnicoHome(usuario.id)
                        UsuarioEntity.ROL_JEFATURA -> AppRoutes.JEFATURA
                        UsuarioEntity.ROL_FINANZAS -> AppRoutes.FINANZAS
                        else -> AppRoutes.rutaTecnicoHome(usuario.id)
                    }
                    navController.navigate(destino) {
                        popUpTo(AppRoutes.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = AppRoutes.TECNICO_HOME,
            arguments = listOf(navArgument("usuarioId") { type = NavType.IntType })
        ) { backStackEntry ->
            val usuarioId = backStackEntry.arguments?.getInt("usuarioId") ?: 1
            TecnicoHomeScreen(
                viewModel = tecnicoViewModel,
                apiConfigViewModel = apiConfigViewModel,
                onNavigateToFormularioGasto = { rendicionId ->
                    tecnicoViewModel.prepararFormularioParaRendicion(rendicionId)
                    navController.navigate(
                        AppRoutes.rutaFormularioGasto(
                            usuarioId = usuarioId,
                            rendicionId = rendicionId
                        )
                    )
                },
                onLogout = {
                    authViewModel.cerrarSesion()
                    navController.navigate(AppRoutes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = AppRoutes.FORMULARIO_GASTO,
            arguments = listOf(
                navArgument("usuarioId") { type = NavType.IntType },
                navArgument("rendicionId") {
                    type = NavType.IntType
                    defaultValue = -1
                }
            )
        ) {
            FormularioGastoScreen(
                viewModel = tecnicoViewModel,
                onGastoGuardado = {
                    navController.popBackStack()
                },
                onNavigateBack = {
                    navController.popBackStack()
                },
                onLogout = {
                    authViewModel.cerrarSesion()
                    navController.navigate(AppRoutes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(route = AppRoutes.JEFATURA) {
            val jefaturaViewModel: JefaturaViewModel = viewModel(
                factory = JefaturaViewModelFactory(repository)
            )
            val usuarioActual = authUiState.usuarioAutenticado
            val nombreJefatura = usuarioActual?.nombre?.substringBefore(" (")?.trim()?.takeIf { it.isNotBlank() } ?: "Andrea Soto"
            val correoJefatura = usuarioActual?.email ?: "jefatura@teqmed.cl"
            val inicialesJefatura = nombreJefatura.split(" ").filter { it.isNotBlank() }.take(2)
                .joinToString("") { it.take(1).uppercase() }.ifEmpty { "AS" }

            JefaturaScreen(
                viewModel = jefaturaViewModel,
                apiConfigViewModel = apiConfigViewModel,
                nombreUsuario = nombreJefatura,
                correoUsuario = correoJefatura,
                userInitials = inicialesJefatura,
                onLogout = {
                    authViewModel.cerrarSesion()
                    navController.navigate(AppRoutes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        composable(route = AppRoutes.FINANZAS) {
            val finanzasViewModel: FinanzasViewModel = viewModel(
                factory = FinanzasViewModelFactory(repository)
            )
            val usuarioActual = authUiState.usuarioAutenticado
            val nombreFinanzas = usuarioActual?.nombre?.substringBefore(" (")?.trim()?.takeIf { it.isNotBlank() } ?: "Roberto Gómez"
            val correoFinanzas = usuarioActual?.email ?: "finanzas@teqmed.cl"
            val inicialesFinanzas = nombreFinanzas.split(" ").filter { it.isNotBlank() }.take(2)
                .joinToString("") { it.take(1).uppercase() }.ifEmpty { "RG" }

            FinanzasScreen(
                viewModel = finanzasViewModel,
                apiConfigViewModel = apiConfigViewModel,
                nombreUsuario = nombreFinanzas,
                correoUsuario = correoFinanzas,
                userInitials = inicialesFinanzas,
                onLogout = {
                    authViewModel.cerrarSesion()
                    navController.navigate(AppRoutes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }
    }
}
