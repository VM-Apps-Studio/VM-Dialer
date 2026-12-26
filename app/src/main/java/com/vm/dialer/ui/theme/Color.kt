package com.vm.dialer.ui.theme

import androidx.compose.ui.graphics.Color
import com.vm.dialer.core.model.AccentColor

data class AccentPalette(
    val primaryLight: Color,
    val containerLight: Color,
    val onContainerLight: Color,
    val primaryDark: Color,
    val containerDark: Color,
    val onContainerDark: Color
)

object VmColors {
    // Neutral Light Surfaces
    val LightBackground = Color(0xFFF6F8F7)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceLow = Color(0xFFF0F4F2)
    val LightSurfaceHigh = Color(0xFFE7ECEA)
    val LightSurfaceHighest = Color(0xFFDDE4E1)
    val LightOnSurface = Color(0xFF141C1A)
    val LightOnSurfaceVariant = Color(0xFF53605C)
    val LightOutline = Color(0xFFCBD4D1)

    // Neutral Dark Surfaces
    val DarkBackground = Color(0xFF0E1312)
    val DarkSurface = Color(0xFF161D1B)
    val DarkSurfaceLow = Color(0xFF1B2321)
    val DarkSurfaceHigh = Color(0xFF232D2A)
    val DarkSurfaceHighest = Color(0xFF2C3835)
    val DarkOnSurface = Color(0xFFEAF0EE)
    val DarkOnSurfaceVariant = Color(0xFF9EB0AA)
    val DarkOutline = Color(0xFF394642)

    // AMOLED Pure Black
    val AmoledBackground = Color(0xFF000000)
    val AmoledSurface = Color(0xFF0B0E0D)
    val AmoledSurfaceHigh = Color(0xFF141A18)

    // Semantic Call Status Colors (always paired with icon + text, never color alone)
    val CallGreen = Color(0xFF15803D)
    val CallGreenLight = Color(0xFF22C55E)
    val CallRed = Color(0xFFDC2626)
    val CallRedLight = Color(0xFFEF4444)
    val CallAmber = Color(0xFFB45309)
    val CallBlue = Color(0xFF1D4ED8)

    fun accentPalette(accent: AccentColor): AccentPalette = when (accent) {
        AccentColor.TEAL -> AccentPalette(
            primaryLight = Color(0xFF0F6B5E),
            containerLight = Color(0xFFD6F1EC),
            onContainerLight = Color(0xFF073B34),
            primaryDark = Color(0xFF5CD1BE),
            containerDark = Color(0xFF104940),
            onContainerDark = Color(0xFFB5F2E8)
        )
        AccentColor.BLUE -> AccentPalette(
            primaryLight = Color(0xFF1D56B8),
            containerLight = Color(0xFFDCE8FC),
            onContainerLight = Color(0xFF0B2C66),
            primaryDark = Color(0xFF8AB4F8),
            containerDark = Color(0xFF163B7A),
            onContainerDark = Color(0xFFD2E3FC)
        )
        AccentColor.GREEN -> AccentPalette(
            primaryLight = Color(0xFF1F6E3D),
            containerLight = Color(0xFFD7F2DF),
            onContainerLight = Color(0xFF0C3D1F),
            primaryDark = Color(0xFF72D492),
            containerDark = Color(0xFF144B2A),
            onContainerDark = Color(0xFFBCEFD0)
        )
        AccentColor.SAFFRON -> AccentPalette(
            primaryLight = Color(0xFFB85014),
            containerLight = Color(0xFFFDE6D5),
            onContainerLight = Color(0xFF5F2404),
            primaryDark = Color(0xFFFFB27D),
            containerDark = Color(0xFF6B2D08),
            onContainerDark = Color(0xFFFFDEC7)
        )
        AccentColor.PURPLE -> AccentPalette(
            primaryLight = Color(0xFF673AB7),
            containerLight = Color(0xFFEDE2FC),
            onContainerLight = Color(0xFF331469),
            primaryDark = Color(0xFFC5A8FF),
            containerDark = Color(0xFF42227A),
            onContainerDark = Color(0xFFE7DAFF)
        )
        AccentColor.ROSE -> AccentPalette(
            primaryLight = Color(0xFFB4235A),
            containerLight = Color(0xFFFCE0EB),
            onContainerLight = Color(0xFF5B0D2B),
            primaryDark = Color(0xFFFF9EC2),
            containerDark = Color(0xFF691436),
            onContainerDark = Color(0xFFFFD8E7)
        )
    }
}
