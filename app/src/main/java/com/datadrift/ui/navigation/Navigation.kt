package com.datadrift.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.datadrift.ui.screens.HomeScreen
import com.datadrift.ui.screens.ResultsScreen
import com.datadrift.ui.screens.DetailScreen
import com.datadrift.ui.screens.SplashScreen
import com.datadrift.ui.viewmodel.DriftViewModel

object Routes {
    const val SPLASH  = "splash"
    const val HOME    = "home"
    const val RESULTS = "results"
    const val DETAIL  = "detail/{featureIndex}"
    fun detail(index: Int) = "detail/$index"
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val viewModel: DriftViewModel = viewModel()

    NavHost(
        navController    = navController,
        startDestination = Routes.SPLASH,
        enterTransition  = { fadeIn(tween(400)) },
        exitTransition   = { fadeOut(tween(400)) }
    ) {

        // ── Splash ────────────────────────────────────────────────────────────
        composable(Routes.SPLASH) {
            SplashScreen(
                onSplashComplete = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        // ── Home ──────────────────────────────────────────────────────────────
        composable(
            route          = Routes.HOME,
            enterTransition = {
                slideInVertically(
                    initialOffsetY = { it / 4 },
                    animationSpec  = tween(500)
                ) + fadeIn(tween(500))
            }
        ) {
            HomeScreen(
                viewModel           = viewModel,
                onNavigateToResults = {
                    navController.navigate(Routes.RESULTS)
                }
            )
        }

        // ── Results ───────────────────────────────────────────────────────────
        composable(
            route          = Routes.RESULTS,
            enterTransition = {
                slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec  = tween(400)
                ) + fadeIn(tween(400))
            },
            exitTransition = {
                slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = tween(400)
                ) + fadeOut(tween(400))
            }
        ) {
            ResultsScreen(
                viewModel      = viewModel,
                onFeatureClick = { index -> navController.navigate(Routes.detail(index)) },
                onBack         = { navController.popBackStack() }
            )
        }

        // ── Detail ────────────────────────────────────────────────────────────
        composable(
            route          = Routes.DETAIL,
            enterTransition = {
                slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec  = tween(400)
                ) + fadeIn(tween(400))
            },
            exitTransition = {
                slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = tween(400)
                ) + fadeOut(tween(400))
            }
        ) { backStackEntry ->
            val index = backStackEntry.arguments?.getString("featureIndex")?.toIntOrNull() ?: 0
            DetailScreen(
                viewModel    = viewModel,
                featureIndex = index,
                onBack       = { navController.popBackStack() }
            )
        }
    }
}
