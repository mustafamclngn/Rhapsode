package com.mustafamclngn.rhapsode.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Rhapsode "dark listening room" palette. */
object RhapsodeColors {
    val Background = Color(0xFF0F0F13)
    val Surface = Color(0xFF1A1A21)
    val SurfaceRow = Color(0xFF17171D)
    val SurfaceHigh = Color(0xFF24242D)
    val Border = Color(0xFF2A2A33)
    val Gold = Color(0xFFE8B04A)
    val GoldSoft = Color(0xFF2A2418)
    val OnGold = Color(0xFF1A1206)
    val Coral = Color(0xFFFF7A5C)
    val Blue = Color(0xFF8FA8FF)
    val Mint = Color(0xFF6FDCA5)
    val Text = Color(0xFFF2EFE9)
    val TextBody = Color(0xFFD8D4CC)
    val TextDim = Color(0xFFA09CA8)
    val TextFaint = Color(0xFF8C8894)
    val Muted = Color(0xFF3A3A46)
    val HighBg = Color(0xFF173326)
    val HighFg = Color(0xFF6FDCA5)
    val MedBg = Color(0xFF3A2E14)
    val MedFg = Color(0xFFF0C46A)
    val LowBg = Color(0xFF3A1A1C)
    val LowFg = Color(0xFFFF8A8E)
}

/**
 * The app font. It uses the system font for now.
 *
 * To use Satoshi (free from fontshare.com/fonts/satoshi):
 *  1. Create the folder app/src/main/res/font/
 *  2. Copy Satoshi-Regular.otf, Satoshi-Medium.otf, Satoshi-Bold.otf and Satoshi-Black.otf into it,
 *     renamed to satoshi_regular.otf, satoshi_medium.otf, satoshi_bold.otf, satoshi_black.otf
 *     (Android only allows lowercase letters, digits and underscores in resource names).
 *  3. Replace the line below with:
 *
 *     val RhapsodeFont = FontFamily(
 *         Font(R.font.satoshi_regular, FontWeight.Normal),
 *         Font(R.font.satoshi_medium, FontWeight.Medium),
 *         Font(R.font.satoshi_bold, FontWeight.Bold),
 *         Font(R.font.satoshi_black, FontWeight.ExtraBold),
 *     )
 *
 *     and add these imports:
 *     import androidx.compose.ui.text.font.Font
 *     import com.mustafamclngn.rhapsode.R
 */
val RhapsodeFont: FontFamily = FontFamily.Default

private val RhapsodeScheme = darkColorScheme(
    primary = RhapsodeColors.Gold,
    onPrimary = RhapsodeColors.OnGold,
    primaryContainer = RhapsodeColors.GoldSoft,
    onPrimaryContainer = RhapsodeColors.Gold,
    secondary = RhapsodeColors.Coral,
    onSecondary = Color(0xFF1F0A05),
    background = RhapsodeColors.Background,
    onBackground = RhapsodeColors.Text,
    surface = RhapsodeColors.Surface,
    onSurface = RhapsodeColors.Text,
    surfaceVariant = RhapsodeColors.SurfaceHigh,
    onSurfaceVariant = RhapsodeColors.TextDim,
    surfaceContainer = RhapsodeColors.Surface,
    surfaceContainerHigh = RhapsodeColors.SurfaceHigh,
    outline = RhapsodeColors.Border,
    outlineVariant = RhapsodeColors.Border,
    error = Color(0xFFE5484D),
    onError = Color.White,
)

private fun TextStyle.rhapsode(weight: FontWeight? = null) =
    copy(fontFamily = RhapsodeFont, fontWeight = weight ?: fontWeight)

private val RhapsodeTypography = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.rhapsode(FontWeight.ExtraBold),
        displayMedium = t.displayMedium.rhapsode(FontWeight.ExtraBold),
        displaySmall = t.displaySmall.rhapsode(FontWeight.ExtraBold),
        headlineLarge = t.headlineLarge.rhapsode(FontWeight.ExtraBold).copy(letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.rhapsode(FontWeight.ExtraBold).copy(letterSpacing = (-0.5).sp),
        headlineSmall = t.headlineSmall.rhapsode(FontWeight.Bold),
        titleLarge = t.titleLarge.rhapsode(FontWeight.Bold),
        titleMedium = t.titleMedium.rhapsode(FontWeight.SemiBold),
        titleSmall = t.titleSmall.rhapsode(FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.rhapsode(),
        bodyMedium = t.bodyMedium.rhapsode(),
        bodySmall = t.bodySmall.rhapsode(),
        labelLarge = t.labelLarge.rhapsode(FontWeight.SemiBold),
        labelMedium = t.labelMedium.rhapsode(FontWeight.Medium),
        labelSmall = t.labelSmall.rhapsode(FontWeight.Medium),
    )
}

@Composable
fun RhapsodeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RhapsodeScheme,
        typography = RhapsodeTypography,
        content = content,
    )
}
