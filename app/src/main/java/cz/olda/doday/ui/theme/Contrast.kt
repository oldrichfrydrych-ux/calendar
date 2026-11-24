package cz.olda.doday.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

/**
 * WCAG 2.1 contrast ratio between two opaque sRGB colours, from 1.0 (identical) to 21.0
 * (black on white). Pure Kotlin, so ContrastTest can hold the whole palette to
 * 4.5:1 for text and 3.0:1 for icons without a device.
 *
 * Both colours are assumed opaque: a translucent colour has no single ratio, because what
 * shows through it decides the answer.
 */
fun contrastRatio(a: Color, b: Color): Double {
    val first = relativeLuminance(a)
    val second = relativeLuminance(b)
    val lighter = maxOf(first, second)
    val darker = minOf(first, second)
    return (lighter + 0.05) / (darker + 0.05)
}

/** Perceived brightness: green weighs most, blue least, as the eye has it. */
private fun relativeLuminance(color: Color): Double =
    0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)

/** Undoes the sRGB transfer curve, so the weights above are applied to light, not to code values. */
private fun linear(channel: Float): Double {
    val c = channel.toDouble()
    return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}
