package cz.olda.doday.ui.motion

/**
 * Which drawing of an event a shared-element key belongs to.
 *
 * The same hour of the same day is drawn in several places — a row in Agenda, a capsule in Den,
 * a row under Měsíc's grid — and two of those can be on the screen at the same moment: while
 * one tab replaces another, and while one level replaces another inside Kalendář. A key that
 * named only the event and the day would make Compose treat two of them as one thing, lift both
 * out of the screens they belong to and animate between them, which is how the capsules came to
 * disappear mid-change on 30 November. The surface is what keeps them apart.
 */
enum class EventSurface(val tag: String) {
    /** The list in Agenda. */
    AGENDA("agenda"),

    /** A capsule on Den's hour grid, or an all-day row above it. */
    DAY("day"),

    /** The selected day's list under Měsíc's grid. */
    MONTH("month"),

    /** Nowhere: an event detail opened from a notification grew out of nothing. */
    NONE("none"),
}

/**
 * The key for one drawing of one event on one day; the same string on the row and on the detail
 * screen it grows into, and a different one on every other drawing of that same hour.
 */
fun eventKey(surface: EventSurface, eventId: Long, beginMillis: Long, epochDay: Long): String =
    "event-${surface.tag}-$eventId-$beginMillis-$epochDay"

/** The key for one day; the same string on its Měsíc cell and on Den's header. */
fun dayKey(epochDay: Long): String = "day-$epochDay"
