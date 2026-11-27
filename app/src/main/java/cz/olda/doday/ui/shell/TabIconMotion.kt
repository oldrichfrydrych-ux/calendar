package cz.olda.doday.ui.shell

/**
 * Which movement an icon makes when its tab is tapped.
 *
 * One per tab, and deliberately four different ones: the whole request was that the clock
 * behave like a clock and the tray like a tray, rather than all four giving the same shrug.
 */
enum class TabFlourish {

    /** A calendar page turning over: it tips up and flattens out. */
    PAGE_TURN,

    /** A grid dropping into place: slightly small and crooked, then square. */
    SETTLE,

    /** A clock's hand going round once. */
    SWEEP,

    /** A tray lifting and dropping back. */
    LIFT,
}

/**
 * Where an icon is part way through its movement.
 *
 * Everything an icon can do, rather than one field per kind, so the composable applies a single
 * `graphicsLayer` whichever tab it is drawing. The default is the identity: that is the icon as
 * it was drawn, which is also where every movement ends.
 *
 * [liftDp] is in dp rather than pixels because this file knows no density — the same reason
 * `BarGeometry` works in `Dp`.
 */
data class IconTransform(
    val rotationX: Float = 0f,
    val rotationZ: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val liftDp: Float = 0f,
)

/**
 * The transform for [kind] at [progress], where 0 is the start of the movement and 1 is rest.
 *
 * Written as interpolation on `1 - progress` rather than on progress, so two things come out
 * for free: at rest the transform is exactly the identity, and the Playful spring's overshoot
 * past 1 carries each movement a little past rest — the tray dips below the line, the hand
 * sweeps past the hour, the page flicks past flat — before it settles. That overshoot is the
 * character of the thing; a movement that stopped dead on arrival would look mechanical.
 */
fun flourishAt(kind: TabFlourish, progress: Float): IconTransform = when (kind) {
    TabFlourish.PAGE_TURN -> IconTransform(
        rotationX = between(-14f, progress),
        scaleY = between(0.88f, progress, rest = 1f),
    )
    TabFlourish.SETTLE -> IconTransform(
        rotationZ = between(-8f, progress),
        scaleX = between(0.9f, progress, rest = 1f),
        scaleY = between(0.9f, progress, rest = 1f),
    )
    TabFlourish.SWEEP -> IconTransform(rotationZ = between(-360f, progress))
    TabFlourish.LIFT -> IconTransform(liftDp = between(-8f, progress))
}

/**
 * From [start] at progress 0 to [rest] at progress 1, and on past it.
 *
 * Both ends are weighted rather than `start + (rest - start) * progress`, so progress 1 lands on
 * [rest] exactly — including the sign of zero. `-14f * 0f` is `-0.0f`, which is the same angle
 * and not the same value, and an icon whose "rest" is not the identity is one that never quite
 * comes home.
 */
private fun between(start: Float, progress: Float, rest: Float = 0f): Float =
    start * (1f - progress) + rest * progress
