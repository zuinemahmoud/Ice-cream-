package com.example.ui.theme

import android.content.Context
import android.content.res.Configuration

enum class ThemeMode(
    val label: String,
    val shortLabel: String,
    val previewBg: Int,
    val previewAccent: Int,
    val isDarkMode: Boolean
) {
    DARK("Sombre", "Sombre", 0xFF0B1220.toInt(), 0xFF38BDF8.toInt(), true),
    BLACK("Noir (Nuit)", "Noir", 0xFF000000.toInt(), 0xFF38BDF8.toInt(), true),
    EMERALD("Émeraude", "Émeraude", 0xFF061612.toInt(), 0xFFD4AF37.toInt(), true),
    OCEAN("Océan (Nuit)", "Océan", 0xFF041421.toInt(), 0xFF22D3EE.toInt(), true),
    MIDNIGHT("Minuit (Violet)", "Minuit", 0xFF110C1F.toInt(), 0xFFA78BFA.toInt(), true),
    LIGHT("Blanc (Clair)", "Blanc", 0xFFFFFFFF.toInt(), 0xFF0284C7.toInt(), false),
    SEPIA("Sépia (Papier)", "Sépia", 0xFFF5EFE2.toInt(), 0xFF7C4D1E.toInt(), false),
    SAND("Sable (Doré)", "Sable", 0xFFFBF7F0.toInt(), 0xFF8A5A1A.toInt(), false),
    SLATE("Ardoise (Doux)", "Ardoise", 0xFFEDF1F5.toInt(), 0xFF334155.toInt(), false),
    SYSTEM("Système", "Auto", 0xFF334155.toInt(), 0xFF34D399.toInt(), true)
}

data class IcePalette(
    val isDark: Boolean,
    val background: Int,
    val surface: Int,
    val surfaceLow: Int,
    val surfaceContainer: Int,
    val surfaceHigh: Int,
    val outline: Int,
    val outlineVariant: Int,
    val primary: Int,
    val onPrimary: Int,
    val primaryContainer: Int,
    val onPrimaryContainer: Int,
    val secondary: Int,
    val onSecondary: Int,
    val secondaryContainer: Int,
    val onSecondaryContainer: Int,
    val tertiary: Int,
    val tertiaryContainer: Int,
    val onTertiaryContainer: Int,
    val onBackground: Int,
    val onSurfaceVariant: Int,
    val error: Int,
    val errorContainer: Int,
    val onErrorContainer: Int,
    val cloudAccent: Int,
    val localAccent: Int,
    val backupAccent: Int
)

object IceThemePalettes {

    private val dark = IcePalette(
        isDark = true,
        background = 0xFF0B1220.toInt(),
        surface = 0xFF10192B.toInt(),
        surfaceLow = 0xFF131E33.toInt(),
        surfaceContainer = 0xFF17243C.toInt(),
        surfaceHigh = 0xFF1E2F4D.toInt(),
        outline = 0xFF334A6E.toInt(),
        outlineVariant = 0xFF1E2F4A.toInt(),
        primary = 0xFF38BDF8.toInt(),
        onPrimary = 0xFF031B2A.toInt(),
        primaryContainer = 0xFF0C4A6E.toInt(),
        onPrimaryContainer = 0xFFE0F2FE.toInt(),
        secondary = 0xFF34D399.toInt(),
        onSecondary = 0xFF022C22.toInt(),
        secondaryContainer = 0xFF064E3B.toInt(),
        onSecondaryContainer = 0xFFD1FAE5.toInt(),
        tertiary = 0xFFFBBF24.toInt(),
        tertiaryContainer = 0xFF78350F.toInt(),
        onTertiaryContainer = 0xFFFEF3C7.toInt(),
        onBackground = 0xFFE6EEF8.toInt(),
        onSurfaceVariant = 0xFF9CB0CC.toInt(),
        error = 0xFFF87171.toInt(),
        errorContainer = 0xFF7F1D1D.toInt(),
        onErrorContainer = 0xFFFEE2E2.toInt(),
        cloudAccent = 0xFF38BDF8.toInt(),
        localAccent = 0xFF34D399.toInt(),
        backupAccent = 0xFFFBBF24.toInt()
    )

