package com.example.raat.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

/**
 * Dark by default: it is used outdoors at night, by people whose eyes have adjusted. Light when the phone
 * is set to light, or when chosen in the profile.
 */
@Composable
fun RaatTheme(dark: Boolean = true, content: @Composable () -> Unit) {
    Look.dark = dark
    val colors = if (dark) darkColorScheme(
        primary = Rani, onPrimary = Kohl, secondary = Lichen, onSecondary = Pine,
        background = Pine, onBackground = Wool, surface = Pine, onSurface = Wool,
        surfaceContainer = Fir, surfaceContainerHigh = Seam, onSurfaceVariant = Lichen,
        outline = Seam, outlineVariant = Seam, error = Siren, onError = Cream,
    ) else lightColorScheme(
        primary = Rani, onPrimary = Kohl, secondary = Lichen, onSecondary = Pine,
        background = Pine, onBackground = Wool, surface = Pine, onSurface = Wool,
        surfaceContainer = Fir, surfaceContainerHigh = Seam, onSurfaceVariant = Lichen,
        outline = Seam, outlineVariant = Seam, error = Siren, onError = Cream,
    )
    MaterialTheme(colorScheme = colors, typography = Typography, content = content)
}
