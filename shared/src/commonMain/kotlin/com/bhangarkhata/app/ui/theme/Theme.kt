package com.bhangarkhata.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import bhangarkhata.shared.generated.resources.Res
import bhangarkhata.shared.generated.resources.mono_medium
import bhangarkhata.shared.generated.resources.serif_display
import bhangarkhata.shared.generated.resources.serif_display_italic
import org.jetbrains.compose.resources.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Bhangar Khata's look: warm rust on soft paper, steel for the serious numbers. Rust is the
 * colour of the trade; it's used for actions and the brand, never for money owed (that's red).
 */
object BrandColors {
    val Rust = Color(0xFFB8322A)
    val RustBright = Color(0xFFEA580C)
    val Amber = Color(0xFFF59E0B)
    val RustSoft = Color(0xFFFDEBDF)
    val RustDeep = Color(0xFF5A1C03)
    val Steel = Color(0xFF1F2328)
    val SteelSoft = Color(0xFFE6E8EC)
    val Owed = Color(0xFFD92D20)
    val Due = Color(0xFF079455)
    val Warning = Color(0xFFDC6803)
    val Teal = Color(0xFF0E7490)
    val WhatsApp = Color(0xFF25D366)

    /** The hero gradient on Home and the assistant's warmth. */
    val HeroStart = Color(0xFF2E2820)
    val HeroEnd = Color(0xFF1A1712)
}

// Khata paper: cream pages, ink-black text, the red of a khata book's cover and margin.
object Paper {
    val Page = Color(0xFFF6F0E4)
    val Sheet = Color(0xFFFBF7EE)
    val Rule = Color(0xFFE2D7C2)
    val Ink = Color(0xFF1F1B16)
    val InkSoft = Color(0xFF6B645A)
    val KhataRed = Color(0xFFB8322A)
    val StampBlue = Color(0xFF2B4C7E)
    val NightPage = Color(0xFF17150F)
    val NightSheet = Color(0xFF201D16)
    val NightRule = Color(0xFF3A342A)
    val NightInk = Color(0xFFEDE4D0)
}

private val LightColors = lightColorScheme(
    primary = Paper.Ink,
    onPrimary = Paper.Sheet,
    primaryContainer = Color(0xFFEDE3CF),
    onPrimaryContainer = Paper.Ink,
    secondary = Paper.KhataRed,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6DDD6),
    onSecondaryContainer = Color(0xFF5C1510),
    tertiary = Paper.StampBlue,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCE4F0),
    onTertiaryContainer = Color(0xFF14233B),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF6DDD6),
    onErrorContainer = Color(0xFF5C1510),
    background = Paper.Page,
    onBackground = Paper.Ink,
    surface = Paper.Sheet,
    onSurface = Paper.Ink,
    surfaceVariant = Color(0xFFEDE5D4),
    onSurfaceVariant = Paper.InkSoft,
    outline = Color(0xFFBFB29A),
    outlineVariant = Paper.Rule,
    surfaceContainerLowest = Paper.Sheet,
    surfaceContainerLow = Paper.Sheet,
    surfaceContainer = Color(0xFFF2EBDC),
    surfaceContainerHigh = Color(0xFFEDE5D4),
    surfaceContainerHighest = Color(0xFFE7DEC9)
)

private val DarkColors = darkColorScheme(
    primary = Paper.NightInk,
    onPrimary = Paper.NightPage,
    primaryContainer = Color(0xFF3A342A),
    onPrimaryContainer = Paper.NightInk,
    secondary = Color(0xFFE5695E),
    onSecondary = Color(0xFF2B0905),
    secondaryContainer = Color(0xFF5C1E18),
    onSecondaryContainer = Color(0xFFF6DDD6),
    tertiary = Color(0xFF9DB6DE),
    onTertiary = Color(0xFF14233B),
    tertiaryContainer = Color(0xFF263856),
    onTertiaryContainer = Color(0xFFDCE4F0),
    error = Color(0xFFF2867C),
    onError = Color(0xFF2B0905),
    errorContainer = Color(0xFF5C1E18),
    onErrorContainer = Color(0xFFF6DDD6),
    background = Paper.NightPage,
    onBackground = Paper.NightInk,
    surface = Paper.NightSheet,
    onSurface = Paper.NightInk,
    surfaceVariant = Color(0xFF2A261E),
    onSurfaceVariant = Color(0xFFA89F8E),
    outline = Color(0xFF5A5244),
    outlineVariant = Paper.NightRule,
    surfaceContainerLowest = Paper.NightPage,
    surfaceContainerLow = Paper.NightSheet,
    surfaceContainer = Color(0xFF242018),
    surfaceContainerHigh = Color(0xFF2A261E),
    surfaceContainerHighest = Color(0xFF322D24)
)

/** Corner radii, so every card and sheet in the app shares the same softness. */
object Radius {
    val s = 4.dp
    val m = 6.dp
    val l = 8.dp
    val xl = 12.dp
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(Radius.s),
    medium = RoundedCornerShape(Radius.m),
    large = RoundedCornerShape(Radius.l),
    extraLarge = RoundedCornerShape(Radius.xl)
)

/** Digits that line up and don't jiggle as they change. */
val Tabular = TextStyle(fontFeatureSettings = "tnum")

/** The serif for figures and titles, like numbers written in a register. */
@Composable
fun serifFamily(): FontFamily = FontFamily(
    Font(Res.font.serif_display, FontWeight.Normal),
    Font(Res.font.serif_display_italic, FontWeight.Normal, FontStyle.Italic)
)

/** For slip numbers and small ledger labels. */
@Composable
fun monoFamily(): FontFamily = FontFamily(Font(Res.font.mono_medium, FontWeight.Medium))

@Composable
private fun typography(): Typography {
    val base = Typography()
    val serif = serifFamily()
    fun TextStyle.serif() = copy(fontFamily = serif, fontWeight = FontWeight.Normal)
    return base.copy(
        displayLarge = base.displayLarge.serif(),
        displayMedium = base.displayMedium.serif(),
        displaySmall = base.displaySmall.serif(),
        headlineLarge = base.headlineLarge.serif(),
        headlineMedium = base.headlineMedium.serif(),
        headlineSmall = base.headlineSmall.serif(),
        titleLarge = base.titleLarge.serif(),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
        labelMedium = base.labelMedium.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.8.sp),
        labelSmall = base.labelSmall.copy(fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
    )
}

@Composable
fun BhangarTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = typography(),
        shapes = AppShapes,
        content = content
    )
}

val ColorScheme.isDark: Boolean get() = background.luminance() < 0.5f

object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

/** Red when the yard owes the party, green when the party owes the yard. */
@Composable
fun balanceColor(balancePaise: Long): Color = when {
    balancePaise > 0 -> BrandColors.Owed
    balancePaise < 0 -> BrandColors.Due
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}
