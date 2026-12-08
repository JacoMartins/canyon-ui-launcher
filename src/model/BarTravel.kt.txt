package io.github.jacomartins.canyonui.model

/**
 * When home's search bar hands over to the Apps screen's (or search's) own field: the field holds
 * still over home's bar while the screen slides up, then moves to its own place. Pure Kotlin, so
 * the rules are tested without a screen; [io.github.jacomartins.canyonui.HomeActivity] applies the
 * answer.
 */
object BarTravel {

    /** What is true while the screen opens. */
    data class State(
        /** Home's bar is laid out and its place is known (the field can rest on it). */
        val barPlaced: Boolean,
        /** "Search bar instead of page dots" is on. */
        val barMode: Boolean,
        /** A widget sits in the bar's place instead (there is no bar to travel from). */
        val widgetInPlace: Boolean,
        val editMode: Boolean,
        /** The swipe up opens the Apps screen, or Canyon's own search (not another app). */
        val opensCanyonScreen: Boolean,
    )

    enum class Step {
        /** The screen is closed: the travel ends, home's bar shows again. */
        END,

        /** The screen just started to open and the bar can travel: the field takes over. */
        START,

        /** Nothing changes (travelling already, or this opening has no travel). */
        KEEP,
    }

    /**
     * What to do as the screen moves to [progress] (0 closed, 1 open) from [previous], with the
     * travel already on or not ([travelling]).
     */
    fun step(progress: Float, previous: Float, travelling: Boolean, s: State): Step = when {
        progress <= 0f -> Step.END
        // Only as the screen starts to open, never half way (a drag back and forth).
        previous <= 0f && !travelling && canTravel(s) -> Step.START
        else -> Step.KEEP
    }

    fun canTravel(s: State): Boolean = s.barPlaced && s.barMode && !s.widgetInPlace && !s.editMode && s.opensCanyonScreen

    /** The field goes up with the keyboard (search) rather than down to the Apps screen's place. */
    fun withKeyboard(searchOnly: Boolean, focusOnOpen: Boolean): Boolean = searchOnly || focusOnOpen
}
