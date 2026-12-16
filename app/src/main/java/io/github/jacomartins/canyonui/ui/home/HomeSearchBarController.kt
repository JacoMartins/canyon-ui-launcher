package io.github.jacomartins.canyonui.ui.home

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import io.github.jacomartins.canyonui.R
import io.github.jacomartins.canyonui.model.BarTravel
import io.github.jacomartins.canyonui.ui.drawer.DrawerModel
import io.github.jacomartins.canyonui.ui.settings.MUSIC_ACTIONS

/**
 * Home's search bar: its buttons (microphone, music search), opening search from it, and its
 * hand-over to the Apps screen's field ([BarTravel]). Moved out of HomeActivity, which creates it
 * once [home], [drawer] and [model] exist and calls it at fixed points (settings, drawer moves).
 *
 * What it owns: the bar's own state (spoken from home or not, the drawer's last position, search
 * asked from the bar, the music app). What it does not: edit mode, which app the swipe up opens,
 * how an app is opened; it asks [host] for those. The long-press menu and a widget in the bar's
 * place stay in HomeActivity (they belong to the widget host).
 */
class HomeSearchBarController(
    activity: ComponentActivity,
    private val home: HomeScreenLayout,
    private val drawer: DrawerController,
    private val model: DrawerModel,
    private val host: Host,
) {
    /** What the bar needs from the activity. */
    interface Host {
        val editMode: Boolean
        fun exitEditMode()

        /** The swipe up opens the Apps screen or Canyon search (not another app). */
        val opensCanyonScreen: Boolean

        /** Opens the search app the swipe up is set to, if it is one; false when it is not. */
        fun openSearchApp(): Boolean

        /** Opens a target chosen in settings ([io.github.jacomartins.canyonui.ui.settings.targetIntent]). */
        fun openTarget(target: String, actions: List<String>): Boolean
        fun toast(text: String)
    }

    // Registered while the activity is created (before it starts), as Android requires.
    private val speech = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        val fromHome = voiceOnHome
        voiceOnHome = false
        if (heard != null) {
            model.query = heard
            // Spoken into home's search bar: the search opens with what was said.
            if (fromHome && drawer.isClosed) drawer.open()
        }
    }

    private val res = activity.resources
    private val speechAvailable = activity.packageManager.queryIntentActivities(speechIntent(), 0).isNotEmpty()

    /** The search field's microphone; null when no speech recognizer is installed. */
    val voiceSearch: (() -> Unit)? = if (speechAvailable) ::launchVoiceSearch else null

    /** The music search app set in settings; null hides the music button. */
    var musicTarget: String? = null
        set(value) {
            field = value
            home.searchBar.music = value != null
            model.music = value != null
        }

    private var voiceOnHome = false
    private var lastDrawerProgress = 0f

    /** Search was asked from home's bar: the field takes the keyboard once the screen is open. */
    private var focusOnOpen = false

    init {
        home.searchBar.setOnClickListener {
            when {
                home.searchBar.tappedMusic() -> musicSearch()
                home.searchBar.tappedMic() -> voiceFromHome()
                else -> openSearch()
            }
        }
        home.searchBar.voice = voiceSearch != null
        // The search field rests where home's bar is (its size too): told whenever the bar moves.
        home.searchBar.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateGeometry() }
        home.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateGeometry() }
    }

    /** The music button (home's bar or the search field). */
    fun musicSearch() {
        if (host.editMode) { host.exitEditMode(); return }
        musicTarget?.let { host.openTarget(it, MUSIC_ACTIONS) }
    }

    /** True once if search was asked from home's bar since the last call (the screen just opened). */
    fun takeFocusRequest(): Boolean = focusOnOpen.also { focusOnOpen = false }

    /**
     * The Apps screen (or search) moved: starts or ends the bar's hand-over to its field
     * ([BarTravel]). The field does the moving itself ([DrawerModel.barTravel]).
     */
    fun onDrawerMoved() {
        val p = drawer.progress
        model.progress = p
        val from = lastDrawerProgress
        lastDrawerProgress = p
        val state = BarTravel.State(
            barPlaced = model.bar != null,
            barMode = home.searchBarMode,
            widgetInPlace = home.searchWidget != null,
            editMode = host.editMode,
            opensCanyonScreen = host.opensCanyonScreen,
        )
        when (BarTravel.step(p, from, model.barTravel, state)) {
            BarTravel.Step.END -> {
                if (model.barTravel) model.barTravel = false
                home.searchHeld = false
            }
            BarTravel.Step.START -> {
                model.keyboardTravel = BarTravel.withKeyboard(model.searchOnly, focusOnOpen)
                model.barTravel = true
                home.searchHeld = true
            }
            BarTravel.Step.KEEP -> Unit
        }
    }

    private fun updateGeometry() {
        val bar = home.searchBar
        val on = home.searchBarMode && home.searchWidget == null && bar.isLaidOut && bar.width > 0
        model.bar = if (!on) null else {
            val bottom = home.height - bar.bottom
            // The compact button: the field grows from it to where the full bar would be.
            val next = if (bar.compact) {
                DrawerModel.Bar(bottom, bar.left, bar.height, home.fullBarBottom, home.fullBarLeft, home.fullBarHeight)
            } else {
                DrawerModel.Bar(bottom, bar.left, bar.height)
            }
            // The same value keeps the field from recomposing for nothing.
            if (next == model.bar) model.bar else next
        }
    }

    /** The bar itself: the search the swipe up opens (an app, Canyon search, or the Apps screen's). */
    private fun openSearch() {
        if (host.editMode) { host.exitEditMode(); return }
        if (host.openSearchApp()) return
        focusOnOpen = true
        drawer.open()
    }

    /** The microphone on home's search bar. */
    private fun voiceFromHome() {
        if (host.editMode) { host.exitEditMode(); return }
        voiceOnHome = true
        launchVoiceSearch()
    }

    private fun launchVoiceSearch() {
        try {
            speech.launch(speechIntent())
        } catch (e: ActivityNotFoundException) {
            host.toast(res.getString(R.string.voice_search_unavailable))
        }
    }

    private fun speechIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
}
