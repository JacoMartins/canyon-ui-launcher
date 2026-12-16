package io.github.jacomartins.canyonui.data

import android.content.Context
import android.util.Log
import io.github.jacomartins.canyonui.R

/**
 * Timing of the app usage statistics ([AppUsage]), on in the "profiling" build only (a release
 * build with the res flag `usage_timing` on): how long recording a launch takes on the main
 * thread (the update, then the serialization), and how long the disk write takes on its own
 * background thread. Keeps the last [SAMPLES] of each in memory and logs each one, so the median,
 * 95th percentile and maximum can be read in Settings → About (or `adb logcat -s CanyonTiming`).
 * Off, it costs one boolean check.
 */
object UsageTiming {

    enum class Phase(val label: String) {
        UPDATE("main · update"),
        SERIALIZE("main · serialize"),
        DISK("background · disk write"),
    }

    @Volatile var enabled = false
        private set

    private const val SAMPLES = 500
    private const val TAG = "CanyonTiming"

    // Per phase: a ring of the last SAMPLES durations in nanoseconds.
    private val rings = Phase.entries.associateWith { LongArray(SAMPLES) }
    private val counts = Phase.entries.associateWith { intArrayOf(0) }

    fun init(context: Context) {
        enabled = context.resources.getBoolean(R.bool.usage_timing)
    }

    fun add(phase: Phase, nanos: Long) {
        if (!enabled) return
        synchronized(this) {
            val n = counts.getValue(phase)
            rings.getValue(phase)[n[0] % SAMPLES] = nanos
            n[0]++
        }
        Log.d(TAG, "${phase.label}: ${nanos / 1000} µs")
    }

    /** One line per phase: samples, median, p95 and max, in microseconds. */
    fun summary(): String = synchronized(this) {
        Phase.entries.joinToString("\n") { phase ->
            val n = minOf(counts.getValue(phase)[0], SAMPLES)
            if (n == 0) return@joinToString "${phase.label}: no samples yet"
            val sorted = rings.getValue(phase).copyOf(n).sorted()
            fun at(q: Double) = sorted[((n - 1) * q).toInt()] / 1000
            "${phase.label}: n=$n · median ${at(0.5)} µs · p95 ${at(0.95)} µs · max ${sorted.last() / 1000} µs"
        }
    }
}
