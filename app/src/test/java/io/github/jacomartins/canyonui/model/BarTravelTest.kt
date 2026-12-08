package io.github.jacomartins.canyonui.model

import io.github.jacomartins.canyonui.model.BarTravel.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BarTravelTest {

    private val ready = BarTravel.State(barPlaced = true, barMode = true, widgetInPlace = false, editMode = false, opensCanyonScreen = true)

    @Test fun startsAsTheScreenStartsToOpen() {
        assertEquals(Step.START, BarTravel.step(0.05f, 0f, travelling = false, s = ready))
    }

    @Test fun endsWhenTheScreenCloses() {
        assertEquals(Step.END, BarTravel.step(0f, 0.3f, travelling = true, s = ready))
        assertEquals(Step.END, BarTravel.step(0f, 0f, travelling = false, s = ready))
    }

    @Test fun neverStartsHalfWayOrTwice() {
        assertEquals(Step.KEEP, BarTravel.step(0.5f, 0.4f, travelling = false, s = ready))
        assertEquals(Step.KEEP, BarTravel.step(0.1f, 0f, travelling = true, s = ready))
    }

    @Test fun noTravelWithoutABarToTravelFrom() {
        assertFalse(BarTravel.canTravel(ready.copy(barMode = false)))
        assertFalse(BarTravel.canTravel(ready.copy(widgetInPlace = true)))
        assertFalse(BarTravel.canTravel(ready.copy(barPlaced = false)))
        assertFalse(BarTravel.canTravel(ready.copy(editMode = true)))
        assertFalse(BarTravel.canTravel(ready.copy(opensCanyonScreen = false)))
        assertEquals(Step.KEEP, BarTravel.step(0.05f, 0f, travelling = false, s = ready.copy(editMode = true)))
    }

    @Test fun keyboardOnlyForSearch() {
        assertTrue(BarTravel.withKeyboard(searchOnly = true, focusOnOpen = false))
        assertTrue(BarTravel.withKeyboard(searchOnly = false, focusOnOpen = true))
        assertFalse(BarTravel.withKeyboard(searchOnly = false, focusOnOpen = false))
    }
}
