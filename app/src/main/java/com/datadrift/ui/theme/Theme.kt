package com.datadrift.ui.theme

import android.app.UiModeManager
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.view.WindowCompat
import com.datadrift.R

class Appearance(val mode: String, val select: (String) -> Unit)
val LocalAppearance = staticCompositionLocalOf<Appearance> { error("Missing appearance") }

private val Manrope = FontFamily(
    Font(R.font.manrope_400, FontWeight.Normal), Font(R.font.manrope_600, FontWeight.SemiBold),
    Font(R.font.manrope_700, FontWeight.Bold), Font(R.font.manrope_800, FontWeight.ExtraBold)
)

/** For titles and large numbers. */
val DisplayFont = FontFamily(Font(R.font.space_grotesk_700, FontWeight.Bold))

private val AppType = Typography().run {
    fun TextStyle.body() = copy(fontFamily = Manrope)
    copy(
        displayLarge = displayLarge.copy(fontFamily = DisplayFont), displayMedium = displayMedium.copy(fontFamily = DisplayFont),
        displaySmall = displaySmall.copy(fontFamily = DisplayFont), headlineLarge = headlineLarge.copy(fontFamily = DisplayFont),
        headlineMedium = headlineMedium.copy(fontFamily = DisplayFont), headlineSmall = headlineSmall.copy(fontFamily = DisplayFont),
        titleLarge = titleLarge.body(), titleMedium = titleMedium.body(), titleSmall = titleSmall.body(),
        bodyLarge = bodyLarge.body(), bodyMedium = bodyMedium.body(), bodySmall = bodySmall.body(),
        labelLarge = labelLarge.body(), labelMedium = labelMedium.body(), labelSmall = labelSmall.body()
    )
}

private val Midnight = darkColorScheme(
    background = Color(0xFF0C111C), onBackground = Color(0xFFF2F5FB),
    surface = Color(0xFF161D2C), onSurface = Color(0xFFF2F5FB),
    surfaceVariant = Color(0xFF222C40), onSurfaceVariant = Color(0xFF93A0B8),
    primary = Color(0xFF3DDC97), onPrimary = Color(0xFF04251A),
    primaryContainer = Color(0xFF17402F), onPrimaryContainer = Color(0xFFC9F7E1),
    secondary = Color(0xFF93A0B8), onSecondary = Color(0xFF0C111C),
    secondaryContainer = Color(0xFF17402F), onSecondaryContainer = Color(0xFFC9F7E1),
    outline = Color(0xFF6F7D98), outlineVariant = Color(0xFF263149),
    error = Color(0xFFFF7B7B), onError = Color(0xFF3F0508),
    errorContainer = Color(0xFF5A1B20), onErrorContainer = Color(0xFFFFDAD6),
    surfaceContainerLowest = Color(0xFF0C111C), surfaceContainerLow = Color(0xFF131A28),
    surfaceContainer = Color(0xFF1A2233), surfaceContainerHigh = Color(0xFF1F283B), surfaceContainerHighest = Color(0xFF273147),
    inverseSurface = Color(0xFFE6EAF4), inverseOnSurface = Color(0xFF121A2E), inversePrimary = Color(0xFF0B7A54)
)

private val Vivid = lightColorScheme(
    background = Color(0xFFF4F6FC), onBackground = Color(0xFF121A2E),
    surface = Color.White, onSurface = Color(0xFF121A2E),
    surfaceVariant = Color(0xFFE9ECF5), onSurfaceVariant = Color(0xFF5D6884),
    primary = Color(0xFF3D4EF0), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDE1FF), onPrimaryContainer = Color(0xFF131E7A),
    secondary = Color(0xFF5D6884), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE1FF), onSecondaryContainer = Color(0xFF131E7A),
    outline = Color(0xFF76819C), outlineVariant = Color(0xFFE3E7F2),
    error = Color(0xFFC9252B), onError = Color.White,
    errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410E0B),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF9FAFE),
    surfaceContainer = Color(0xFFF1F3FA), surfaceContainerHigh = Color(0xFFEBEEF7), surfaceContainerHighest = Color(0xFFE3E7F2),
    inverseSurface = Color(0xFF222C40), inverseOnSurface = Color(0xFFF2F5FB), inversePrimary = Color(0xFFBAC3FF)
)

/** Draws status bar icons for a dark ([light] = true) or light background while it is on screen. */
@Composable
fun StatusBarIcons(light: Boolean) {
    val view = LocalView.current
    val window = (LocalContext.current as? android.app.Activity)?.window ?: return
    DisposableEffect(view, light) {
        val bars = WindowCompat.getInsetsController(window, view)
        val before = bars.isAppearanceLightStatusBars
        bars.isAppearanceLightStatusBars = !light
        onDispose { bars.isAppearanceLightStatusBars = before }
    }
}

@Composable
fun DataDriftTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("display", 0) }
    var mode by remember { mutableStateOf(prefs.getString("mode", "System") ?: "System") }
    val dark = if (mode == "System") isSystemInDarkTheme() else mode == "Dark"
    val view = LocalView.current
    // Android 12+ remembers the mode, so the launch window matches the app's own setting.
    LaunchedEffect(mode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(UiModeManager::class.java)?.setApplicationNightMode(when (mode) {
                "Dark" -> UiModeManager.MODE_NIGHT_YES
                "Light" -> UiModeManager.MODE_NIGHT_NO
                else -> UiModeManager.MODE_NIGHT_AUTO
            })
        }
    }
    DisposableEffect(dark) {
        (context as? android.app.Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
        onDispose { }
    }
    CompositionLocalProvider(LocalAppearance provides Appearance(mode) {
        mode = it
        prefs.edit().putString("mode", it).apply()
    }) {
        MaterialTheme(colorScheme = if (dark) Midnight else Vivid, typography = AppType) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.onBackground, content = content)
        }
    }
}
