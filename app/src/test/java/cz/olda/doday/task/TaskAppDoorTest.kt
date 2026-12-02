package cz.olda.doday.task

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The door into the task app, with Android taken out of it.
 *
 * The only thing that can really go wrong here is the case nobody can test by hand on a phone
 * that has the task app installed: a phone that does not. `DoorThrough` is the door with the
 * lookup and the launch passed in, so "there is nothing behind it" is a value rather than an
 * uninstall.
 */
class TaskAppDoorTest {

    @Test fun aDoorWithNothingBehindItIsShut() {
        assertFalse(DoorThrough<String>(find = { null }, start = {}).isOpen)
    }

    @Test fun aDoorWithSomethingBehindItIsOpen() {
        assertTrue(DoorThrough(find = { "launch" }, start = {}).isOpen)
    }

    /**
     * The phone answers null both when the task app is absent and when its launcher activity is
     * disabled, and in both cases pushing on the door must do nothing at all rather than throw.
     */
    @Test fun aShutDoorStartsNothing() {
        val started = mutableListOf<String>()

        DoorThrough<String>(find = { null }, start = { started += it }).open()

        assertEquals(emptyList<String>(), started)
    }

    @Test fun anOpenDoorStartsWhatItFound() {
        val started = mutableListOf<String>()

        DoorThrough(find = { "launch" }, start = { started += it }).open()

        assertEquals(listOf("launch"), started)
    }

    /** The one string in this that has to be exactly right. */
    @Test fun theDoorLooksForTheTaskApp() {
        assertEquals("cz.olda.tasks", TASK_APP_PACKAGE)
    }

    /**
     * The step between the door and the button: a shut door has to become *no lambda*, because
     * that is what Agenda reads as "draw nothing".
     *
     * This was the one line in the whole feature nothing covered — the door was tested, the
     * button was tested, and the sentence joining them was not.
     */
    @Test fun aShutDoorHandsOverNothingToCall() {
        assertNull(opener(DoorThrough<String>(find = { null }, start = {})))
    }

    @Test fun anOpenDoorHandsOverSomethingThatOpensIt() {
        val started = mutableListOf<String>()

        val open = opener(DoorThrough(find = { "launch" }, start = { started += it }))
        open?.invoke()

        assertNotNull(open)
        assertEquals(listOf("launch"), started)
    }
}
