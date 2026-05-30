package com.datadrift.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.datadrift.ui.screens.ChartsScreen
import com.datadrift.ui.screens.HomeScreen
import com.datadrift.ui.screens.ResultsScreen
import com.datadrift.ui.screens.DetailScreen
import com.datadrift.ui.screens.SettingsScreen
import com.datadrift.ui.screens.SplashScreen
import com.datadrift.ui.viewmodel.DriftViewModel

object Routes {
    const val SPLASH  = "splash"
    const val HOME    = "home"
    const val RESULTS = "results"
    const val DETAIL  = "detail/{featureIndex}"
    const val SETTINGS = "settings"
    const val CHARTS ="charts"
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
                    initialOffsetY = { it / 6 },
                    animationSpec  = tween(250)
                ) + fadeIn(tween(250))
            }
        ) {
            HomeScreen(
                viewModel           = viewModel,
                onNavigateToResults = {
                    navController.navigate(Routes.RESULTS)
                },
                onNavigateToSettings = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        // ── Results ───────────────────────────────────────────────────────────
        composable(
            route = Routes.RESULTS,
            enterTransition = {
                slideInVertically(
                    initialOffsetY = { it / 6 },
                    animationSpec  = tween(250)
                ) + fadeIn(tween(250))
            },
            exitTransition = {
                fadeOut(tween(150))
            },
            popEnterTransition = {
                fadeIn(tween(200))
            },
            popExitTransition = {
                slideOutVertically(
                    targetOffsetY = { it / 6 },
                    animationSpec = tween(200)
                ) + fadeOut(tween(200))
            }
        ) {
            ResultsScreen(
                viewModel = viewModel,
                onFeatureClick = { index ->
                    navController.navigate(Routes.detail(index)) },

                onNavigateToCharts = {
                    navController.navigate(Routes.CHARTS)
                },
                onBack = { navController.popBackStack() }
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
        composable(Routes.SETTINGS) {
            SettingsScreen(
                currentThresholds = viewModel.alertThresholds.collectAsState().value,
                onThresholdsChanged = { newThresholds ->

                    viewModel.updateAlertThresholds(newThresholds)
                },
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.CHARTS) {
            ChartsScreen(
                viewModel = viewModel,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

    }
}
