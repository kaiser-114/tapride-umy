package id.ac.umy.tapride.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val UmyDeepGreen = Color(0xFF014028)
val UmyEmerald = Color(0xFF0F5C3A)
val UmyEmeraldHover = Color(0xFF0B472D)
val UmyMintSoft = Color(0xFFE6F2EC)
val UmyGold = Color(0xFFF7B800)
val UmyGoldSoft = Color(0xFFFEF6DC)
val UmyCanvas = Color(0xFFF4F6F5)
val UmySurface = Color(0xFFFFFFFF)
val UmySubtle = Color(0xFFF9FBFA)
val UmyBorder = Color(0xFFE1E8E4)
val UmyInkPrimary = Color(0xFF111915)
val UmyInkSecondary = Color(0xFF3A4A42)
val UmyInkMuted = Color(0xFF64756C)
val UmyPositive = Color(0xFF15803D)
val UmyPositiveSoft = Color(0xFFE7F7ED)
val UmyWarning = Color(0xFFB45309)
val UmyWarningSoft = Color(0xFFFEF3C7)
val UmyNegative = Color(0xFFDC2626)
val UmyNegativeSoft = Color(0xFFFEE2E2)

private val TapRideColorScheme = lightColorScheme(
    primary = UmyEmerald,
    onPrimary = Color.White,
    primaryContainer = UmyMintSoft,
    onPrimaryContainer = UmyDeepGreen,
    secondary = UmyGold,
    onSecondary = UmyDeepGreen,
    secondaryContainer = UmyGoldSoft,
    onSecondaryContainer = Color(0xFF7C5800),
    background = UmyCanvas,
    onBackground = UmyInkPrimary,
    surface = UmySurface,
    onSurface = UmyInkPrimary,
    surfaceVariant = UmySubtle,
    onSurfaceVariant = UmyInkSecondary,
    outline = UmyBorder,
    error = UmyNegative,
    errorContainer = UmyNegativeSoft,
    onError = Color.White,
)

@Composable
fun TapRideTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TapRideColorScheme,
        content = content,
    )
}
