package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Adaptive high-contrast glass color tokens for both Light and Dark modes.
 * Ensures every heading, body label, badge, and translucent card stays razor-sharp.
 */
@Immutable
data class MosqueAdaptiveColors(
    val isDark: Boolean,
    val cardGlass: Color,
    val cardGlassStrong: Color,
    val cardGlassBorder: Color,
    val navBarGlass: Color,
    val accentEmerald: Color,
    val accentGold: Color,
    val titleText: Color,
    val bodyText: Color,
    val mutedText: Color,
    val emeraldTintBg: Color,
    val emeraldMistBg: Color,
    val goldTintBg: Color,
    val successText: Color,
    val successBg: Color,
    val errorText: Color,
    val errorBg: Color,
    val warningText: Color,
    val warningBg: Color,
    val headerGradStart: Color,
    val headerGradEnd: Color,
    val watermarkAlpha: Float
)

private val LightAdaptiveColors = MosqueAdaptiveColors(
    isDark = false,
    cardGlass = Color(0xFFFFFFFF).copy(alpha = 0.80f),
    cardGlassStrong = Color(0xFFFFFFFF).copy(alpha = 0.90f),
    cardGlassBorder = EmeraldDeep.copy(alpha = 0.14f),
    navBarGlass = Color(0xFFFBFDFB).copy(alpha = 0.90f),
    accentEmerald = EmeraldDeep,
    accentGold = GoldDeep,
    titleText = EmeraldInk,
    bodyText = TextPrimary,
    mutedText = TextSecondary,
    emeraldTintBg = EmeraldSoft.copy(alpha = 0.82f),
    emeraldMistBg = EmeraldMist.copy(alpha = 0.82f),
    goldTintBg = GoldSoft.copy(alpha = 0.86f),
    successText = Color(0xFF146C3E),
    successBg = Color(0xFFDDF3E7).copy(alpha = 0.90f),
    errorText = Color(0xFFB3261E),
    errorBg = Color(0xFFFCE8E6).copy(alpha = 0.92f),
    warningText = Color(0xFF8A5A00),
    warningBg = Color(0xFFFFF4DB).copy(alpha = 0.92f),
    headerGradStart = Color(0xFF0A3D2B).copy(alpha = 0.92f),
    headerGradEnd = Color(0xFF146043).copy(alpha = 0.88f),
    watermarkAlpha = 0.085f
)

private val DarkAdaptiveColors = MosqueAdaptiveColors(
    isDark = true,
    cardGlass = Color(0xFF0F2D22).copy(alpha = 0.82f),
    cardGlassStrong = Color(0xFF123628).copy(alpha = 0.92f),
    cardGlassBorder = Color(0xFF7AD6AE).copy(alpha = 0.24f),
    navBarGlass = Color(0xFF092118).copy(alpha = 0.92f),
    accentEmerald = Color(0xFF7EF0BE),
    accentGold = Color(0xFFF2CE74),
    titleText = Color(0xFFF3FBF6),
    bodyText = Color(0xFFE3F1E9),
    mutedText = Color(0xFFB9D4C5),
    emeraldTintBg = Color(0xFF154E39).copy(alpha = 0.82f),
    emeraldMistBg = Color(0xFF10392A).copy(alpha = 0.82f),
    goldTintBg = Color(0xFF4D3809).copy(alpha = 0.82f),
    successText = Color(0xFF80EBB4),
    successBg = Color(0xFF0D3D27).copy(alpha = 0.88f),
    errorText = Color(0xFFFFB4AB),
    errorBg = Color(0xFF5D1B16).copy(alpha = 0.88f),
    warningText = Color(0xFFFFDA80),
    warningBg = Color(0xFF4B3606).copy(alpha = 0.88f),
    headerGradStart = Color(0xFF0A3525).copy(alpha = 0.90f),
    headerGradEnd = Color(0xFF114B36).copy(alpha = 0.84f),
    watermarkAlpha = 0.065f
)

val LocalMosqueColors = staticCompositionLocalOf { LightAdaptiveColors }

val mosqueColors: MosqueAdaptiveColors
    @Composable get() = LocalMosqueColors.current

private val MosqueLightColorScheme = lightColorScheme(
    primary = EmeraldDeep,
    onPrimary = Color.White,
    primaryContainer = EmeraldSoft,
    onPrimaryContainer = EmeraldInk,
    secondary = GoldPrimary,
    onSecondary = Color.White,
    secondaryContainer = GoldSoft,
    onSecondaryContainer = GoldDeep,
    tertiary = EmeraldMid,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldMist,
    onTertiaryContainer = EmeraldDeep,
    background = IvoryBackground,
    onBackground = TextPrimary,
    surface = IvorySurface,
    onSurface = TextPrimary,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSage,
    outlineVariant = OutlineSubtle,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorBg,
    onErrorContainer = StatusError
)

private val MosqueDarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = GoldBright,
    onSecondary = Color(0xFF3E2C00),
    secondaryContainer = Color(0xFF563E05),
    onSecondaryContainer = GoldSoft,
    tertiary = Color(0xFF81C7A8),
    onTertiary = Color(0xFF063826),
    tertiaryContainer = DarkSurfaceVariant,
    onTertiaryContainer = DarkOnPrimaryContainer,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF234A3A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

val MosqueShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MosqueTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MosqueDarkColorScheme else MosqueLightColorScheme
    val adaptive = if (darkTheme) DarkAdaptiveColors else LightAdaptiveColors
    CompositionLocalProvider(LocalMosqueColors provides adaptive) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = MosqueShapes,
            content = content
        )
    }
}
