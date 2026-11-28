package cz.olda.doday.ui.day

import cz.olda.doday.data.EventInstance

/** The grain Olda's calendar is actually written in. */
const val SNAP_MINUTES = 15

/** Minutes in a day, which is where both the grid and the resize stop. */
internal const val MINUTES_IN_A_DAY = 24 * 60

/**
 * Where a dragged bottom edge lands, in minutes from midnight.
 *
 * Snapped to the quarter hour, because an event that ends at 18:07 is a drag that has to be
 * done again; never shorter than one snap, so dragging up past the start cannot invert the
 * event; and never past midnight, because a multi-day event is not something to build with a
 * finger on an hour grid.
 */
fun resizedEnd(startMinute: Int, draggedToMinute: Int): Int =
    snappedMinute(draggedToMinute).coerceIn(startMinute + SNAP_MINUTES, MINUTES_IN_A_DAY)

/**
 * [minute] rounded to the nearest [step], which is the app's one notion of a grain.
 *
 * Two gestures share it at two grains: the quarter hour down Den's grid, where a pixel is a
 * minute and a half, and the hour along a Týden band, where a pixel is nineteen and anything
 * finer would be the finger choosing the time rather than Olda.
 */
fun snappedMinute(minute: Int, step: Int = SNAP_MINUTES): Int =
    ((minute + step / 2) / step) * step

/**
 * Whether this event has an edge worth dragging.
 *
 * An all-day event has no length on the grid, and one that already spans days has both ends
 * somewhere else — dragging either would mean something the gesture cannot say.
 */
fun canResize(instance: EventInstance): Boolean =
    !instance.allDay && instance.start.toLocalDate() == instance.end.toLocalDate()
