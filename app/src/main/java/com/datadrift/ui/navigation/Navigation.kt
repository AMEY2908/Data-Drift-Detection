package com.datadrift.ui.navigation

import android.content.SharedPreferences
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.datadrift.data.alerts.AlertThreshold
import com.datadrift.ui.screens.*
import com.datadrift.ui.viewmodel.DriftViewModel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

object Routes {
    const val HOME    = "home"
    const val RESULTS = "results"
    const val DETAIL  = "detail/{featureIndex}"
    const val SETTINGS = "settings"
    const val CHARTS ="charts"
    const val COLUMNS = "columns"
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

private enum class Tab(val label: String, val icon: ImageVector, val route: String) {
    COMPARE("Compare", Icons.Default.Home, Routes.HOME),
    HISTORY("History", Icons.Default.History, Routes.HISTORY),
    SETTINGS("Settings", Icons.Default.Tune, Routes.SETTINGS)
}

private fun tabOf(route: String?) = when (route) {
    Routes.HISTORY, Routes.RUN, Routes.COMPARE -> Tab.HISTORY
    Routes.SETTINGS -> Tab.SETTINGS
    else -> Tab.COMPARE
}

private fun SharedPreferences.thresholds() = AlertThreshold(
    getInt("low", 10) / 100.0, getInt("medium", 20) / 100.0, getInt("high", 50) / 100.0,
    getBoolean("alerts", true), getBoolean("l", false), getBoolean("m", true), getBoolean("h", true)
)

private fun SharedPreferences.save(limits: AlertThreshold) = with(limits) {
    edit().putInt("low", Math.round(lowThreshold * 100).toInt())
        .putInt("medium", Math.round(mediumThreshold * 100).toInt())
        .putInt("high", Math.round(highThreshold * 100).toInt())
        .putBoolean("alerts", enableNotifications).putBoolean("l", notifyOnLow)
        .putBoolean("m", notifyOnMedium).putBoolean("h", notifyOnHigh).apply()
}

/** A destination whose elements can travel to and from other screens. */
private fun NavGraphBuilder.screen(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable AnimatedVisibilityScope.(NavBackStackEntry) -> Unit
) = composable(route, arguments) { entry ->
    CompositionLocalProvider(LocalScreenScope provides this) { content(entry) }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppNavigation() {
    val navController = rememberNavController()
    val viewModel: DriftViewModel = hiltViewModel()
    val prefs = LocalContext.current.getSharedPreferences("analysis", 0)
    val opening = remember { Opening(skip = viewModel.opened) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) {
        // After a rotation the view model already holds the current choices.
        if (!viewModel.opened) viewModel.start(prefs.thresholds(), prefs.getLong("profile", 0))
        viewModel.opened = true
        opening.play()
    }
    LaunchedEffect(viewModel) {
        viewModel.profile.drop(1).collect { prefs.edit().putLong("profile", it?.id ?: 0).apply() }
    }

    // Quick double taps must not open a screen twice or pop past Home.
    fun open(route: String) = navController.navigate(route) { launchSingleTop = true }
    val back: () -> Unit = { if (navController.previousBackStackEntry != null) navController.popBackStack() }
    fun select(tab: Tab) {
        // Home stays at the root, so Back from another tab returns to it.
        navController.popBackStack(Routes.HOME, inclusive = false)
        if (tab != Tab.COMPARE) open(tab.route)
    }

    var barHeight by remember { mutableIntStateOf(0) }
    val barSpace = with(LocalDensity.current) { barHeight.toDp() }
    val current by navController.currentBackStackEntryAsState()

    Box(Modifier.fillMaxSize()) {
        SharedTransitionLayout {
            CompositionLocalProvider(LocalSharedScope provides this, LocalBarSpace provides barSpace) {
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = { arrive(1) },
                    exitTransition = { fadeOut(tween(LEAVE)) },
                    popEnterTransition = { arrive(-1) },
                    popExitTransition = { fadeOut(tween(LEAVE)) }
                ) {
                    screen(Routes.HOME) {
                        HomeScreen(viewModel, hiltViewModel(), opening,
                            onOpenRun = { open(Routes.run(it)) }, onOpenResults = { open(Routes.RESULTS) }, onChooseColumns = { open(Routes.COLUMNS) })
                    }
                    screen(Routes.RESULTS) {
                        ResultsScreen(viewModel, onFeatureClick = { open(Routes.detail(it)) },
                            onNavigateToCharts = { open(Routes.CHARTS) }, onBack = back)
                    }
                    screen(Routes.DETAIL) { entry ->
                        DetailScreen(viewModel, entry.arguments?.getString("featureIndex")?.toIntOrNull() ?: 0, onBack = back)
                    }
                    screen(Routes.COLUMNS) { ColumnsScreen(viewModel, onBack = back) }
                    screen(Routes.CHARTS) { ChartsScreen(viewModel, onBack = back) }
                    screen(Routes.HISTORY) {
                        HistoryScreen(hiltViewModel(), onOpen = { open(Routes.run(it)) },
                            onCompare = { older, newer -> open(Routes.compare(older, newer)) })
                    }
                    screen(Routes.RUN, listOf(navArgument("runId") { type = NavType.LongType })) { entry ->
                        SavedRunScreen(hiltViewModel(), entry.arguments!!.getLong("runId"), onBack = back)
                    }
                    screen(Routes.COMPARE, listOf("older", "newer").map { navArgument(it) { type = NavType.LongType } }) { entry ->
                        CompareRunsScreen(hiltViewModel(), entry.arguments!!.getLong("older"), entry.arguments!!.getLong("newer"), onBack = back)
                    }
                    screen(Routes.SETTINGS) {
                        SettingsScreen(viewModel.alertThresholds.collectAsState().value, viewModel.profile.collectAsState().value?.name,
                            onThresholdsChanged = { prefs.save(viewModel.changeThresholds(it)) })
                    }
                }
            }
        }
        BottomBar(tabOf(current?.destination?.route), ::select, Modifier.align(Alignment.BottomCenter)
            .onSizeChanged { barHeight = it.height }
            .graphicsLayer { translationY = (1 - opening.bar) * size.height })
        // A tap anywhere skips the opening.
        val playing by remember { derivedStateOf { opening.running } }
        if (playing) Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Skip") {
            scope.launch { opening.finish() }
        })
    }
}

@Composable
private fun BottomBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(modifier, containerColor = colors.surface, tonalElevation = 0.dp) {
        Tab.entries.forEach { tab ->
            NavigationBarItem(
                selected = tab == selected, onClick = { onSelect(tab) },
                icon = { Icon(tab.icon, null) }, label = { Text(tab.label, fontWeight = FontWeight.Bold) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = colors.primary, indicatorColor = colors.primary.copy(alpha = .16f), selectedTextColor = colors.onSurface,
                    unselectedIconColor = colors.onSurfaceVariant, unselectedTextColor = colors.onSurfaceVariant)
            )
        }
    }
}