    private val pureBlack = dark.copy(
        background = 0xFF000000.toInt(),
        surface = 0xFF000000.toInt(),
        surfaceLow = 0xFF090B0E.toInt(),
        surfaceContainer = 0xFF101318.toInt(),
        surfaceHigh = 0xFF181C24.toInt(),
        outline = 0xFF272C36.toInt(),
        outlineVariant = 0xFF1C2029.toInt(),
        onBackground = 0xFFE5E7EB.toInt(),
        onSurfaceVariant = 0xFF9CA3AF.toInt()
    )

    private val emerald = dark.copy(
        background = 0xFF061612.toInt(),
        surface = 0xFF0A1F19.toInt(),
        surfaceLow = 0xFF0E261F.toInt(),
        surfaceContainer = 0xFF133028.toInt(),
        surfaceHigh = 0xFF1A3D33.toInt(),
        outline = 0xFF2E5C4E.toInt(),
        outlineVariant = 0xFF1D4035.toInt(),
        primary = 0xFF34D399.toInt(),
        onPrimary = 0xFF032319.toInt(),
        primaryContainer = 0xFF064E3B.toInt(),
        onPrimaryContainer = 0xFFD1FAE5.toInt(),
        secondary = 0xFFD4AF37.toInt(),
        onSecondary = 0xFF1F1600.toInt(),
        secondaryContainer = 0xFF423309.toInt(),
        onSecondaryContainer = 0xFFFEF3C7.toInt(),
        onBackground = 0xFFE7F5EF.toInt(),
        onSurfaceVariant = 0xFF9AC0B2.toInt()
    )

    private val ocean = dark.copy(
        background = 0xFF041421.toInt(),
        surface = 0xFF071D30.toInt(),
        surfaceLow = 0xFF0B253B.toInt(),
        surfaceContainer = 0xFF10304B.toInt(),
        surfaceHigh = 0xFF163D5E.toInt(),
        outline = 0xFF265780.toInt(),
        outlineVariant = 0xFF193C59.toInt(),
        primary = 0xFF22D3EE.toInt(),
        onPrimary = 0xFF00232B.toInt(),
        primaryContainer = 0xFF0B4F66.toInt(),
        onPrimaryContainer = 0xFFCFFAFE.toInt(),
        secondary = 0xFF60A5FA.toInt(),
        onBackground = 0xFFE6F4FA.toInt(),
        onSurfaceVariant = 0xFF96BBD0.toInt()
    )

    private val midnight = dark.copy(
        background = 0xFF110C1F.toInt(),
        surface = 0xFF18112B.toInt(),
        surfaceLow = 0xFF1F1636.toInt(),
        surfaceContainer = 0xFF261C42.toInt(),
        surfaceHigh = 0xFF312454.toInt(),
        outline = 0xFF4D3B7A.toInt(),
        outlineVariant = 0xFF342657.toInt(),
        primary = 0xFFA78BFA.toInt(),
        onPrimary = 0xFF1E1047.toInt(),
        primaryContainer = 0xFF3B2870.toInt(),
        onPrimaryContainer = 0xFFEDE9FE.toInt(),
        secondary = 0xFFF472B6.toInt(),
        onBackground = 0xFFF1ECFF.toInt(),
        onSurfaceVariant = 0xFFB3A5D4.toInt()
    )

    private val light = IcePalette(
        isDark = false,
        background = 0xFFFFFFFF.toInt(),
        surface = 0xFFFFFFFF.toInt(),
        surfaceLow = 0xFFF8FAFC.toInt(),
        surfaceContainer = 0xFFF1F5F9.toInt(),
        surfaceHigh = 0xFFE2E8F0.toInt(),
        outline = 0xFF94ABC8.toInt(),
        outlineVariant = 0xFFC8D7E8.toInt(),
        primary = 0xFF0284C7.toInt(),
        onPrimary = 0xFFFFFFFF.toInt(),
        primaryContainer = 0xFFE0F2FE.toInt(),
        onPrimaryContainer = 0xFF075985.toInt(),
        secondary = 0xFF059669.toInt(),
        onSecondary = 0xFFFFFFFF.toInt(),
        secondaryContainer = 0xFFD1FAE5.toInt(),
        onSecondaryContainer = 0xFF065F46.toInt(),
        tertiary = 0xFFB45309.toInt(),
        tertiaryContainer = 0xFFFEF3C7.toInt(),
        onTertiaryContainer = 0xFF78350F.toInt(),
        onBackground = 0xFF0F172A.toInt(),
        onSurfaceVariant = 0xFF475569.toInt(),
        error = 0xFFDC2626.toInt(),
        errorContainer = 0xFFFEE2E2.toInt(),
        onErrorContainer = 0xFF7F1D1D.toInt(),
        cloudAccent = 0xFF0284C7.toInt(),
        localAccent = 0xFF059669.toInt(),
        backupAccent = 0xFFD97706.toInt()
    )

