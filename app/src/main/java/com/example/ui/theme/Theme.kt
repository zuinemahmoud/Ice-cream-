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
    background = IceLightBackground,
    onBackground = IceLightOnBackground,
    surface = IceLightSurface,
    onSurface = IceLightOnBackground,
    surfaceVariant = IceLightSurfaceVariant,
    onSurfaceVariant = IceLightOnSurfaceVariant,
    surfaceContainerLow = IceLightSurfaceContainerLow,
    surfaceContainer = IceLightSurfaceContainer,
    surfaceContainerHigh = IceLightSurfaceContainerHigh,
    outline = IceLightOutline,
    outlineVariant = IceLightOutlineVariant,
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

enum class ThemeMode { SYSTEM, DARK, LIGHT }

@Composable
fun IceAiHybridTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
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
