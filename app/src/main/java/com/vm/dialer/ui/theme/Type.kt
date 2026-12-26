package com.vm.dialer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp

private val DefaultLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

@Suppress("DEPRECATION")
private val DefaultPlatformStyle = PlatformTextStyle(includeFontPadding = false)

private fun vmStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight = FontWeight.Normal,
    letterSpacing: Float = 0f
): TextStyle = TextStyle(
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    fontWeight = weight,
    letterSpacing = letterSpacing.sp,
    platformStyle = DefaultPlatformStyle,
    lineHeightStyle = DefaultLineHeightStyle
)

val VmTypography = Typography(
    displaySmall = vmStyle(30, 38, FontWeight.SemiBold, -0.2f),
    headlineMedium = vmStyle(24, 32, FontWeight.SemiBold, -0.1f),
    headlineSmall = vmStyle(20, 28, FontWeight.SemiBold),
    titleLarge = vmStyle(18, 26, FontWeight.SemiBold),
    titleMedium = vmStyle(16, 24, FontWeight.Medium),
    titleSmall = vmStyle(14, 20, FontWeight.Medium),
    bodyLarge = vmStyle(15, 22, FontWeight.Normal),
    bodyMedium = vmStyle(14, 20, FontWeight.Normal),
    bodySmall = vmStyle(12, 18, FontWeight.Normal),
    labelLarge = vmStyle(14, 20, FontWeight.Medium),
    labelMedium = vmStyle(12, 16, FontWeight.Medium),
    labelSmall = vmStyle(11, 14, FontWeight.Medium)
)
