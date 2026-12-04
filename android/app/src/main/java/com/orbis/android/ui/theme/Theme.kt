package com.orbis.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// PlayStation / Orbis-inspired palette: Deep Midnight Navy + Luminous Electric Blue
private val OrbisDarkColors = darkColorScheme(
    primary = Color(0xFF4C9AFF),
    onPrimary = Color(0xFF002454),
    primaryContainer = Color(0xFF10356B),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF003247),
    secondaryContainer = Color(0xFF0D3D56),
    onSecondaryContainer = Color(0xFFC9EEFF),
    tertiary = Color(0xFF7DD3FC),
    background = Color(0xFF090E1A),
    onBackground = Color(0xFFE6ECF8),
    surface = Color(0xFF0E1526),
    onSurface = Color(0xFFE6ECF8),
    surfaceVariant = Color(0xFF17223B),
    onSurfaceVariant = Color(0xFFA8B6D1),
    surfaceContainerLowest = Color(0xFF070B14),
    surfaceContainerLow = Color(0xFF10182B),
    surfaceContainer = Color(0xFF141E35),
    surfaceContainerHigh = Color(0xFF1B2742),
    surfaceContainerHighest = Color(0xFF233252),
    outline = Color(0xFF344569),
    outlineVariant = Color(0xFF212E4A),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF470000),
    errorContainer = Color(0xFF5C1515),
    onErrorContainer = Color(0xFFFFDAD6)
)

private val OrbisLightColors = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E7FF),
    onPrimaryContainer = Color(0xFF001B44),
    secondary = Color(0xFF0277BD),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDEEFF),
    onSecondaryContainer = Color(0xFF002840),
    tertiary = Color(0xFF006A6A),
    background = Color(0xFFF4F7FC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE5ECF6),
    onSurfaceVariant = Color(0xFF475569),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFE),
    surfaceContainer = Color(0xFFEFF4FB),
    surfaceContainerHigh = Color(0xFFE6EEF9),
    surfaceContainerHighest = Color(0xFFDCE6F5),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFCBD5E1),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val OrbisTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )
)

enum class ThemePreference { SYSTEM, DARK, LIGHT }

@Composable
fun OrbisTheme(
    preference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val dark = when (preference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
    }
    MaterialTheme(
        colorScheme = if (dark) OrbisDarkColors else OrbisLightColors,
        typography = OrbisTypography,
        content = content
    )
}
