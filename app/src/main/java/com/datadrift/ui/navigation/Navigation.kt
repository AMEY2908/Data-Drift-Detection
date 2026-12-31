package com.datadrift.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.datadrift.data.alerts.AlertThreshold
import androidx.compose.runtime.collectAsState
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.datadrift.ui.screens.ChartsScreen
import com.datadrift.ui.screens.CompareRunsScreen
import com.datadrift.ui.screens.HistoryScreen
import com.datadrift.ui.screens.HomeScreen
import com.datadrift.ui.screens.SavedRunScreen
import com.datadrift.ui.screens.ResultsScreen
import com.datadrift.ui.screens.DetailScreen
import com.datadrift.ui.screens.SettingsScreen
import com.datadrift.ui.viewmodel.DriftViewModel

object Routes {
    const val HOME    = "home"
    const val RESULTS = "results"
    const val DETAIL  = "detail/{featureIndex}"
    const val SETTINGS = "settings"
    const val CHARTS ="charts"
    const val HISTORY = "history"
    const val RUN = "run/{runId}"
    const val COMPARE = "compare/{older}/{newer}"
    fun run(id: Long) = "run/$id"
    fun compare(older: Long, newer: Long) = "compare/$older/$newer"
    fun detail(index: Int) = "detail/$index"
}

// The old screen fades out before the new one appears, so two screens never overlap.
private const val LEAVE = 90
private const val ARRIVE = 210

private fun arrive(direction: Int) =
    fadeIn(tween(ARRIVE, delayMillis = LEAVE)) +
        slideInHorizontally(tween(ARRIVE, delayMillis = LEAVE)) { direction * it / 12 }

@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val viewModel: DriftViewModel = hiltViewModel()

    // Quick double taps must not open a screen twice or pop past Home.
    fun open(route: String) = navController.navigate(route) { launchSingleTop = true }
    val back: () -> Unit = { if (navController.previousBackStackEntry != null) navController.popBackStack() }

    val prefs = LocalContext.current.getSharedPreferences("analysis",0)
    LaunchedEffect(viewModel) {
        viewModel.updateAlertThresholds(AlertThreshold(
            prefs.getInt("low",10)/100.0,prefs.getInt("medium",20)/100.0,prefs.getInt("high",50)/100.0,
            prefs.getBoolean("alerts",true),prefs.getBoolean("l",false),
            prefs.getBoolean("m",true),prefs.getBoolean("h",true)
        ))
    }
    NavHost(
        navController    = navController,
        startDestination = Routes.HOME,
        enterTransition    = { arrive(1) },
        exitTransition     = { fadeOut(tween(LEAVE)) },
        popEnterTransition = { arrive(-1) },
        popExitTransition  = { fadeOut(tween(LEAVE)) }
    ) {

        // ── Home ──────────────────────────────────────────────────────────────
        composable(
            route = Routes.HOME
        ) {
            HomeScreen(
                viewModel           = viewModel,
                history             = hiltViewModel(),
                onOpenHistory       = { open(Routes.HISTORY) },
                onOpenRun           = { open(Routes.run(it)) },
                onNavigateToResults = {
                    open(Routes.RESULTS)
                },
                onNavigateToSettings = {
                    open(Routes.SETTINGS)
                }
            )
        }

        // ── Results ───────────────────────────────────────────────────────────
        composable(
            route = Routes.RESULTS
        ) {
            ResultsScreen(
                viewModel = viewModel,
                onFeatureClick = { index ->
                    open(Routes.detail(index)) },

                onNavigateToCharts = {
                    open(Routes.CHARTS)
                },
                onOpenHistory = { open(Routes.HISTORY) },
                onBack = back
            )
        }

        // ── Detail ────────────────────────────────────────────────────────────
        composable(
            route = Routes.DETAIL
        ) { backStackEntry ->
            val index = backStackEntry.arguments?.getString("featureIndex")?.toIntOrNull() ?: 0
            DetailScreen(
                viewModel    = viewModel,
                featureIndex = index,
                onBack       = back
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                currentThresholds = viewModel.alertThresholds.collectAsState().value,
                onThresholdsChanged = { newThresholds ->

                    with(newThresholds) {
                        prefs.edit().putInt("low",Math.round(lowThreshold*100).toInt())
                            .putInt("medium",Math.round(mediumThreshold*100).toInt())
                            .putInt("high",Math.round(highThreshold*100).toInt())
                            .putBoolean("alerts",enableNotifications).putBoolean("l",notifyOnLow)
                            .putBoolean("m",notifyOnMedium).putBoolean("h",notifyOnHigh).apply()
                    }
                    viewModel.updateAlertThresholds(newThresholds)
                },
                onBack = back
            )
        }
        composable(Routes.HISTORY) {
            HistoryScreen(
                viewModel = hiltViewModel(),
                onOpen = { open(Routes.run(it)) },
                onCompare = { older, newer -> open(Routes.compare(older, newer)) },
                onBack = back
            )
        }
        composable(Routes.RUN, arguments = listOf(navArgument("runId") { type = NavType.LongType })) { entry ->
            SavedRunScreen(hiltViewModel(), entry.arguments!!.getLong("runId"), onBack = back)
        }
        composable(Routes.COMPARE, arguments = listOf("older", "newer").map { navArgument(it) { type = NavType.LongType } }) { entry ->
            CompareRunsScreen(hiltViewModel(), entry.arguments!!.getLong("older"), entry.arguments!!.getLong("newer"),
                onBack = back)
        }
        composable(Routes.CHARTS) {
            ChartsScreen(
                viewModel = viewModel,
                onBack = back
            )
        }

    }
}
