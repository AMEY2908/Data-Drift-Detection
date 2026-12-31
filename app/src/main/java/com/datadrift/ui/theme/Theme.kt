package com.datadrift.ui.theme

import android.app.UiModeManager
import android.os.Build
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color

class Appearance(val mode: String, val select: (String) -> Unit)
val LocalAppearance = staticCompositionLocalOf<Appearance> { error("Missing appearance") }

@Composable
fun DataDriftTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("display", 0) }
    var mode by remember { mutableStateOf(prefs.getString("mode","System") ?: "System") }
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
    SideEffect {
        val window = (context as? android.app.Activity)?.window
        if (window != null) WindowCompat.getInsetsController(window,view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    val colors = if (dark) darkColorScheme(
        background=Color(0xFF0B1220), surface=Color(0xFF152135),
        onBackground=Color(0xFFF1F6FF), onSurface=Color(0xFFF1F6FF),
        onSurfaceVariant=Color(0xFFB5C5DC), surfaceVariant=Color(0xFF21324B),
        primary=Color(0xFF65E2CA), onPrimary=Color(0xFF00382F),
        secondary=Color(0xFFBDAEFF), outlineVariant=Color(0xFF31425C),
        onSecondary=Color(0xFF2A1A63), outline=Color(0xFF7F92AD),
        primaryContainer=Color(0xFF1D4A48), onPrimaryContainer=Color(0xFFD5F5EE),
        secondaryContainer=Color(0xFF1D4A48), onSecondaryContainer=Color(0xFFD5F5EE),
        error=Color(0xFFFF8A80), onError=Color(0xFF4A0905),
        errorContainer=Color(0xFF7A1F1A), onErrorContainer=Color(0xFFFFDAD6),
        surfaceContainer=Color(0xFF1A2840), surfaceContainerHigh=Color(0xFF21324B),
        surfaceContainerHighest=Color(0xFF2A3B56),
        inverseSurface=Color(0xFFE5EBF3), inverseOnSurface=Color(0xFF101F34), inversePrimary=Color(0xFF006B5F)
    ) else lightColorScheme(
        background=Color(0xFFF3F6FA), surface=Color.White,
        onBackground=Color(0xFF101F34), onSurface=Color(0xFF101F34),
        onSurfaceVariant=Color(0xFF485A70), surfaceVariant=Color(0xFFE5EBF3),
        primary=Color(0xFF006B5F), onPrimary=Color.White,
        secondary=Color(0xFF6044B9), outlineVariant=Color(0xFFD5DFEB),
        onSecondary=Color.White, outline=Color(0xFF6B7C92),
        primaryContainer=Color(0xFFC6E9E2), onPrimaryContainer=Color(0xFF00382F),
        secondaryContainer=Color(0xFFC6E9E2), onSecondaryContainer=Color(0xFF00382F),
        error=Color(0xFFB3261E), onError=Color.White,
        errorContainer=Color(0xFFFFDAD6), onErrorContainer=Color(0xFF410E0B),
        surfaceContainer=Color(0xFFEDF1F7), surfaceContainerHigh=Color(0xFFE5EBF3),
        surfaceContainerHighest=Color(0xFFDDE5EF),
        inverseSurface=Color(0xFF21324B), inverseOnSurface=Color(0xFFF1F6FF), inversePrimary=Color(0xFF65E2CA)
    )
    CompositionLocalProvider(LocalAppearance provides Appearance(mode) {
        mode = it
        prefs.edit().putString("mode",it).apply()
    }) {
        MaterialTheme(colorScheme=colors, typography=Typography()) {
            Surface(Modifier.fillMaxSize(), color=colors.background, contentColor=colors.onBackground) {
                Box(Modifier.fillMaxSize().safeDrawingPadding().clipToBounds()) { content() }
            }
        }
    }
}
