package com.example.raat.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Colors = darkColorScheme(
    primary = Rani, onPrimary = Kohl, secondary = Lichen, onSecondary = Pine,
    background = Pine, onBackground = Wool, surface = Pine, onSurface = Wool,
    surfaceContainer = Fir, surfaceContainerHigh = Seam, onSurfaceVariant = Lichen,
    outline = Seam, outlineVariant = Seam, error = Siren, onError = Wool,
)

/** Always dark: it is used outdoors at night, by people whose eyes have adjusted. */
@Composable
fun RaatTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Colors, typography = Typography, content = content)
