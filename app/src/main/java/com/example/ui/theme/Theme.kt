package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val NashDarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = CyberCyanMuted,
    onPrimaryContainer = CyberCyan,
    secondary = ThermalAmber,
    onSecondary = ObsidianVoid,
    secondaryContainer = DeepArmor,
    onSecondaryContainer = ThermalAmber,
    tertiary = EmeraldSync,
    onTertiary = ObsidianVoid,
    error = CrimsonOverdrive,
    onError = CrispIce,
    background = ObsidianVoid,
    onBackground = CrispIce,
    surface = TacticalGunmetal,
    onSurface = CrispIce,
    surfaceVariant = ElevatedCarbon,
    onSurfaceVariant = SlateText,
    outline = TacticalGridLine
)

@Composable
fun NashDevTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NashDarkColorScheme,
        typography = Typography,
        content = content
    )
}
