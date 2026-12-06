package cz.olda.doday.ui.inbox

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import cz.olda.doday.ui.motion.Motion
import cz.olda.doday.ui.theme.LocalDoDayColors

private val RingSize = 26.dp
private val RingStroke = 3.dp

/**
 * How much of a goal is done, as a ring filling clockwise from the top.
 *
 * Move when the count changes, so an event saved elsewhere arrives as the ring closing rather
 * than as a different picture. A target of zero cannot happen — the sheet's smallest choice is
 * one — but the guard is here because a ring is a division.
 *
 * Drawn in one place for the two screens that ask the question: the Inbox's goal row and
 * Týden's "Najdi čas tento týden". Two rings would eventually be two different rings.
 */
@Composable
fun GoalRing(done: Int, target: Int, modifier: Modifier = Modifier) {
    val colors = LocalDoDayColors.current
    val share = if (target <= 0) 1f else (done.toFloat() / target).coerceIn(0f, 1f)
    val filled by animateFloatAsState(share, Motion.move(), label = "ring")

    Canvas(modifier = modifier.size(RingSize)) {
        val stroke = RingStroke.toPx()
        val inset = stroke / 2
        val box = Size(size.width - stroke, size.height - stroke)
        drawArc(
            color = colors.lines,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = box,
            style = Stroke(width = stroke),
        )
        if (filled > 0f) {
            drawArc(
                color = colors.accent,
                startAngle = -90f,
                sweepAngle = 360f * filled,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = box,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}
