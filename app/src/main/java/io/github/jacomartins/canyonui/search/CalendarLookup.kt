package io.github.jacomartins.canyonui.search

import android.content.Context
import android.provider.CalendarContract

/** An upcoming calendar event with a place: where a ride can take you. */
class CalendarEvent(val title: String, val location: String, val begin: Long)

/**
 * Reads the phone's calendar (once the user allows it) for the events of the coming days that
 * have an address, so "uber to" can offer them by name. Read-only; kept for a minute, since
 * search asks again on every key press.
 */
class CalendarLookup(private val context: Context) {

    @Volatile private var cached: Pair<Long, List<CalendarEvent>>? = null

    /** Events with a place from an hour ago to [DAYS] days ahead, soonest first. */
    fun upcoming(): List<CalendarEvent> {
        val now = System.currentTimeMillis()
        cached?.let { (at, list) -> if (now - at < CACHE_MS) return list }
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath((now - HOUR).toString())
            .appendPath((now + DAYS * 24 * HOUR).toString())
            .build()
        val cols = arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.BEGIN)
        val out = ArrayList<CalendarEvent>()
        context.contentResolver.query(uri, cols, null, null, "${CalendarContract.Instances.BEGIN} ASC")?.use { c ->
            while (c.moveToNext() && out.size < MAX) {
                val place = c.getString(1)?.trim().orEmpty()
                if (place.isEmpty()) continue
                val title = c.getString(0)?.trim().orEmpty().ifEmpty { place }
                out += CalendarEvent(title, place, c.getLong(2))
            }
        }
        // A repeating event shows once, at its next time.
        return out.distinctBy { it.title to it.location }.also { cached = now to it }
    }

    fun clear() {
        cached = null
    }

    private companion object {
        const val HOUR = 3_600_000L
        const val DAYS = 14
        const val MAX = 40
        const val CACHE_MS = 60_000L
    }
}
