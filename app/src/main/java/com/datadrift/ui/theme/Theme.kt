package com.datadrift.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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

private val DarkColors = darkColorScheme(
    primary             = NeonCyan,
    onPrimary           = BgDeep,
    primaryContainer    = Color(0xFF002233),
    secondary           = NeonPurple,
    tertiary            = NeonGreen,
    background          = BgDeep,
    surface             = BgDark,
    surfaceVariant      = BgCard,
    onBackground        = TextPrimary,
    onSurface           = TextPrimary,
    onSurfaceVariant    = TextSecondary,
    outline             = BorderSubtle,
    outlineVariant      = BorderNeon
)

@Composable
fun DataDriftTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography  = AppTypography,
        content     = content
    )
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
