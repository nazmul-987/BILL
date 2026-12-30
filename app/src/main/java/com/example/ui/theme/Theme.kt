package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Immutable
data class AppExtendedColors(
    val isDark: Boolean,
    val cardSurface: Color,
    val cardBorder: Color,
    val subtleSurface: Color,
    val inputBg: Color,
    val chipBackground: Color,
    val textSecondary: Color,
    val navyHeroBg: Color,
    val navyHeroBorder: Color,
    val pendingHeroBg: Color,
    val pendingHeroBorder: Color,
    val navBarBg: Color,
    val navPillBg: Color,
    val navDivider: Color,
    val emeraldAccent: Color,
    val emeraldContainer: Color,
    val amberAccent: Color,
    val amberContainer: Color,
    val amberContent: Color,
    val errorBg: Color,
    val errorBorder: Color,
    val errorText: Color,
    val groupHeaderBg: Color,
    val groupFooterBg: Color,
    val groupFooterText: Color,
    val rowSurface: Color,
    val rowDivider: Color,
    val iconReceiptBg: Color,
    val iconEditBg: Color,
    val iconDeleteBg: Color
)

private val LightExtendedColors = AppExtendedColors(
    isDark = false,
    cardSurface = SurfaceLight,
    cardBorder = CardBorderLight,
    subtleSurface = SurfaceSubtleLight,
    inputBg = SurfaceLight,
    chipBackground = ChipBgLight,
    textSecondary = TextSecondaryLight,
    navyHeroBg = DeepNavy,
    navyHeroBorder = DeepNavyElevated,
    pendingHeroBg = Color(0xFF1E1B2E),
    pendingHeroBorder = Color(0xFF3B2F4A),
    navBarBg = SurfaceLight,
    navPillBg = IndigoSoftLight,
    navDivider = DividerLight,
    emeraldAccent = EmeraldGreen,
    emeraldContainer = EmeraldSoftLight,
    amberAccent = AmberWarning,
    amberContainer = AmberSoftLight,
    amberContent = Color(0xFFB45309),
    errorBg = DuplicateRedBg,
    errorBorder = DuplicateRedBorder,
    errorText = DuplicateRedText,
    groupHeaderBg = Color(0xFFF1F5F9),
    groupFooterBg = Color(0xFFF8FAFC),
    groupFooterText = DeepNavy,
    rowSurface = SurfaceLight,
    rowDivider = DividerLight,
    iconReceiptBg = Color(0xFFEEF2FF),
    iconEditBg = Color(0xFFFEF3C7),
    iconDeleteBg = Color(0xFFFEE2E2)
)

private val DarkExtendedColors = AppExtendedColors(
    isDark = true,
    cardSurface = SurfaceDark,
    cardBorder = CardBorderDark,
    subtleSurface = SurfaceSubtleDark,
    inputBg = SurfaceSubtleDark,
    chipBackground = ChipBgDark,
    textSecondary = TextSecondaryDark,
    navyHeroBg = Color(0xFF162038),
    navyHeroBorder = Color(0xFF2B3A5E),
    pendingHeroBg = Color(0xFF231D2E),
    pendingHeroBorder = Color(0xFF47374B),
    navBarBg = SurfaceDark,
    navPillBg = IndigoSoftDark,
    navDivider = DividerDark,
    emeraldAccent = EmeraldGreenDark,
    emeraldContainer = EmeraldSoftDark,
    amberAccent = AmberWarningDark,
    amberContainer = AmberSoftDark,
    amberContent = Color(0xFFFDE68A),
    errorBg = DuplicateRedBgDark,
    errorBorder = DuplicateRedBorderDark,
    errorText = DuplicateRedTextDark,
    groupHeaderBg = Color(0xFF1A2540),
    groupFooterBg = Color(0xFF162038),
    groupFooterText = TextPrimaryDark,
    rowSurface = SurfaceDark,
    rowDivider = DividerDark,
    iconReceiptBg = Color(0xFF1E294A),
    iconEditBg = Color(0xFF332712),
    iconDeleteBg = Color(0xFF361923)
)

val LocalAppColors = staticCompositionLocalOf { LightExtendedColors }

val MaterialTheme.appColors: AppExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalAppColors.current

private val DarkColorScheme = darkColorScheme(
    primary = IndigoDarkAccent,
    onPrimary = Color(0xFF0B1120),
    primaryContainer = IndigoSoftDark,
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = EmeraldGreenDark,
    onSecondary = Color(0xFF041A13),
    tertiary = AmberWarningDark,
    background = BackgroundDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceSubtleDark,
    onBackground = TextPrimaryDark,
    onSurface = TextPrimaryDark,
    onSurfaceVariant = TextSecondaryDark,
    outline = CardBorderDark,
    error = CrimsonErrorDark
)

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = IndigoSoftLight,
    onPrimaryContainer = Color(0xFF312E81),
    secondary = EmeraldGreen,
    onSecondary = Color.White,
    tertiary = AmberWarning,
    background = BackgroundLight,
    surface = SurfaceLight,
    surfaceVariant = SurfaceSubtleLight,
    onBackground = TextPrimaryLight,
    onSurface = TextPrimaryLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = CardBorderLight,
    error = CrimsonError
)

@Composable
fun MyApplicationTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    appLanguage: AppLanguage = AppLanguage.BN,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (useDarkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (useDarkTheme) DarkExtendedColors else LightExtendedColors
    val strings = if (appLanguage == AppLanguage.EN) EnglishStrings else BengaliStrings

    CompositionLocalProvider(
        LocalAppColors provides extendedColors,
        LocalAppStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
