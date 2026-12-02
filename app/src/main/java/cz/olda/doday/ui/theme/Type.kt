package cz.olda.doday.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Figures of equal width, so a column of times doesn't wobble as the minutes change. */
private const val TABULAR = "tnum"

/**
 * One face, bundled, in the three weights the Option 2 look uses.
 *
 * All four candidates are variable fonts carried in a single file, so each [Font] below pins the
 * `wght` axis rather than naming a weight and hoping: `Font(weight = …)` alone leaves a variable
 * file at its default 400 and asks the renderer to fake the difference, which smears the
 * outlines and gives two neighbouring weights the same faux-bold look.
 */
private fun familyOf(face: FontChoice) = FontFamily(
    listOf(700, 800, 900).map { design ->
        val weight = face.weightFor(design)
        Font(
            resId = face.file,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        )
    },
)

/**
 * The whole type scale in one face.
 *
 * Built once per face and handed down through [LocalDoDayTypeSet], so switching the face in
 * Nastavení redraws the app in it without rebuilding a single [TextStyle]. The sizes and line
 * heights are the face's only inheritance from `docs/design.md` → Look: nothing here depends on
 * which font it is except the weights, and those the face itself answers.
 */
class DoDayTypeSet internal constructor(val face: FontChoice) {

    private val family = familyOf(face)

    private fun style(
        size: Int,
        weight: Int,
        lineHeight: Int = (size * 1.3f).toInt(),
        tabular: Boolean = false,
    ) = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(face.weightFor(weight)),
        fontSize = size.sp,
        lineHeight = lineHeight.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = if (tabular) TABULAR else null,
    )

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

    /**
     * Every Material 3 slot in this face, so components we have not replaced yet still look like
     * the app. The slots Option 2 actually names map onto the styles above: `headlineLarge` is
     * the title, `titleMedium` the section heading, `bodyLarge` and `bodyMedium` the two body
     * sizes.
     */
    val typography = Typography(
        displayLarge = style(size = 57, weight = 900, lineHeight = 64),
        displayMedium = style(size = 45, weight = 900, lineHeight = 52),
        displaySmall = style(size = 36, weight = 900, lineHeight = 44),
        headlineLarge = title,
        headlineMedium = style(size = 28, weight = 900, lineHeight = 36),
        headlineSmall = style(size = 24, weight = 900, lineHeight = 32),
        titleLarge = style(size = 22, weight = 900, lineHeight = 28),
        titleMedium = heading,
        titleSmall = style(size = 15, weight = 800, lineHeight = 20),
        bodyLarge = body,
        bodyMedium = bodySoft,
        bodySmall = small,
        labelLarge = style(size = 15, weight = 800, lineHeight = 20),
        labelMedium = style(size = 13, weight = 800, lineHeight = 17),
        labelSmall = style(size = 12, weight = 700, lineHeight = 16),
    )
}

/** One set per face, built on first use and kept: a face is switched, not re-chosen every frame. */
private val sets = HashMap<FontChoice, DoDayTypeSet>()

fun typeSetOf(face: FontChoice): DoDayTypeSet =
    synchronized(sets) { sets.getOrPut(face) { DoDayTypeSet(face) } }

/**
 * The scale in the face currently chosen, reachable from anywhere under [DoDayTheme].
 *
 * `static` because the whole set is swapped at once when the face changes, and nothing reads a
 * single style often enough to be worth tracking separately — the same reasoning as
 * [LocalDoDayColors].
 */
val LocalDoDayTypeSet = staticCompositionLocalOf { typeSetOf(FontChoice.MANROPE) }

/**
 * The named styles `docs/design.md` → Look asks for.
 *
 * Screens use these and never name a font; which face they come out in is the theme's answer,
 * so the trial of the four candidates is a row in Nastavení rather than a hundred edits.
 */
object DoDayType {
    val title: TextStyle @Composable @ReadOnlyComposable get() = LocalDoDayTypeSet.current.title
    val heading: TextStyle @Composable @ReadOnlyComposable get() = LocalDoDayTypeSet.current.heading
    val body: TextStyle @Composable @ReadOnlyComposable get() = LocalDoDayTypeSet.current.body
    val bodySoft: TextStyle @Composable @ReadOnlyComposable get() = LocalDoDayTypeSet.current.bodySoft
    val small: TextStyle @Composable @ReadOnlyComposable get() = LocalDoDayTypeSet.current.small
    val time: TextStyle @Composable @ReadOnlyComposable get() = LocalDoDayTypeSet.current.time
    val timeSmall: TextStyle @Composable @ReadOnlyComposable get() = LocalDoDayTypeSet.current.timeSmall
}
