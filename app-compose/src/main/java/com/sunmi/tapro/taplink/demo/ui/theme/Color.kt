package com.sunmi.tapro.taplink.demo.ui.theme

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// SUNMI brand primary: official VI v1.5, color environment (page 20), RGB #FF6000.
// Source: https://cdn.sunmi.com/public/generalfile/mgt_import/4ba3f991557e4910941504c50ebcbee6.pdf
val SunmiOrange = Color(0xFFFF6000)

// Primary colors - SUNMI orange with warm supporting tones
val PrimaryOrange = SunmiOrange
val PrimaryOrangeLight = Color(0xFFFFB78F)
val PrimaryOrangeContainer = Color(0xFFFFEADB)
val OnPrimaryOrange = Color(0xFF231F20)
val OnPrimaryOrangeContainer = Color(0xFF662500)

// Secondary colors - Complementary warm tones
val SecondaryBrown = Color(0xFF555B51)
val SecondaryBrownLight = Color(0xFFBDC6B4)
val SecondaryBrownContainer = Color(0xFFE7EBDD)
val OnSecondaryBrown = Color.White
val OnSecondaryBrownContainer = Color(0xFF252B20)

// Tertiary colors - Accent green for freshness
val TertiaryGreen = Color(0xFF28704D)
val TertiaryGreenLight = Color(0xFF92D5AE)
val TertiaryGreenContainer = Color(0xFFD6EFDF)
val OnTertiaryGreen = Color.White
val OnTertiaryGreenContainer = Color(0xFF143E29)

// Error colors
val ErrorRed = Color(0xFFB3261E)
val ErrorRedLight = Color(0xFFFFB4AB)
val ErrorRedContainer = Color(0xFFFFE2DE)
val OnErrorRed = Color.White
val OnErrorRedContainer = Color(0xFF621410)

// Background colors - Clean and modern
val BackgroundLight = Color(0xFFFAF8F4)
val OnBackgroundLight = Color(0xFF232720)
val SurfaceLight = Color(0xFFFFFEFB)
val OnSurfaceLight = Color(0xFF232720)
val SurfaceVariantLight = Color(0xFFF0EDE6)
val OnSurfaceVariantLight = Color(0xFF454940)

val BackgroundDark = Color(0xFF171B17)
val OnBackgroundDark = Color(0xFFE9E8E0)
val SurfaceDark = Color(0xFF1F241F)
val OnSurfaceDark = Color(0xFFE9E8E0)
val SurfaceVariantDark = Color(0xFF30362E)
val OnSurfaceVariantDark = Color(0xFFC5CABC)

// Outline colors
val OutlineLight = Color(0xFF797D71)
val OutlineVariantLight = Color(0xFFDDDCD3)
val OutlineDark = Color(0xFF94998C)
val OutlineVariantDark = Color(0xFF41483D)

// Light color scheme for restaurant POS
val LightColorScheme = lightColorScheme(
    primary = PrimaryOrange,
    onPrimary = OnPrimaryOrange,
    primaryContainer = PrimaryOrangeContainer,
    onPrimaryContainer = OnPrimaryOrangeContainer,
    secondary = SecondaryBrown,
    onSecondary = OnSecondaryBrown,
    secondaryContainer = SecondaryBrownContainer,
    onSecondaryContainer = OnSecondaryBrownContainer,
    tertiary = TertiaryGreen,
    onTertiary = OnTertiaryGreen,
    tertiaryContainer = TertiaryGreenContainer,
    onTertiaryContainer = OnTertiaryGreenContainer,
    error = ErrorRed,
    onError = OnErrorRed,
    errorContainer = ErrorRedContainer,
    onErrorContainer = OnErrorRedContainer,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceDim = Color(0xFFE4E2DA),
    surfaceBright = SurfaceLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F5EF),
    surfaceContainer = Color(0xFFF0EDE6),
    surfaceContainerHigh = Color(0xFFECE9E1),
    surfaceContainerHighest = Color(0xFFE5E3DA),
    inverseSurface = Color(0xFF2D332A),
    inverseOnSurface = Color(0xFFF7F5EF),
    inversePrimary = PrimaryOrangeLight,
    surfaceTint = PrimaryOrange
)

// Dark color scheme for restaurant POS
val DarkColorScheme = darkColorScheme(
    primary = SunmiOrange,
    onPrimary = OnPrimaryOrange,
    primaryContainer = Color(0xFF713000),
    onPrimaryContainer = PrimaryOrangeContainer,
    secondary = SecondaryBrownLight,
    onSecondary = Color(0xFF3E2D16),
    secondaryContainer = Color(0xFF56422A),
    onSecondaryContainer = SecondaryBrownContainer,
    tertiary = TertiaryGreenLight,
    onTertiary = Color(0xFF003A00),
    tertiaryContainer = Color(0xFF005200),
    onTertiaryContainer = TertiaryGreenContainer,
    error = ErrorRedLight,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = ErrorRedContainer,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    surfaceDim = BackgroundDark,
    surfaceBright = Color(0xFF373E33),
    surfaceContainerLowest = Color(0xFF121610),
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = Color(0xFF252B22),
    surfaceContainerHigh = Color(0xFF30362E),
    surfaceContainerHighest = Color(0xFF3B4236),
    inverseSurface = Color(0xFFE9E8E0),
    inverseOnSurface = Color(0xFF232720),
    inversePrimary = PrimaryOrange,
    surfaceTint = SunmiOrange
)

/** Restrained brand surfaces and readable orange emphasis for both demos. */
internal val ColorScheme.brandSurface: Color
    get() = primary.copy(alpha = 0.08f).compositeOver(surface)

internal val ColorScheme.brandEmphasis: Color
    get() = if (surface.luminance() > 0.5f) Color(0xFFAC4000) else PrimaryOrangeLight
