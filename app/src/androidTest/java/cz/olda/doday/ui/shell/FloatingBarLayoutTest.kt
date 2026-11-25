package cz.olda.doday.ui.shell

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.olda.doday.ui.permission.CalendarPermissionState
import cz.olda.doday.data.FakeEventSource
import cz.olda.doday.ui.calendar.CalendarStore
import cz.olda.doday.ui.theme.DoDayTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/**
 * The bar has two geometries — one with labels and one without — and only the first is ever
 * looked at by eye. These measure the tabs as laid out, so the second cannot rot unnoticed.
 */
@RunWith(AndroidJUnit4::class)
class FloatingBarLayoutTest {

    /** These tests are about the shell, not about access; the gate is held open. */
    private val granted = CalendarPermissionState(granted = true, request = {})

    /** These tests are about the shell, not events: a fake store keeps them off the provider. */
    private val emptyStore = CalendarStore(FakeEventSource(emptyList(), emptyList()))

    @get:Rule
    val rule = createComposeRule()

    private fun shellAtTextScale(scale: Float) = rule.setContent {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density = density.density, fontScale = scale),
        ) {
            DoDayTheme { DoDayApp(permission = granted, store = emptyStore) }
        }
    }

    private fun tabWidths(): List<Dp> = Destination.entries.map {
        val bounds = rule.onNodeWithTag("tab-" + it.name).getUnclippedBoundsInRoot()
        bounds.right - bounds.left
    }

    @Test fun atNormalTextTheChosenTabIsWiderThanTheRest() {
        shellAtTextScale(1f)

        val widths = tabWidths()
        val chosen = widths[Destination.entries.indexOf(Destination.AGENDA)]
        val others = widths.filterIndexed { i, _ -> i != Destination.entries.indexOf(Destination.AGENDA) }

        assertTrue(
            "the chosen tab is $chosen, no wider than the others at $others",
            others.all { chosen > it },
        )
        assertTrue("the unchosen tabs differ from each other: $others", others.allAlike())
    }

    /**
     * Past the label cut-off the labels come off and the four tabs go back to equal shares. If
     * they did not, the chosen tab would still be reserving room for a word it no longer draws.
     */
    @Test fun atLargeTextEveryTabIsTheSameWidth() {
        shellAtTextScale(2f)

        val widths = tabWidths()

        assertTrue("tabs are not equal shares at double text size: $widths", widths.allAlike())
    }

    /** Rounding to whole pixels can leave neighbouring tabs a hair apart. */
    private fun List<Dp>.allAlike(): Boolean =
        all { abs((it - first()).value) < 1f }
}
