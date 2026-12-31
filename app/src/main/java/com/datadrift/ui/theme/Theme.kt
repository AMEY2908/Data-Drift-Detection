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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// ── Neon Dark Palette ─────────────────────────────────────────────────────────
val NeonCyan       = Color(0xFF00F5FF)
val NeonBlue       = Color(0xFF0080FF)
val NeonPurple     = Color(0xFF7B2FFF)
val NeonGreen      = Color(0xFF00FF88)
val NeonOrange     = Color(0xFFFF6B35)
val NeonRed        = Color(0xFFFF2D55)
val NeonYellow     = Color(0xFFFFD60A)

val BgDeep         = Color(0xFF040812)
val BgDark         = Color(0xFF080F1E)
val BgCard         = Color(0xFF0D1628)
val BgCardElevated = Color(0xFF111E35)
val BgGlass        = Color(0x1A00F5FF)

val TextPrimary    = Color(0xFFE8F4FD)
val TextSecondary  = Color(0xFF7A9CC0)
val TextMuted      = Color(0xFF3D5A7A)

val BorderNeon     = Color(0x3300F5FF)
val BorderSubtle   = Color(0x1A7A9CC0)

val SeverityNone   = NeonGreen
val SeverityLow    = NeonYellow
val SeverityMedium = NeonOrange
val SeverityHigh   = NeonRed
val SeverityNoDrift = Color(0xFF22C55E)

// Legacy aliases
val DriftBlue       = NeonBlue
val DriftBlueMid    = Color(0xFF0050CC)
val DriftBlueLight  = NeonCyan
val DriftAccent     = NeonCyan
val DriftBg         = BgDeep
val DriftSurface    = BgDark
val DriftCard       = BgCard
val DriftOnSurface  = TextPrimary
val DriftSubText    = TextSecondary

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
        surfaceContainerHighest=Color(0xFF2A3B56)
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
        surfaceContainerHighest=Color(0xFFDDE5EF)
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

val AppTypography = Typography(
    displayLarge  = TextStyle(fontWeight = FontWeight.Black,     fontSize = 48.sp, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold,      fontSize = 28.sp, letterSpacing = (-0.3).sp),
    headlineMedium= TextStyle(fontWeight = FontWeight.Bold,      fontSize = 22.sp),
    titleLarge    = TextStyle(fontWeight = FontWeight.SemiBold,  fontSize = 18.sp),
    titleMedium   = TextStyle(fontWeight = FontWeight.SemiBold,  fontSize = 15.sp),
    bodyLarge     = TextStyle(fontWeight = FontWeight.Normal,    fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium    = TextStyle(fontWeight = FontWeight.Normal,    fontSize = 13.sp, lineHeight = 20.sp),
    labelLarge    = TextStyle(fontWeight = FontWeight.SemiBold,  fontSize = 13.sp, letterSpacing = 0.5.sp),
    labelMedium   = TextStyle(fontWeight = FontWeight.Medium,    fontSize = 11.sp, letterSpacing = 0.3.sp),
    labelSmall    = TextStyle(fontWeight = FontWeight.Medium,    fontSize = 10.sp, letterSpacing = 0.5.sp)
)

fun severityColor(severity: String): Color = when (severity) {
    "No Drift" -> SeverityNone
    "Low"      -> SeverityLow
    "Medium"   -> SeverityMedium
    "High"     -> SeverityHigh
    else       -> SeverityNone
}
