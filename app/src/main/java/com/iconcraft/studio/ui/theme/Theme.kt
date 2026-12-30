package com.iconcraft.studio.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColors = darkColorScheme(
    primary = Color(0xFF93B4FF),
    onPrimary = Color(0xFF0A2454),
    primaryContainer = Color(0xFF1E396E),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFFC3B1FF),
    onSecondary = Color(0xFF281C54),
    background = Color(0xFF0F1218),
    onBackground = Color(0xFFE7EAF2),
    surface = Color(0xFF151922),
    onSurface = Color(0xFFE7EAF2),
    surfaceVariant = Color(0xFF212734),
    onSurfaceVariant = Color(0xFFB7C0D4),
    outline = Color(0xFF394256)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF3762C4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF0B2356),
    secondary = Color(0xFF6B53B8),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF171B24),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171B24),
    surfaceVariant = Color(0xFFE9EDF5),
    onSurfaceVariant = Color(0xFF4B556B),
    outline = Color(0xFFC6CEDE)
)

@Composable
fun IconCraftTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
