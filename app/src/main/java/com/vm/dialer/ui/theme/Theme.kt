package com.vm.dialer.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.vm.dialer.core.model.AccentColor
import com.vm.dialer.core.model.ThemeMode

@Composable
fun VmDialerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    amoledBlack: Boolean = false,
    accentColor: AccentColor = AccentColor.TEAL,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val palette = VmColors.accentPalette(accentColor)

    val colorScheme = if (useDark) {
        val bg = if (amoledBlack) VmColors.AmoledBackground else VmColors.DarkBackground
        val surface = if (amoledBlack) VmColors.AmoledSurface else VmColors.DarkSurface
        val high = if (amoledBlack) VmColors.AmoledSurfaceHigh else VmColors.DarkSurfaceHigh
        darkColorScheme(
            primary = palette.primaryDark,
            onPrimary = Color(0xFF00201B),
            primaryContainer = palette.containerDark,
            onPrimaryContainer = palette.onContainerDark,
            secondary = palette.primaryDark,
            secondaryContainer = palette.containerDark,
            onSecondaryContainer = palette.onContainerDark,
            background = bg,
            onBackground = VmColors.DarkOnSurface,
            surface = surface,
            onSurface = VmColors.DarkOnSurface,
            surfaceVariant = high,
            onSurfaceVariant = VmColors.DarkOnSurfaceVariant,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surface,
            surfaceContainer = surface,
            surfaceContainerHigh = high,
            surfaceContainerHighest = if (amoledBlack) Color(0xFF1D2422) else VmColors.DarkSurfaceHighest,
            outline = VmColors.DarkOutline,
            outlineVariant = if (amoledBlack) Color(0xFF1F2725) else Color(0xFF283330),
            error = VmColors.CallRedLight
        )
    } else {
        lightColorScheme(
            primary = palette.primaryLight,
            onPrimary = Color.White,
            primaryContainer = palette.containerLight,
            onPrimaryContainer = palette.onContainerLight,
            secondary = palette.primaryLight,
            secondaryContainer = palette.containerLight,
            onSecondaryContainer = palette.onContainerLight,
            background = VmColors.LightBackground,
            onBackground = VmColors.LightOnSurface,
            surface = VmColors.LightSurface,
            onSurface = VmColors.LightOnSurface,
            surfaceVariant = VmColors.LightSurfaceLow,
            onSurfaceVariant = VmColors.LightOnSurfaceVariant,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = VmColors.LightSurfaceLow,
            surfaceContainer = VmColors.LightSurface,
            surfaceContainerHigh = VmColors.LightSurfaceHigh,
            surfaceContainerHighest = VmColors.LightSurfaceHighest,
            outline = VmColors.LightOutline,
            outlineVariant = Color(0xFFE1E8E5),
            error = VmColors.CallRed
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VmTypography,
        content = content
    )
}
