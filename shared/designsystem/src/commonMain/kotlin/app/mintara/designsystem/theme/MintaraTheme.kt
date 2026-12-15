package app.mintara.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class AccentPalette(val label: String) {
    MINT_SAGE("Mint Sage"),
    WARM_TERRACOTTA("Terracotta"),
    DEEP_COBALT("Cobalt"),
    PLUM_INK("Plum"),
}

data class MintaraThemeSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPalette: AccentPalette = AccentPalette.MINT_SAGE,
    val dynamicColorEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
)

data class MintaraSemanticColors(
    val positive: Color,
    val onPositive: Color,
    val positiveContainer: Color,
    val negative: Color,
    val onNegative: Color,
    val negativeContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val neutralBadge: Color,
    val onNeutralBadge: Color,
)

val LocalMintaraSemanticColors = staticCompositionLocalOf { lightSemanticColors() }
val LocalReducedMotion = staticCompositionLocalOf { false }

private fun lightSemanticColors() = MintaraSemanticColors(
    positive = Color(0xFF146C43),
    onPositive = Color(0xFFFFFFFF),
    positiveContainer = Color(0xFFD1F2E1),
    negative = Color(0xFFB42318),
    onNegative = Color(0xFFFFFFFF),
    negativeContainer = Color(0xFFFEE4E2),
    warning = Color(0xFF9A5B13),
    onWarning = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFEF0C7),
    neutralBadge = Color(0xFFE7ECE9),
    onNeutralBadge = Color(0xFF1F2B26),
)

private fun darkSemanticColors() = MintaraSemanticColors(
    positive = Color(0xFF6CE9A6),
    onPositive = Color(0xFF053321),
    positiveContainer = Color(0xFF0E442D),
    negative = Color(0xFFFDA29B),
    onNegative = Color(0xFF55160C),
    negativeContainer = Color(0xFF5A1D19),
    warning = Color(0xFFFEC84B),
    onWarning = Color(0xFF422006),
    warningContainer = Color(0xFF4E300B),
    neutralBadge = Color(0xFF28332E),
    onNeutralBadge = Color(0xFFDCE6E1),
)

internal fun mintaraColorScheme(palette: AccentPalette, darkTheme: Boolean): ColorScheme =
    when (palette) {
        AccentPalette.MINT_SAGE -> mintSageColorScheme(darkTheme)
        AccentPalette.WARM_TERRACOTTA -> terracottaColorScheme(darkTheme)
        AccentPalette.DEEP_COBALT -> cobaltColorScheme(darkTheme)
        AccentPalette.PLUM_INK -> plumInkColorScheme(darkTheme)
    }

private fun mintSageColorScheme(darkTheme: Boolean): ColorScheme = if (darkTheme) {
    darkColorScheme(
        primary = Color(0xFFB7DB7B),
        onPrimary = Color(0xFF1D3700),
        primaryContainer = Color(0xFF235205),
        onPrimaryContainer = Color(0xFFD9F7A3),
        secondary = Color(0xFFEAE7DC),
        onSecondary = Color(0xFF1F211A),
        secondaryContainer = Color(0xFF252820),
        onSecondaryContainer = Color(0xFFE6E4D9),
        tertiary = Color(0xFF8CC5FF),
        surface = Color(0xFF11120E),
        surfaceContainerLowest = Color(0xFF0C0D0A),
        surfaceContainerLow = Color(0xFF191B15),
        surfaceContainer = Color(0xFF20231B),
        surfaceContainerHigh = Color(0xFF292D23),
        surfaceContainerHighest = Color(0xFF33382C),
        onSurface = Color(0xFFF0EFE6),
        onSurfaceVariant = Color(0xFFB9BCB0),
    )
} else {
    lightColorScheme(
        primary = Color(0xFF235705),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD5F4A2),
        onPrimaryContainer = Color(0xFF0A2100),
        secondary = Color(0xFF4A5342),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE4E9DA),
        onSecondaryContainer = Color(0xFF161D11),
        tertiary = Color(0xFF064C8C),
        surface = Color(0xFFF6F5EE),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFECEAE0),
        surfaceContainer = Color(0xFFE5E3D8),
        surfaceContainerHigh = Color(0xFFDDDBD0),
        surfaceContainerHighest = Color(0xFFD5D3C7),
        onSurface = Color(0xFF171913),
        onSurfaceVariant = Color(0xFF44483D),
    )
}

