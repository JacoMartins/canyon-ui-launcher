package io.github.jacomartins.canyonui.model

import io.github.jacomartins.canyonui.model.EntryMotion.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryMotionTest {

    @Test fun unlockWinsOverTheReturnAndTheStepBack() {
        assertEquals(Entry.UNLOCK, EntryMotion.onResume(unlockPending = true, returningFromApp = true, steppedBack = true))
    }

    @Test fun returnAfterAnAppThenStepBackThenNothing() {
        assertEquals(Entry.RETURN, EntryMotion.onResume(unlockPending = false, returningFromApp = true, steppedBack = true))
        assertEquals(Entry.STEP_BACK, EntryMotion.onResume(unlockPending = false, returningFromApp = false, steppedBack = true))
        assertEquals(Entry.NONE, EntryMotion.onResume(unlockPending = false, returningFromApp = false, steppedBack = false))
    }

    @Test fun stepsBackOnlyForAPlainPause() {
        fun back(
            launch: Boolean = false, config: Boolean = false, finishing: Boolean = false,
            edit: Boolean = false, closed: Boolean = true, unlock: Boolean = false,
        ) = EntryMotion.stepsBack(launch, config, finishing, edit, closed, unlock)
        assertTrue(back())
        assertFalse(back(launch = true))
        assertFalse(back(config = true))
        assertFalse(back(finishing = true))
        assertFalse(back(edit = true))
        assertFalse(back(closed = false))
        assertFalse(back(unlock = true))
    }

    @Test fun waitsSmallOnlyBehindAnAppOpenedFromAPlainHome() {
        assertTrue(EntryMotion.waitsSmall(launchPending = true, motion = true, drawerClosed = true, editMode = false))
        assertFalse(EntryMotion.waitsSmall(launchPending = false, motion = true, drawerClosed = true, editMode = false))
        assertFalse(EntryMotion.waitsSmall(launchPending = true, motion = false, drawerClosed = true, editMode = false))
        assertFalse(EntryMotion.waitsSmall(launchPending = true, motion = true, drawerClosed = false, editMode = false))
        assertFalse(EntryMotion.waitsSmall(launchPending = true, motion = true, drawerClosed = true, editMode = true))
    }

    @Test fun noUnlockOrReturnAnimationWithReducedMotionOrABusyHome() {
        assertTrue(EntryMotion.preparesUnlock(motion = true, drawerClosed = true, editMode = false))
        assertFalse(EntryMotion.preparesUnlock(motion = false, drawerClosed = true, editMode = false))
        assertFalse(EntryMotion.preparesUnlock(motion = true, drawerClosed = false, editMode = false))
        assertTrue(EntryMotion.returnAnimates(motion = true, drawerClosed = true, editMode = false, modal = false))
        assertFalse(EntryMotion.returnAnimates(motion = true, drawerClosed = true, editMode = false, modal = true))
        assertFalse(EntryMotion.returnAnimates(motion = false, drawerClosed = true, editMode = false, modal = false))
    }
}
