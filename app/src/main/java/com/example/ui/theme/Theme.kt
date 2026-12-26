package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = GlacialCyanPrimary,
    onPrimary = GlacialCyanOnPrimary,
    primaryContainer = GlacialCyanContainer,
    onPrimaryContainer = GlacialCyanOnContainer,
    secondary = LocalEmeraldSecondary,
    onSecondary = LocalEmeraldOnSecondary,
    secondaryContainer = LocalEmeraldContainer,
    onSecondaryContainer = LocalEmeraldOnContainer,
    tertiary = BackupAmberTertiary,
    onTertiary = BackupAmberOnTertiary,
    tertiaryContainer = BackupAmberContainer,
    onTertiaryContainer = BackupAmberOnContainer,
    background = IceDarkBackground,
    onBackground = IceDarkOnBackground,
    surface = IceDarkSurface,
    onSurface = IceDarkOnBackground,
    surfaceVariant = IceDarkSurfaceVariant,
    onSurfaceVariant = IceDarkOnSurfaceVariant,
    surfaceContainerLow = IceDarkSurfaceContainerLow,
    surfaceContainer = IceDarkSurfaceContainer,
    surfaceContainerHigh = IceDarkSurfaceContainerHigh,
    outline = IceDarkOutline,
    outlineVariant = IceDarkOutlineVariant,
    error = IceDarkError,
    errorContainer = IceDarkErrorContainer,
    onErrorContainer = IceDarkOnErrorContainer
)

// Mode Noir (Nuit profonde / Pure Black for comfortable night reading on tablet)
private val PureBlackColorScheme = darkColorScheme(
    primary = GlacialCyanPrimary,
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF082F49),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = LocalEmeraldSecondary,
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF052E24),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = BackupAmberTertiary,
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF451A03),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF000000),
    onBackground = Color(0xFFE5E7EB),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFE5E7EB),
    surfaceVariant = Color(0xFF111318),
    onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainerLow = Color(0xFF090B0E),
    surfaceContainer = Color(0xFF101318),
    surfaceContainerHigh = Color(0xFF181C24),
    outline = Color(0xFF272C36),
    outlineVariant = Color(0xFF1C2029),
    error = IceDarkError,
    errorContainer = IceDarkErrorContainer,
    onErrorContainer = IceDarkOnErrorContainer
)

private val LightColorScheme = lightColorScheme(
    primary = GlacialBluePrimaryLight,
    onPrimary = GlacialBlueOnPrimaryLight,
    primaryContainer = GlacialBlueContainerLight,
    onPrimaryContainer = GlacialBlueOnContainerLight,
    secondary = LocalEmeraldSecondaryLight,
    onSecondary = LocalEmeraldOnSecondaryLight,
    secondaryContainer = LocalEmeraldContainerLight,
    onSecondaryContainer = LocalEmeraldOnContainerLight,
    tertiary = BackupAmberTertiaryLight,
    onTertiary = BackupAmberOnTertiaryLight,
    tertiaryContainer = BackupAmberContainerLight,
    onTertiaryContainer = BackupAmberOnContainerLight,
    background = Color(0xFFFFFFFF),
    onBackground = IceLightOnBackground,
    surface = Color(0xFFFFFFFF),
    onSurface = IceLightOnBackground,
    surfaceVariant = IceLightSurfaceVariant,
    onSurfaceVariant = IceLightOnSurfaceVariant,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = IceLightOutline,
    outlineVariant = IceLightOutlineVariant,
    error = IceLightError,
    errorContainer = IceLightErrorContainer,
    onErrorContainer = IceLightOnErrorContainer
)

// Mode Sépia (Papier chaud anti-fatigue visuelle pour longue lecture)
private val SepiaColorScheme = lightColorScheme(
    primary = SepiaPrimary,
    onPrimary = SepiaOnPrimary,
    primaryContainer = SepiaPrimaryContainer,
    onPrimaryContainer = SepiaOnPrimaryContainer,
    secondary = SepiaSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6EAE0),
    onSecondaryContainer = Color(0xFF0E3B27),
    tertiary = BackupAmberTertiaryLight,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF7E5BC),
    onTertiaryContainer = Color(0xFF4E2D06),
    background = SepiaBackground,
    onBackground = SepiaOnBackground,
    surface = SepiaSurface,
    onSurface = SepiaOnBackground,
    surfaceVariant = SepiaSurfaceContainer,
    onSurfaceVariant = SepiaOnSurfaceVariant,
    surfaceContainerLow = SepiaSurfaceLow,
    surfaceContainer = SepiaSurfaceContainer,
    surfaceContainerHigh = SepiaSurfaceHigh,
    outline = SepiaOutline,
    outlineVariant = SepiaOutlineVariant,
    error = IceLightError,
    errorContainer = IceLightErrorContainer,
    onErrorContainer = IceLightOnErrorContainer
)

