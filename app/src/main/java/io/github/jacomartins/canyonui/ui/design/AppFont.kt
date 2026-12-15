package io.github.jacomartins.canyonui.ui.design

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import io.github.jacomartins.canyonui.R
import io.github.jacomartins.canyonui.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The interface's typeface: Canyon UI's own (Inter) unless "Canyon UI typeface" is off, then the
 * phone's font. Compose reads [inter] through the theme; Views (home's labels) ask [typeface] for a
 * weight and listen to [inter] to redraw.
 */
object AppFont {
    private val _inter = MutableStateFlow(true)
    val inter: StateFlow<Boolean> = _inter.asStateFlow()

    @Volatile private var started = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val faces = HashMap<Int, Typeface>()

    /** Follows the setting from here on; cheap to call again. */
    fun start(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        scope.launch {
            SettingsStore(app).settings.map { it.appFont }.distinctUntilChanged().collect {
                _inter.value = it
                // Home's labels are drawn by Views: they pick the new face up on their next pass.
                for (v in views.keys.toList()) v.onAppFontChanged()
            }
        }
    }

    /** A View that draws text with [typeface] and wants a call when the setting changes. */
    interface Follower {
        fun onAppFontChanged()
    }

    private val views = java.util.WeakHashMap<Follower, Unit>()

    fun follow(view: Follower) {
        views[view] = Unit
    }

    /** The typeface at [weight] (400 regular … 700 bold). */
    fun typeface(context: Context, weight: Int): Typeface {
        start(context)
        if (!_inter.value) return Typeface.create(Typeface.DEFAULT, weight, false)
        val family = faces.getOrPut(0) {
            ResourcesCompat.getFont(context.applicationContext, R.font.inter) ?: Typeface.DEFAULT
        }
        return faces.getOrPut(weight) { Typeface.create(family, weight, false) }
    }
}
