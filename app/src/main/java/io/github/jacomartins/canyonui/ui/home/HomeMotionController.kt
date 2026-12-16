package io.github.jacomartins.canyonui.ui.home

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.graphics.drawable.toDrawable
import io.github.jacomartins.canyonui.model.EntryMotion
import io.github.jacomartins.canyonui.util.Motion
import io.github.jacomartins.canyonui.ui.design.WallpaperBackdrop
import java.lang.ref.WeakReference

/**
 * Home's entry animations: the zoom in after unlocking, the return from an app (home zooms in,
 * the app's icon lands in its place), and the small step back while the recent apps screen is
 * up. Moved out of HomeActivity, which keeps the lifecycle and reports its moments here in order:
 * an app opened ([rememberIcon], [launched]), paused, stopped, resumed, focused, the screen off or
 * on ([screenReceiver]). Which animation plays is decided by [EntryMotion].
 *
 * What it owns: the four flags (an app is being opened, home returns from one, an unlock waits,
 * home stepped back) and the icon an app was opened from. What it does not: edit mode, the Apps
 * screen, open menus; it asks [host] for those.
 */
class HomeMotionController(
    private val activity: Activity,
    private val home: HomeScreenLayout,
    private val dragLayer: DragLayer,
    private val host: Host,
) {
    /** What the animations need to know about home. */
    interface Host {
        val editMode: Boolean
        val drawerClosed: Boolean

        /** A menu, sheet or folder is open over home. */
        val modal: Boolean
    }

    // Return-to-home animation: the icon an app was opened from, and whether we left for it.
    private var launchedFrom: WeakReference<View>? = null
    private var launchPending = false
    private var returningFromApp = false

    // Screen off: home waits small and hidden, and zooms in once the phone is unlocked.
    private var unlockPending = false

    // Paused without opening an app (most often the recent apps gesture): home steps back a little.
    private var steppedBack = false

    private val decelerate = DecelerateInterpolator()

    /** Screen off, on and unlocked; HomeActivity registers it while it exists. */
    val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> prepareUnlock()
                Intent.ACTION_USER_PRESENT -> if (unlockPending && activity.hasWindowFocus()) playUnlock()
                Intent.ACTION_SCREEN_ON -> {
                    // No lock screen at all: nothing else announces the way back to home.
                    if (unlockPending && !keyguardLocked() && activity.hasWindowFocus()) playUnlock()
                }
            }
        }
    }

    /** The icon an app is being opened from (null: from elsewhere, no landing when it closes). */
    fun rememberIcon(icon: View?) {
        launchedFrom = icon?.let { WeakReference(it) }
    }

    /** An app (or another app's screen) is opening from home. */
    fun launched() {
        launchPending = true
    }

    fun onResume() {
        when (EntryMotion.onResume(unlockPending, returningFromApp, steppedBack)) {
            EntryMotion.Entry.UNLOCK -> {
                // Plays when home gets the focus (onWindowFocusChanged), after the lock screen.
                if (activity.hasWindowFocus()) playUnlock()
                returningFromApp = false
                steppedBack = false
            }
            EntryMotion.Entry.RETURN -> {
                returningFromApp = false
                steppedBack = false
                playReturnAnimation(launchedFrom?.get())
                launchedFrom = null
            }
            EntryMotion.Entry.STEP_BACK -> {
                steppedBack = false
                homeTo(1f, 1f, STEP_BACK_MS)
            }
            EntryMotion.Entry.NONE -> Unit
        }
    }

    fun onPause() {
        // Not an app launch, not a rotation: the recent apps screen (or another screen of ours).
        if (EntryMotion.stepsBack(launchPending, activity.isChangingConfigurations, activity.isFinishing, host.editMode, host.drawerClosed, unlockPending)) {
            steppedBack = true
            homeTo(STEP_BACK_SCALE, 1f, STEP_BACK_MS)
        }
    }

    fun onStop() {
        if (launchPending) {
            returningFromApp = true
            // Waits small behind the app, for the zoom back in.
            if (EntryMotion.waitsSmall(launchPending, Motion.enabled(), host.drawerClosed, host.editMode)) setHomeSmall()
        }
        launchPending = false
    }

    fun onWindowFocusChanged(hasFocus: Boolean) {
        if (hasFocus && unlockPending && !keyguardLocked()) playUnlock()
    }

    private fun keyguardLocked() = activity.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    /** Animates the pages, dock and dots to [scale] and [alpha] about the screen centre. */
    private fun homeTo(scale: Float, alpha: Float, ms: Long) {
        if (Motion.enabled()) WallpaperBackdrop.quietFor(ms)
        for (v in zoomedHomeViews()) {
            v.pivotY = home.height / 2f - v.top
            v.pivotX = v.width / 2f
            v.animate().cancel()
            if (Motion.enabled()) {
                v.animate().scaleX(scale).scaleY(scale).alpha(alpha).setDuration(ms).setInterpolator(decelerate).withLayer().start()
            } else {
                v.scaleX = scale; v.scaleY = scale; v.alpha = alpha
            }
        }
    }

    private fun prepareUnlock() {
        if (!EntryMotion.preparesUnlock(Motion.enabled(), host.drawerClosed, host.editMode)) return
        unlockPending = true
        setHomeSmall()
    }

    /**
     * What zooms and fades with home (unlock, an app closing): the pages, the dock, and the page
     * dots, or the search bar in their place (the dots then stay hidden).
     */
    private fun zoomedHomeViews(): List<View> =
        listOf(home.workspace, if (home.searchBarMode) home.searchView else home.indicator, home.hotseat)

    /** Home at two thirds of its size and hidden, ready to zoom in. */
    private fun setHomeSmall() {
        for (v in zoomedHomeViews()) {
            v.animate().cancel()
            v.pivotY = home.height / 2f - v.top
            v.pivotX = v.width / 2f
            v.scaleX = ENTRY_SCALE; v.scaleY = ENTRY_SCALE
            v.alpha = 0f
        }
    }

    /**
     * The unlock: home zooms in from two thirds of its size. It starts once home has the focus,
     * that is once the lock screen is gone: started earlier, it ran under the lock screen's own
     * closing animation and was over before it could be seen.
     */
    private fun playUnlock() {
        unlockPending = false
        homeTo(1f, 1f, ENTRY_MS)
    }

    /**
     * The system draws the closing app (a third-party launcher cannot take over that part), so
     * the home screen meets it: pages settle in from a slight zoom and the icon the app was
     * opened from grows back into place. Skipped if that icon is gone.
     */
    private fun playReturnAnimation(icon: View?) {
        if (!EntryMotion.returnAnimates(Motion.enabled(), host.drawerClosed, host.editMode, host.modal)) {
            homeTo(1f, 1f, 0)
            return
        }
        // The same zoom in from afar as after unlocking. Home was made small when the app
        // opened (onStop), so it is already small while the app's closing animation shows it.
        // On a hardware layer: scaling and fading the live pages (widgets included) redrew all
        // of them every frame, which dropped frames on 120Hz screens.
        homeTo(1f, 1f, ENTRY_MS)
        if (icon is AppIconView && icon.isAttachedToWindow && icon.parent != null) landOn(icon)
    }

    /**
     * The closing app "lands" on its icon: a copy of the icon comes from large, near the middle
     * of the screen (where the system's closing animation leaves the app), down into the icon's
     * place, following the icon as home zooms in, then the icon itself shows again. Only the
     * phone's own launcher may run the real shrink into the icon (a system-only permission), so
     * this is drawn on home's side, after the app has gone.
     */
    private fun landOn(icon: AppIconView) {
        val bmp = icon.iconImage ?: return
        val ghost = bmp.toDrawable(activity.resources)
        val overlay = dragLayer.overlay
        val root = IntArray(2).also { dragLayer.getLocationInWindow(it) }
        val start = android.graphics.RectF()
        val target = Rect()
        fun currentTarget(): Rect {
            val b = icon.windowBounds()
            val r = icon.iconBounds(Rect())
            val s = b.width().toFloat() / icon.width.coerceAtLeast(1)
            target.set(
                b.left - root[0] + (r.left * s).toInt(), b.top - root[1] + (r.top * s).toInt(),
                b.left - root[0] + (r.right * s).toInt(), b.top - root[1] + (r.bottom * s).toInt(),
            )
            return target
        }
        val t0 = currentTarget()
        // From LAND_SCALE times the icon's size, centred between the screen's middle and the icon.
        val size = t0.width() * LAND_SCALE
        val cx = (dragLayer.width / 2f + t0.exactCenterX()) / 2f
        val cy = (dragLayer.height / 2f + t0.exactCenterY()) / 2f
        start.set(cx - size / 2f, cy - size / 2f, cx + size / 2f, cy + size / 2f)
        icon.iconHidden = true
        overlay.add(ghost)
        android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = LAND_MS
            interpolator = decelerate
            addUpdateListener { a ->
                val k = a.animatedValue as Float
                val t = currentTarget()
                ghost.setBounds(
                    (start.left + (t.left - start.left) * k).toInt(), (start.top + (t.top - start.top) * k).toInt(),
                    (start.right + (t.right - start.right) * k).toInt(), (start.bottom + (t.bottom - start.bottom) * k).toInt(),
                )
                // Fades in over the first third, so it seems to come out of the closing app.
                ghost.alpha = (255 * (k * 3f).coerceAtMost(1f)).toInt()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    overlay.remove(ghost)
                    icon.iconHidden = false
                }
            })
            start()
        }
    }

    /** Where [this] is in the window, at its drawn size (home may be zoomed). */
    private fun View.windowBounds(): Rect {
        val loc = IntArray(2)
        getLocationInWindow(loc)
        val s = ViewMap.scaleOf(dragLayer, this)
        return Rect(loc[0], loc[1], loc[0] + (width * s).toInt(), loc[1] + (height * s).toInt())
    }

    private companion object {
        /** Home's size as it starts to zoom in (unlock, return from an app). */
        const val ENTRY_SCALE = 0.66f
        const val ENTRY_MS = 480L

        /** The recent apps screen: home steps back to this size. */
        const val STEP_BACK_SCALE = 0.92f
        const val STEP_BACK_MS = 220L

        /** The closing app's landing on its icon ([landOn]): how long, and from how large. */
        const val LAND_MS = 420L
        const val LAND_SCALE = 2.4f
    }
}