// Mode Émeraude (Bibliothèque islamique nocturne vert profond & or)
private val EmeraldColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = EmeraldOnPrimary,
    primaryContainer = EmeraldPrimaryContainer,
    onPrimaryContainer = EmeraldOnPrimaryContainer,
    secondary = EmeraldGold,
    onSecondary = Color(0xFF1F1600),
    secondaryContainer = EmeraldGoldContainer,
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = GlacialCyanPrimary,
    onTertiary = Color(0xFF031B2A),
    tertiaryContainer = Color(0xFF0C4A6E),
    onTertiaryContainer = Color(0xFFE0F2FE),
    background = EmeraldBackground,
    onBackground = EmeraldOnBackground,
    surface = EmeraldSurface,
    onSurface = EmeraldOnBackground,
    surfaceVariant = EmeraldSurfaceContainer,
    onSurfaceVariant = EmeraldOnSurfaceVariant,
    surfaceContainerLow = EmeraldSurfaceLow,
    surfaceContainer = EmeraldSurfaceContainer,
    surfaceContainerHigh = EmeraldSurfaceHigh,
    outline = EmeraldOutline,
    outlineVariant = EmeraldOutlineVariant,
    error = IceDarkError,
    errorContainer = IceDarkErrorContainer,
    onErrorContainer = IceDarkOnErrorContainer
)

// Mode Sable (Lumière douce dorée)
private val SandColorScheme = lightColorScheme(
    primary = SandPrimary,
    onPrimary = SandOnPrimary,
    primaryContainer = SandPrimaryContainer,
    onPrimaryContainer = SandOnPrimaryContainer,
    secondary = SandSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF134E4A),
    tertiary = GlacialBluePrimaryLight,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = GlacialBlueContainerLight,
    onTertiaryContainer = GlacialBlueOnContainerLight,
    background = SandBackground,
    onBackground = SandOnBackground,
    surface = SandSurface,
    onSurface = SandOnBackground,
    surfaceVariant = SandSurfaceContainer,
    onSurfaceVariant = SandOnSurfaceVariant,
    surfaceContainerLow = SandSurfaceLow,
    surfaceContainer = SandSurfaceContainer,
    surfaceContainerHigh = SandSurfaceHigh,
    outline = SandOutline,
    outlineVariant = SandOutlineVariant,
    error = IceLightError,
    errorContainer = IceLightErrorContainer,
    onErrorContainer = IceLightOnErrorContainer
)

val IceShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class IceSemanticColors(
    val cloud: Color,
    val local: Color,
    val backup: Color,
    val isDark: Boolean
)

val LocalIceSemanticColors = staticCompositionLocalOf {
    IceSemanticColors(
        cloud = EngineCloudDark,
        local = EngineLocalDark,
        backup = EngineBackupDark,
        isDark = true
    )
}

enum class ThemeMode(
    val label: String,
    val shortLabel: String,
    val previewBg: Color,
    val previewAccent: Color,
    val isDarkMode: Boolean
) {
    DARK("Sombre", "Sombre", IceDarkBackground, GlacialCyanPrimary, true),
    BLACK("Noir (Nuit)", "Noir", Color(0xFF000000), GlacialCyanPrimary, true),
    EMERALD("Émeraude", "Émeraude", EmeraldBackground, EmeraldGold, true),
    LIGHT("Blanc (Clair)", "Blanc", Color(0xFFFFFFFF), GlacialBluePrimaryLight, false),
    SEPIA("Sépia (Papier)", "Sépia", SepiaBackground, SepiaPrimary, false),
    SAND("Sable (Doré)", "Sable", SandBackground, SandPrimary, false),
    SYSTEM("Système", "Auto", Color(0xFF334155), LocalEmeraldSecondary, true)
}

@Composable
fun IceAiHybridTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        else -> themeMode.isDarkMode
    }
    val colorScheme = when (themeMode) {
        ThemeMode.BLACK -> PureBlackColorScheme
        ThemeMode.DARK -> DarkColorScheme
        ThemeMode.EMERALD -> EmeraldColorScheme
        ThemeMode.LIGHT -> LightColorScheme
        ThemeMode.SEPIA -> SepiaColorScheme
        ThemeMode.SAND -> SandColorScheme
        ThemeMode.SYSTEM -> if (isDark) DarkColorScheme else LightColorScheme
    }
    val semantic = IceSemanticColors(
        cloud = if (isDark) EngineCloudDark else EngineCloudLight,
        local = if (isDark) EngineLocalDark else EngineLocalLight,
        backup = if (isDark) EngineBackupDark else EngineBackupLight,
        isDark = isDark
    )

    CompositionLocalProvider(LocalIceSemanticColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = IceTypography,
            shapes = IceShapes,
            content = content
        )
    }
}
