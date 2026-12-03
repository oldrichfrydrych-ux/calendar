package cz.olda.doday.widget

import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Material's "cookie": a circle with n gentle scallops.
 *
 * Shared rather than copied. Měsíc marks today with it, Dnes marks the date with it, and two
 * cookies drawn from two copies of this would drift apart the first time either was touched.
 */
internal fun cookie(cx: Float, cy: Float, r: Float, n: Int): Path {
    val p = Path()
    val steps = n * 24
    for (i in 0..steps) {
        val a = 2 * PI * i / steps
        val rad = r * (0.92f + 0.08f * cos(n * a).toFloat())
        val x = cx + rad * cos(a - PI / 2).toFloat()
        val y = cy + rad * sin(a - PI / 2).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}