    private val sepia = light.copy(
        background = 0xFFF5EFE2.toInt(),
        surface = 0xFFFAF5EA.toInt(),
        surfaceLow = 0xFFF2EBDC.toInt(),
        surfaceContainer = 0xFFEAE1CF.toInt(),
        surfaceHigh = 0xFFE1D6C1.toInt(),
        outline = 0xFFB4A38A.toInt(),
        outlineVariant = 0xFFD8CCB8.toInt(),
        primary = 0xFF7C4D1E.toInt(),
        onPrimary = 0xFFFFFBF2.toInt(),
        primaryContainer = 0xFFEAD9BF.toInt(),
        onPrimaryContainer = 0xFF3E240B.toInt(),
        secondary = 0xFF2E6F52.toInt(),
        onBackground = 0xFF2C2217.toInt(),
        onSurfaceVariant = 0xFF665643.toInt()
    )

    private val sand = light.copy(
        background = 0xFFFBF7F0.toInt(),
        surface = 0xFFFFFFFF.toInt(),
        surfaceLow = 0xFFF7F1E5.toInt(),
        surfaceContainer = 0xFFEFE6D6.toInt(),
        surfaceHigh = 0xFFE6DAC5.toInt(),
        outline = 0xFFB8A98E.toInt(),
        outlineVariant = 0xFFDFD3BF.toInt(),
        primary = 0xFF8A5A1A.toInt(),
        onPrimary = 0xFFFFFFFF.toInt(),
        primaryContainer = 0xFFF5E6C8.toInt(),
        onPrimaryContainer = 0xFF422905.toInt(),
        secondary = 0xFF0F766E.toInt(),
        onBackground = 0xFF231C12.toInt(),
        onSurfaceVariant = 0xFF6B5D4A.toInt()
    )

    private val slate = light.copy(
        background = 0xFFEDF1F5.toInt(),
        surface = 0xFFF7F9FC.toInt(),
        surfaceLow = 0xFFE6ECF2.toInt(),
        surfaceContainer = 0xFFDFE6EE.toInt(),
        surfaceHigh = 0xFFD5DEE8.toInt(),
        outline = 0xFF98A8BA.toInt(),
        outlineVariant = 0xFFC5D0DD.toInt(),
        primary = 0xFF334155.toInt(),
        onPrimary = 0xFFFFFFFF.toInt(),
        primaryContainer = 0xFFD8E2EE.toInt(),
        onPrimaryContainer = 0xFF0F172A.toInt(),
        secondary = 0xFF0D9488.toInt(),
        onBackground = 0xFF1E293B.toInt(),
        onSurfaceVariant = 0xFF475569.toInt()
    )

    fun resolve(context: Context, mode: ThemeMode): IcePalette {
        return when (mode) {
            ThemeMode.DARK -> dark
            ThemeMode.BLACK -> pureBlack
            ThemeMode.EMERALD -> emerald
            ThemeMode.OCEAN -> ocean
            ThemeMode.MIDNIGHT -> midnight
            ThemeMode.LIGHT -> light
            ThemeMode.SEPIA -> sepia
            ThemeMode.SAND -> sand
            ThemeMode.SLATE -> slate
            ThemeMode.SYSTEM -> {
                val nightFlags = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                if (nightFlags == Configuration.UI_MODE_NIGHT_YES) dark else light
            }
        }
    }
}
