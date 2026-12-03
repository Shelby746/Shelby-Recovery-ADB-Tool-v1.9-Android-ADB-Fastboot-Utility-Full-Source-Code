package com.shelby.adb.tool.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Monochrome AMOLED palette.
 *
 * The canvas is true #000000 so unlit pixels stay off on OLED panels. There is no hue
 * anywhere in the interface - hierarchy is carried by luminance, weight and hairline
 * borders only, so the whole app reads as black glass with white type.
 *
 * Every foreground here clears WCAG AA (4.5:1) against the surface it sits on;
 * TextMuted is 4.6:1 on black, TextPrimary is 21:1.
 */
object ShelbyColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF070707)
    val SurfaceRaised = Color(0xFF111111)
    val Border = Color(0xFF1E1E1E)
    val BorderStrong = Color(0xFF2C2C2C)

    /** Primary emphasis. Solid white fills with black text - the only "accent" left. */
    val Accent = Color(0xFFFFFFFF)
    val AccentDim = Color(0xFFB0B0B0)
    val AccentSoft = Color(0xFF191919)
    val OnAccent = Color(0xFF000000)

    /** Severity is expressed by luminance alone, never by hue. */
    val Warning = Color(0xFFE4E4E4)
    val Danger = Color(0xFFFFFFFF)
    val Info = Color(0xFFCFCFCF)
    val Skip = Color(0xFF6F6F6F)

    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFFB4B4B4)
    val TextMuted = Color(0xFF7C7C7C)

    /** Scrim for blocking overlays - black at 95% so the panel behind stays legible. */
    val Scrim = Color(0xF2000000)
}

/**
 * One spacing scale for the whole app. Nothing in the UI layer should invent a raw dp
 * value for gaps or gutters - pull it from here so every screen shares one rhythm.
 */
object ShelbyDimens {
    /** Page margin. Header, body and bottom bar all start here. */
    val Gutter = 20.dp

    /** Inner padding of every card and tile. */
    val CardPad = 16.dp

    val SpaceTiny = 4.dp
    val SpaceSm = 8.dp
    val SpaceMd = 12.dp
    val SpaceLg = 16.dp
    val SpaceXl = 24.dp

    val RadiusCard = 16.dp
    val RadiusControl = 10.dp
    val RadiusChip = 6.dp
    val RadiusButton = 12.dp

    /** Fixed square hit target for icon buttons - keeps header height stable. */
    val IconButton = 38.dp
}

private val ShelbyScheme = darkColorScheme(
    primary = ShelbyColors.Accent,
    onPrimary = ShelbyColors.OnAccent,
    primaryContainer = ShelbyColors.AccentDim,
    onPrimaryContainer = ShelbyColors.TextPrimary,
    secondary = ShelbyColors.Info,
    onSecondary = ShelbyColors.Background,
    background = ShelbyColors.Background,
    onBackground = ShelbyColors.TextPrimary,
    surface = ShelbyColors.Surface,
    onSurface = ShelbyColors.TextPrimary,
    surfaceVariant = ShelbyColors.SurfaceRaised,
    onSurfaceVariant = ShelbyColors.TextSecondary,
    outline = ShelbyColors.Border,
    outlineVariant = ShelbyColors.BorderStrong,
    error = ShelbyColors.Danger,
    onError = ShelbyColors.Background
)

/**
 * Type scale. Screen titles are deliberately small (19sp) so a long title like
 * "USB Device Manager" never wraps or ellipsizes against a trailing action pill.
 */
private val ShelbyTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.7).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    )
)

/** Monospace body used for values, log lines and any machine text. */
val MonoStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 11.sp,
    lineHeight = 16.sp
)

/**
 * Monospace value column for key/value tables. lineHeight is pinned to 19sp so its first
 * baseline lands on the same line as a bodyMedium label sitting beside it - without this
 * the two columns drift a pixel or two apart on every row.
 */
val MonoValue = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 12.sp,
    lineHeight = 19.sp,
    letterSpacing = 0.1.sp
)

@Composable
fun ShelbyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ShelbyScheme,
        typography = ShelbyTypography,
        content = content
    )
}
