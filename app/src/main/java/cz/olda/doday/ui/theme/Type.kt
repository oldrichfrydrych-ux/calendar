package cz.olda.doday.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import cz.olda.doday.R

/**
 * Nunito, bundled, in the three weights the Option 2 look uses. One variable font file carries all
 * of them: each `Font` below pins the `wght` axis, so Compose never has to fake a weight by
 * smearing the outlines.
 */
private fun nunito(weight: Int) = Font(
    resId = R.font.nunito,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Nunito = FontFamily(nunito(700), nunito(800), nunito(900))

/** Figures of equal width, so a column of times doesn't wobble as the minutes change. */
private const val TABULAR = "tnum"

private fun style(
    size: Int,
    weight: Int,
    lineHeight: Int = (size * 1.3f).toInt(),
    tabular: Boolean = false,
) = TextStyle(
    fontFamily = Nunito,
    fontWeight = FontWeight(weight),
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = if (tabular) TABULAR else null,
)

/**
 * The named styles `docs/design.md` → Look asks for. Screens use these; the Material 3
 * [DoDayTypography] below exists so a stray `Text` still comes out in Nunito.
 */
object DoDayType {
    /** Screen titles. */
    val title = style(size = 32, weight = 900, lineHeight = 38)
    /** Section headings inside a screen. */
    val heading = style(size = 17, weight = 900, lineHeight = 22)
    /** Event names, task names, anything that carries the content. */
    val body = style(size = 16, weight = 800, lineHeight = 21)
    /** Second lines and quieter body text. */
    val bodySoft = style(size = 15, weight = 700, lineHeight = 20)
    /** Meta lines, labels, counts. */
    val small = style(size = 13, weight = 700, lineHeight = 17)
    /** Times, in tabular figures. */
    val time = style(size = 15, weight = 800, lineHeight = 20, tabular = true)
    /** Times in a meta line. */
    val timeSmall = style(size = 13, weight = 700, lineHeight = 17, tabular = true)
}

/**
 * Every Material 3 slot in Nunito, so components we have not replaced yet still look like the app.
 * The slots Option 2 actually names map onto [DoDayType]: `headlineLarge` is the title,
 * `titleMedium` the section heading, `bodyLarge` and `bodyMedium` the two body sizes.
 */
val DoDayTypography = Typography(
    displayLarge = style(size = 57, weight = 900, lineHeight = 64),
    displayMedium = style(size = 45, weight = 900, lineHeight = 52),
    displaySmall = style(size = 36, weight = 900, lineHeight = 44),
    headlineLarge = DoDayType.title,
    headlineMedium = style(size = 28, weight = 900, lineHeight = 36),
    headlineSmall = style(size = 24, weight = 900, lineHeight = 32),
    titleLarge = style(size = 22, weight = 900, lineHeight = 28),
    titleMedium = DoDayType.heading,
    titleSmall = style(size = 15, weight = 800, lineHeight = 20),
    bodyLarge = DoDayType.body,
    bodyMedium = DoDayType.bodySoft,
    bodySmall = DoDayType.small,
    labelLarge = style(size = 15, weight = 800, lineHeight = 20),
    labelMedium = style(size = 13, weight = 800, lineHeight = 17),
    labelSmall = style(size = 12, weight = 700, lineHeight = 16),
)