private fun terracottaColorScheme(darkTheme: Boolean): ColorScheme = if (darkTheme) {
    darkColorScheme(
        primary = Color(0xFFFFB59D),
        onPrimary = Color(0xFF561F0E),
        primaryContainer = Color(0xFF733522),
        onPrimaryContainer = Color(0xFFFFDBD0),
        secondary = Color(0xFFE7BDB0),
        surface = Color(0xFF171210),
        surfaceContainerLow = Color(0xFF201A17),
        surfaceContainer = Color(0xFF271F1C),
        surfaceContainerHigh = Color(0xFF322926),
        onSurface = Color(0xFFF0DFDA),
        onSurfaceVariant = Color(0xFFD5C2BC),
    )
} else {
    lightColorScheme(
        primary = Color(0xFF9C4227),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFDBD0),
        onPrimaryContainer = Color(0xFF3A0B00),
        secondary = Color(0xFF77574D),
        surface = Color(0xFFFFF8F6),
        surfaceContainerLow = Color(0xFFFAF0EC),
        surfaceContainer = Color(0xFFF3E7E2),
        surfaceContainerHigh = Color(0xFFECDDD8),
        onSurface = Color(0xFF221A17),
        onSurfaceVariant = Color(0xFF53433E),
    )
}

private fun cobaltColorScheme(darkTheme: Boolean): ColorScheme = if (darkTheme) {
    darkColorScheme(
        primary = Color(0xFFADC6FF),
        onPrimary = Color(0xFF002E69),
        primaryContainer = Color(0xFF1D448F),
        onPrimaryContainer = Color(0xFFD8E2FF),
        secondary = Color(0xFFBFC6DC),
        surface = Color(0xFF111319),
        surfaceContainerLow = Color(0xFF191C24),
        surfaceContainer = Color(0xFF1F232D),
        surfaceContainerHigh = Color(0xFF292E3A),
        onSurface = Color(0xFFE2E5F0),
        onSurfaceVariant = Color(0xFFC3C6D4),
    )
} else {
    lightColorScheme(
        primary = Color(0xFF2855A8),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD8E2FF),
        onPrimaryContainer = Color(0xFF001A41),
        secondary = Color(0xFF565E71),
        surface = Color(0xFFF8F9FF),
        surfaceContainerLow = Color(0xFFF0F2FA),
        surfaceContainer = Color(0xFFE9ECF5),
        surfaceContainerHigh = Color(0xFFE1E5F0),
        onSurface = Color(0xFF191C22),
        onSurfaceVariant = Color(0xFF44474F),
    )
}

private fun plumInkColorScheme(darkTheme: Boolean): ColorScheme = if (darkTheme) {
    darkColorScheme(
        primary = Color(0xFFE8B5FF),
        onPrimary = Color(0xFF3E005B),
        primaryContainer = Color(0xFF5D1384),
        onPrimaryContainer = Color(0xFFF7D8FF),
        secondary = Color(0xFFF6B7D1),
        surface = Color(0xFF131115),
        surfaceContainerLow = Color(0xFF1C1820),
        surfaceContainer = Color(0xFF241F29),
        surfaceContainerHigh = Color(0xFF2E2735),
        onSurface = Color(0xFFF0E8F5),
        onSurfaceVariant = Color(0xFFC9BFD0),
    )
} else {
    lightColorScheme(
        primary = Color(0xFF8C14C8),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFF7D8FF),
        onPrimaryContainer = Color(0xFF31004B),
        secondary = Color(0xFF6B5373),
        surface = Color(0xFFFCF7FF),
        surfaceContainerLow = Color(0xFFF4EBF9),
        surfaceContainer = Color(0xFFEDE2F3),
        surfaceContainerHigh = Color(0xFFE5D8EC),
        onSurface = Color(0xFF1E1922),
        onSurfaceVariant = Color(0xFF4B4352),
    )
}

@Composable
expect fun platformDynamicColorScheme(darkTheme: Boolean): ColorScheme?

@Composable
fun MintaraTheme(
    settings: MintaraThemeSettings = MintaraThemeSettings(),
    content: @Composable () -> Unit,
) {
    val darkTheme = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val dynamicScheme = if (settings.dynamicColorEnabled) {
        platformDynamicColorScheme(darkTheme = darkTheme)
    } else {
        null
    }

    val colorScheme = dynamicScheme ?: mintaraColorScheme(
        palette = settings.accentPalette,
        darkTheme = darkTheme,
    )
    val semanticColors = if (darkTheme) darkSemanticColors() else lightSemanticColors()

    CompositionLocalProvider(
        LocalMintaraSemanticColors provides semanticColors,
        LocalReducedMotion provides settings.reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MintaraTypography,
            shapes = MintaraShapes,
            content = content,
        )
    }
}
