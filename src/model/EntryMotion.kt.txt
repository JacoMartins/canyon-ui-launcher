package io.github.jacomartins.canyonui.model

/**
 * Which animation home plays as it comes back on screen, and when it gets ready for one. Pure
 * Kotlin, so the rules are tested without a phone; [io.github.jacomartins.canyonui.HomeActivity]
 * tracks the moments (screen off, app opened, paused, stopped) and plays the answer.
 */
object EntryMotion {

    /** What plays when home comes back on screen. */
    enum class Entry {
        /** After unlocking: home zooms in from small (once the lock screen has gone). */
        UNLOCK,

        /** After an app opened from home closes: home zooms in, the app's icon lands. */
        RETURN,

        /** After the recent apps screen (no app was opened): home steps back to full size. */
        STEP_BACK,

        NONE,
    }

    /** On resuming: the unlock first (it may follow an app being opened), then the return, then the step back. */
    fun onResume(unlockPending: Boolean, returningFromApp: Boolean, steppedBack: Boolean): Entry = when {
        unlockPending -> Entry.UNLOCK
        returningFromApp -> Entry.RETURN
        steppedBack -> Entry.STEP_BACK
        else -> Entry.NONE
    }

    /**
     * On pausing without having opened an app (most often the recent apps screen): home steps
     * back a little. Not for a rotation, not while closing, editing, with the Apps screen open,
     * or with an unlock waiting.
     */
    fun stepsBack(
        launchPending: Boolean,
        changingConfigurations: Boolean,
        finishing: Boolean,
        editMode: Boolean,
        drawerClosed: Boolean,
        unlockPending: Boolean,
    ): Boolean = !launchPending && !changingConfigurations && !finishing && !editMode && drawerClosed && !unlockPending

    /** On stopping after opening an app: home waits small behind it, for the zoom back in. */
    fun waitsSmall(launchPending: Boolean, motion: Boolean, drawerClosed: Boolean, editMode: Boolean): Boolean =
        launchPending && motion && drawerClosed && !editMode

    /** The screen turned off: home gets ready to zoom in after unlocking. */
    fun preparesUnlock(motion: Boolean, drawerClosed: Boolean, editMode: Boolean): Boolean =
        motion && drawerClosed && !editMode

    /** Returning from an app animates only on a plain home (else home is simply put back). */
    fun returnAnimates(motion: Boolean, drawerClosed: Boolean, editMode: Boolean, modal: Boolean): Boolean =
        motion && drawerClosed && !editMode && !modal
}
