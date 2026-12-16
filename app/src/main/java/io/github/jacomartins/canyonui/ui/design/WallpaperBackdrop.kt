package io.github.jacomartins.canyonui.ui.design

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.withClip
import io.github.jacomartins.canyonui.data.RenderMode
import io.github.jacomartins.canyonui.wallpaper.CanyonWallpaper
import io.github.jacomartins.canyonui.wallpaper.DayCycle
import io.github.jacomartins.canyonui.wallpaper.Scene
import io.github.jacomartins.canyonui.wallpaper.SceneMath
import io.github.jacomartins.canyonui.util.Motion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The blurred wallpaper behind see-through surfaces in the frosted and glass modes.
 *
 * Android does not let ordinary apps read the wallpaper (that needs a system permission), so the
 * launcher keeps its own copy: the user picks a photo in settings, the launcher sets it as the
 * home wallpaper and keeps the image, or the user captures the screen once (with Android's
 * screen capture consent) while home shows only the wallpaper. When the wallpaper is changed
 * anywhere else the copy no longer matches what is on screen, so it is dropped.
 *
 * Without a copy (a wallpaper set elsewhere, a solid colour, a live wallpaper) the effects use
 * the wallpaper's colours, which Android does share: exact for a solid colour, a gradient of the
 * main colours otherwise.
 */
object WallpaperBackdrop {

    /** A blurred, screen-sized wallpaper (stored small; draw it stretched to [screenW] x [screenH]). */
    /**
     * A blurred, screen-sized wallpaper (stored small; draw it stretched to [screenW] x [screenH]).
     * [screen] is the one to draw behind a whole screen with no lens over it (the Apps screen):
     * glass's own [bitmap] is only lightly blurred because the lens does the rest, so drawn
     * plainly it was the wallpaper almost sharp. In the frosted mode they are the same.
     */
    class Blur(val bitmap: Bitmap, val screen: Bitmap, val screenW: Int, val screenH: Int, val mode: RenderMode)

    private const val TAG = "WallpaperBackdrop"

    /** Width of the animated scene's live frame for the effects (height by the screen's shape). */
    private const val FRAME_W = 72
    /** The effects follow an animated scene ten times a second (the scenes move slowly). */
    private const val FRAME_MS = 100L
    /** Day cycle: the effects' copy is lit again when the light has moved this many minutes. */
    private const val RELIGHT_MIN = 5
    private const val FILE = "wallpaper_copy.png"
    private const val PREFS = "wallpaper_copy"
    private const val KEY_VALID = "valid"
    private const val KEY_ID = "wallpaper_id"
    private const val KEY_LIVE = "live_component"

    /** A wallpaper change this soon after setting our own is our own. */
    private const val OWN_CHANGE_MS = 15_000L

    private val main = Handler(Looper.getMainLooper())
    private var mode = RenderMode.TRANSLUCENT
    private var copy: Bitmap? = null
    private var setAt = 0L
    private var listening = false

    private val _hasCopy = MutableStateFlow(false)

    /** Widgets draw the effect behind their card (Settings > Transparency). */
    @Volatile
    var widgetEffects = true

    /** The effects use the wallpaper's colours only (no copy of the image). */
    private val _colorsOnly = MutableStateFlow(false)
    val colorsOnly: StateFlow<Boolean> = _colorsOnly.asStateFlow()

    /** True while the launcher's copy matches the wallpaper on screen. */
    val hasCopy: StateFlow<Boolean> = _hasCopy.asStateFlow()

    private val _source = MutableStateFlow<Bitmap?>(null)

    /** The sharp wallpaper copy while a blur mode is on (what Haze blurs itself); else null. */
    val source: StateFlow<Bitmap?> = _source.asStateFlow()

    private val _active = MutableStateFlow<Blur?>(null)

    /** The blur to draw behind surfaces now; null = plain translucent surfaces. */
    val active: StateFlow<Blur?> = _active.asStateFlow()

    /** Called with the settings' mode; loads the copy the first time it is needed. */
    suspend fun setMode(context: Context, newMode: RenderMode) {
        mode = newMode
        listen(context)
        if (copy == null && _hasCopy.value.not()) load(context)
        rebuild()
    }

    /**
     * Makes sure the blur shows what was last set here: reloads the kept copy from disk when it
     * is valid but not (or no longer) in memory, and rebuilds the blur. Home calls it when it
     * comes back, and it runs after a wallpaper is set.
     */
    suspend fun refresh(context: Context) {
        if (copy == null) load(context)
        if (copy != null && (_active.value == null || _active.value?.mode != mode)) rebuild()
    }

    /** True while [setFromPhoto] runs: the wallpaper changes under it, but the copy is coming. */
    @Volatile
    var setting = false
        private set

    /** Checks the copy still matches the wallpaper (when Android tells apps the wallpaper id). */
    suspend fun check(context: Context) {
        // Our own change: the id is saved once the set finishes (checking before that read the
        // previous id and threw the new copy away).
        if (setting || SystemClock.elapsedRealtime() - setAt < OWN_CHANGE_MS) return
        // Canyon's own live wallpaper: nothing to check, it is drawn from the same choice.
        if (syncOwn(context) || ownWas) {
            ownWas = false
            if (ownScene == null) load(context)
            rebuild()
            return
        }
        when {
            _hasCopy.value -> if (!stillSame(context)) invalidate(context) else return
            // Colours may have changed while away.
            _colorsOnly.value || copy == null -> fromColors(context)
            else -> return
        }
        rebuild()
    }

    /**
     * Makes [uri] (a photo the user picked) the wallpaper of [which] (home, lock or both:
     * WallpaperManager flags), cropped to the screen. A home wallpaper is kept as the copy to
     * blur. Returns false when it could not be read or set.
     */
    suspend fun setFromPhoto(
        context: Context,
        uri: Uri,
        which: Int = WallpaperManager.FLAG_SYSTEM,
        /** The part of the photo to use (0..1 of its width and height); null = its centre. */
        crop: RectF? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        setting = true
        try {
            val (w, h) = screenSize(context)
            val cropped = screenPhoto(context, uri, crop)
            val wm = WallpaperManager.getInstance(context)
            // Screen-sized wallpaper, so what is on screen is exactly the copy (no scrolling).
            runCatching { wm.suggestDesiredDimensions(w, h) }
            setAt = SystemClock.elapsedRealtime()
            val id = wm.setBitmap(cropped, null, true, which)
            if (which and WallpaperManager.FLAG_SYSTEM == 0) return@withContext true
            File(context.filesDir, FILE).outputStream().use { cropped.compress(Bitmap.CompressFormat.PNG, 100, it) }
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
                putBoolean(KEY_VALID, true)
                putInt(KEY_ID, wallpaperId(context) ?: id)
                remove(KEY_LIVE)
            }
            copy = cropped
            ownScene = null
            _hasCopy.value = true
            _colorsOnly.value = false
            rebuild()
            true
        } catch (e: Exception) {
            Log.w(TAG, "Could not set the wallpaper", e)
            false
        } finally {
            setting = false
        }
    }

    private suspend fun load(context: Context) = withContext(Dispatchers.IO) {
        if (syncOwn(context)) return@withContext
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val file = File(context.filesDir, FILE)
        if (prefs.getBoolean(KEY_VALID, false) && file.exists()) {
            copy = try {
                android.graphics.BitmapFactory.decodeFile(file.path)
            } catch (e: OutOfMemoryError) {
                null
            }
        }
        _hasCopy.value = copy != null
        if (copy == null) fromColors(context)
    }

    /** No copy of the image: one painted from the wallpaper's colours, when Android gives them. */
    private fun fromColors(context: Context) {
        val colors = try {
            WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        } catch (e: Exception) {
            null
        }
        if (colors == null) {
            copy = null
            _colorsOnly.value = false
            return
        }
        val (w, h) = screenSize(context)
        val bmp = createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1))
        val c = Canvas(bmp)
        val main = colors.primaryColor.toArgb()
        val others = listOfNotNull(colors.secondaryColor?.toArgb(), colors.tertiaryColor?.toArgb())
        if (others.isEmpty()) {
            // A solid colour wallpaper: exactly that colour.
            c.drawColor(main)
        } else {
            val stops = (listOf(main) + others).toIntArray()
            c.drawPaint(Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, w * 0.3f, h.toFloat(), stops, null, android.graphics.Shader.TileMode.CLAMP) })
        }
        copy = bmp
        _colorsOnly.value = true
    }

    private fun invalidate(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(KEY_VALID, false) }
        File(context.filesDir, FILE).delete()
        copy = null
        _hasCopy.value = false
        _active.value = null
        _source.value = null
        fromColors(context)
    }

    /** The wallpaper's colours changed: still the copied wallpaper (a live one moving), or another one. */
    private fun stillSame(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val live = prefs.getString(KEY_LIVE, null)
        if (live != null) return WallpaperManager.getInstance(context).wallpaperInfo?.component?.flattenToString() == live
        val saved = prefs.getInt(KEY_ID, -1)
        // Android does not always tell the id: then it cannot be told apart, so it is kept.
        val now = wallpaperId(context) ?: return true
        return saved == -1 || now == saved
    }

    /** The wallpaper changing elsewhere (not by us, just now) makes the copy stale. */
    private fun listen(context: Context) {
        if (listening) return
        listening = true
        val app = context.applicationContext
        // A scene or Day cycle photo chosen in Canyon while its wallpaper is on.
        CanyonWallpaper.prefs(app).registerOnSharedPreferenceChangeListener(ownChoice)
        WallpaperManager.getInstance(app).addOnColorsChangedListener({ _, which ->
            if (which and WallpaperManager.FLAG_SYSTEM == 0) return@addOnColorsChangedListener
            // Canyon's own live wallpaper set (or replaced by another).
            if (syncOwn(app) || ownWas) {
                ownWas = false
                kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                    if (ownScene == null) load(app)
                    rebuild()
                }
                return@addOnColorsChangedListener
            }
            if (setting || SystemClock.elapsedRealtime() - setAt <= OWN_CHANGE_MS) return@addOnColorsChangedListener
            when {
                // Painted from the colours: paint it again.
                _colorsOnly.value -> fromColors(app)
                _hasCopy.value && stillSame(app) -> return@addOnColorsChangedListener
                else -> invalidate(app)
            }
            kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch { rebuild() }
        }, main)
    }

    /**
     * Keeps [shot] (the screen captured while home showed only the wallpaper) as the copy. A live
     * wallpaper stays this one frame; it is kept until another wallpaper is set.
     */
    suspend fun setFromCapture(context: Context, shot: Bitmap) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val (w, h) = screenSize(app)
        val img = if (shot.width == w && shot.height == h) shot else centerCrop(shot, w, h)
        File(app.filesDir, FILE).outputStream().use { img.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val wm = WallpaperManager.getInstance(app)
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit {
            putBoolean(KEY_VALID, true)
            putInt(KEY_ID, wallpaperId(app) ?: -1)
            val live = wm.wallpaperInfo?.component?.flattenToString()
            if (live != null) putString(KEY_LIVE, live) else remove(KEY_LIVE)
        }
        copy = img
        ownScene = null
        _hasCopy.value = true
        _colorsOnly.value = false
        rebuild()
    }

    // --- Canyon UI's own live wallpaper ------------------------------------------------------

    /** The scene of Canyon's wallpaper on screen; null when the wallpaper is someone else's. */
    @Volatile
    private var ownScene: Scene? = null

    /** Canyon's wallpaper was on screen and has just been replaced. */
    @Volatile
    private var ownWas = false

    private var appContext: Context? = null
    private var homeVisible = false
    private var ticking = false
    private var lightAt = -1

    // The animated scene's live frame for the effects: small (it is smooth), drawn off the main
    // thread into [nextPixels] and copied into [frameBitmap] on it.
    private var frameBitmap: Bitmap? = null
    private var frameScreenW = 0
    private var frameScreenH = 0
    private var nextPixels = IntArray(0)
    private val frameThread by lazy { java.util.concurrent.Executors.newSingleThreadExecutor() }

    /** Bumped each time the live frame changes: Compose surfaces read it while drawing. */
    val frame = androidx.compose.runtime.mutableIntStateOf(0)

    private val ownChoice = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        val ctx = appContext ?: return@OnSharedPreferenceChangeListener
        if (CanyonWallpaper.isActive(ctx)) {
            lightAt = -1
            kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
                withContext(Dispatchers.IO) { syncOwn(ctx) }
                rebuild()
            }
        }
    }

    /**
     * Follows Canyon's own wallpaper when it is on screen: Day cycle's lit photo becomes the
     * copy, an animated scene gets its live frame. True when it is on screen.
     */
    private fun syncOwn(context: Context): Boolean {
        val app = context.applicationContext
        appContext = app
        val scene = CanyonWallpaper.activeScene(app)
        if (scene == null) {
            if (ownScene != null) {
                ownScene = null
                ownWas = true
                copy = null
                _hasCopy.value = false
            }
            return false
        }
        ownScene = scene
        _colorsOnly.value = false
        _hasCopy.value = true
        if (!scene.animated) {
            frameBitmap = null
            copy = stillCopy(app, scene)
        } else {
            copy = null
            val (w, h) = screenSize(app)
            frameScreenW = w
            frameScreenH = h
            val fh = (FRAME_W * h / w.coerceAtLeast(1)).coerceAtLeast(1)
            if (frameBitmap?.let { it.width == FRAME_W && it.height == fh } != true) {
                frameBitmap = createBitmap(FRAME_W, fh)
                nextPixels = IntArray(FRAME_W * fh)
            }
            renderFrame(now = true)
        }
        return true
    }

    /** A still scene (Day cycle, Day gradient) as it is now, screen sized; null when there is none. */
    private fun stillCopy(app: Context, scene: Scene): Bitmap? =
        if (scene.timeOfDay) dayGradientCopy(app, scene) else dayCycleCopy(app)

    /** A day gradient now: drawn small (it is smooth) and stretched to the screen. */
    private fun dayGradientCopy(app: Context, scene: Scene): Bitmap {
        val (w, h) = screenSize(app)
        val sw = (w / 4).coerceAtLeast(1)
        val sh = (h / 4).coerceAtLeast(1)
        val px = IntArray(sw * sh)
        val minute = CanyonWallpaper.minuteOfDay()
        lightAt = minute
        SceneMath.render(scene, CanyonWallpaper.minuteNow(), sw, sh, h / w.coerceAtLeast(1).toFloat(), px)
        return createBitmap(sw, sh).apply { setPixels(px, 0, sw, 0, 0, sw, sh) }.scale(w, h)
    }

    /** The Day cycle's photo lit for now, screen sized; null when no photo was chosen. */
    private fun dayCycleCopy(app: Context): Bitmap? {
        val photo = CanyonWallpaper.photo(app) ?: return null
        val (w, h) = screenSize(app)
        val out = createBitmap(w, h)
        val minute = CanyonWallpaper.minuteOfDay()
        lightAt = minute
        DayCycle.draw(Canvas(out), photo, Rect(0, 0, w, h), DayCycle.at(minute))
        return out
    }

    /** Home is on screen ([on]) or not: the live frame runs only while it is. */
    fun setHomeVisible(context: Context, on: Boolean) {
        homeVisible = on
        appContext = context.applicationContext
        updateTicker()
        // Day cycle: the light moved on while away.
        if (on && ownScene?.animated == false && lightStale()) relight()
    }

    /** The day wallpapers' look changed (dark mode on or off): the effects' copy is made again. */
    fun relightNow() {
        if (ownScene?.animated != false) return
        lightAt = -1
        relight()
    }

    private fun lightStale() = lightAt < 0 || kotlin.math.abs(CanyonWallpaper.minuteOfDay() - lightAt) >= RELIGHT_MIN

    private fun relight() {
        val ctx = appContext ?: return
        val scene = ownScene ?: return
        kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
            copy = withContext(Dispatchers.IO) { stillCopy(ctx, scene) }
            rebuild()
        }
    }

    // Day cycle while home is shown: the effects' copy follows the light every few minutes.
    private val relightTick = object : Runnable {
        override fun run() {
            if (ownScene?.animated != false || !homeVisible) return
            if (lightStale()) relight()
            main.postDelayed(this, RELIGHT_MIN * 60_000L)
        }
    }

    private val frameTick = object : Runnable {
        override fun run() {
            if (!ticking) return
            renderFrame(now = false)
            main.postDelayed(this, FRAME_MS)
        }
    }

    private fun updateTicker() {
        val scene = ownScene
        val animate = scene != null && scene.animated && homeVisible && mode != RenderMode.TRANSLUCENT
        if (animate && !ticking) {
            ticking = true
            main.post(frameTick)
        } else if (!animate && ticking) {
            ticking = false
            main.removeCallbacks(frameTick)
        }
        main.removeCallbacks(relightTick)
        if (scene != null && !scene.animated && homeVisible) main.postDelayed(relightTick, RELIGHT_MIN * 60_000L)
    }

    /** Draws the scene's frame for now; [now] on this thread, otherwise off the main thread. */
    private fun renderFrame(now: Boolean) {
        val scene = ownScene ?: return
        val bmp = frameBitmap ?: return
        val w = bmp.width
        val h = bmp.height
        val aspect = frameScreenH / frameScreenW.coerceAtLeast(1).toFloat()
        val px = nextPixels
        val draw = {
            SceneMath.render(scene, SystemClock.elapsedRealtime() / 1000f, w, h, aspect, px)
        }
        val show = {
            if (frameBitmap === bmp) {
                bmp.setPixels(px, 0, w, 0, 0, w, h)
                // Views redraw their piece of it; Compose surfaces read [frame] while drawing.
                if (!quiet()) tracked.toList().forEach { it.invalidate() }
                frame.intValue++
            }
        }
        if (now) {
            draw()
            bmp.setPixels(px, 0, w, 0, 0, w, h)
        } else {
            frameThread.execute {
                draw()
                main.post(show)
            }
        }
    }

    private suspend fun rebuild() {
        updateTicker()
        // An animated scene of Canyon's own: its live frame is the effect's picture. Smooth by
        // nature, it needs no blur of its own.
        val scene = ownScene
        val f = frameBitmap
        if (scene != null && scene.animated && f != null) {
            if (mode == RenderMode.TRANSLUCENT) {
                _active.value = null
                _source.value = null
            } else {
                _source.value = f
                _active.value = Blur(f, f, frameScreenW, frameScreenH, mode)
            }
            return
        }
        val src = copy
        val m = mode
        if (src == null || m == RenderMode.TRANSLUCENT) {
            _active.value = null
            _source.value = null
            return
        }
        _source.value = src
        _active.value = withContext(Dispatchers.Default) {
            val own = blur(src, m)
            // Glass behind a whole screen: between glass's light blur and frosted's heavy one.
            val screen = if (m == RenderMode.GLASS) blur(src, factor = 6, radius = 3, saturation = 1.1f) else own
            Blur(own, screen, src.width, src.height, m)
        }
    }

    /**
     * Blurs [src] cheaply: shrink it (most of the blur), then three box-blur passes to smooth the
     * shrunk pixels. Frosted shrinks more and lifts saturation a little, like frosted glass;
     * glass keeps more detail (half the screen's resolution: smooth when stretched, far from
     * full size).
     */
    private fun blur(src: Bitmap, mode: RenderMode): Bitmap =
        // Glass: half the screen's resolution and a light blur (the lens does the rest).
        if (mode == RenderMode.FROSTED) blur(src, factor = 12, radius = 3, saturation = 1.25f)
        else blur(src, factor = 2, radius = 2, saturation = 1.1f)

    /** [src] shrunk by [factor], then three box-blur passes of [radius] over the shrunk pixels. */
    private fun blur(src: Bitmap, factor: Int, radius: Int, saturation: Float): Bitmap {
        val w = (src.width / factor).coerceAtLeast(1)
        val h = (src.height / factor).coerceAtLeast(1)
        val small = createBitmap(w, h)
        Canvas(small).drawBitmap(
            src, null, Rect(0, 0, w, h),
            Paint(Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(saturation) })
            },
        )
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        repeat(3) {
            boxPass(px, tmp, w, h, radius, horizontal = true)
            boxPass(tmp, px, w, h, radius, horizontal = false)
        }
        small.setPixels(px, 0, w, 0, 0, w, h)
        return small
    }

    /** One box-blur pass along rows or columns, edges clamped. */
    private fun boxPass(input: IntArray, out: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val div = 2 * r + 1
        for (line in 0 until lines) {
            fun at(i: Int): Int {
                val c = i.coerceIn(0, len - 1)
                return if (horizontal) input[line * w + c] else input[c * w + line]
            }
            var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) {
                val c = at(i)
                sr += (c shr 16) and 0xFF; sg += (c shr 8) and 0xFF; sb += c and 0xFF
            }
            for (i in 0 until len) {
                val idx = if (horizontal) line * w + i else i * w + line
                out[idx] = (0xFF shl 24) or ((sr / div) shl 16) or ((sg / div) shl 8) or (sb / div)
                val add = at(i + r + 1)
                val sub = at(i - r)
                sr += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
                sg += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
                sb += (add and 0xFF) - (sub and 0xFF)
            }
        }
    }

    /**
     * [uri] decoded near the screen's size and cut to it: the [crop] part (0..1 fractions), or
     * its centre. Throws when it cannot be read.
     */
    fun screenPhoto(context: Context, uri: Uri, crop: RectF?): Bitmap {
        val (w, h) = screenSize(context)
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            // Decode near the screen size (for the chosen part): enough detail, far less
            // memory than a full photo.
            val cw = crop?.width()?.coerceIn(0.01f, 1f) ?: 1f
            val ch = crop?.height()?.coerceIn(0.01f, 1f) ?: 1f
            val s = max(w / (info.size.width * cw), h / (info.size.height * ch)).coerceAtMost(1f)
            decoder.setTargetSize((info.size.width * s).roundToInt().coerceAtLeast(1), (info.size.height * s).roundToInt().coerceAtLeast(1))
        }
        return if (crop == null) centerCrop(decoded, w, h) else region(decoded, crop, w, h)
    }

    /** The [crop] part of [src] (0..1 fractions), scaled to [w] x [h]. */
    private fun region(src: Bitmap, crop: RectF, w: Int, h: Int): Bitmap {
        val l = (crop.left * src.width).roundToInt().coerceIn(0, src.width - 1)
        val t = (crop.top * src.height).roundToInt().coerceIn(0, src.height - 1)
        val r = (crop.right * src.width).roundToInt().coerceIn(l + 1, src.width)
        val b = (crop.bottom * src.height).roundToInt().coerceIn(t + 1, src.height)
        return Bitmap.createBitmap(src, l, t, r - l, b - t).scale(w, h)
    }

    private fun centerCrop(src: Bitmap, w: Int, h: Int): Bitmap {
        val s = max(w / src.width.toFloat(), h / src.height.toFloat())
        val sw = (src.width * s).roundToInt().coerceAtLeast(w)
        val sh = (src.height * s).roundToInt().coerceAtLeast(h)
        val scaled = if (sw == src.width && sh == src.height) src else src.scale(sw, sh)
        return Bitmap.createBitmap(scaled, (sw - w) / 2, (sh - h) / 2, w, h)
    }

    /** The full screen in pixels, system bars included (the wallpaper covers it all). */
    fun screenSize(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(WindowManager::class.java)
        return if (Build.VERSION.SDK_INT >= 30) {
            val b = wm.maximumWindowMetrics.bounds
            b.width() to b.height()
        } else {
            val m = android.util.DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(m)
            m.widthPixels to m.heightPixels
        }
    }

    /** The home wallpaper's id, when Android lets this app read it (some versions do not). */
    private fun wallpaperId(context: Context): Int? = try {
        WallpaperManager.getInstance(context).getWallpaperId(WallpaperManager.FLAG_SYSTEM).takeIf { it > 0 }
    } catch (e: SecurityException) {
        null
    }

    // ------------------------------------------------------------------------------- drawing

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val dst = RectF()
    private val loc = IntArray(2)

    /**
     * Draws the blur behind [view] inside [clip] (view coordinates), lined up with the wallpaper
     * however the view is scrolled or scaled. Returns false when there is nothing to draw.
     * [lift]: a glass pane (folder, search bar, widget card) that sits over the wallpaper, with
     * [GlassLift]'s shadow and rim glint; not the edit-mode backdrop or a drag copy.
     */
    fun draw(canvas: Canvas, view: View, clip: Path, radius: Float = -1f, lift: Boolean = false): Boolean {
        val b = _active.value ?: return false
        view.getLocationOnScreen(loc)
        var scale = 1f
        var v: View? = view
        while (v != null) {
            scale *= v.scaleX
            v = v.parent as? View
        }
        if (scale <= 0f) return false
        // Gliding back into line after a whole-screen animation: from where it was last drawn.
        val from = settleFrom[view]
        if (from != null && settle < 1f) {
            loc[0] = (from[0] + (loc[0] - from[0]) * settle).roundToInt()
            loc[1] = (from[1] + (loc[1] - from[1]) * settle).roundToInt()
            scale = from[2] + (scale - from[2]) * settle
        }
        drawnAt.getOrPut(view) { FloatArray(3) }.let { it[0] = loc[0].toFloat(); it[1] = loc[1].toFloat(); it[2] = scale }
        return drawAt(canvas, view, clip, radius, loc[0], loc[1], scale, lift)
    }

    /**
     * [draw] for a surface whose place on screen is known ([x], [y]: its top left, at [scale])
     * rather than taken from a View: the search screen's field (Compose), drawn exactly like
     * home's bar. [view] only keys the shader and gives the density.
     */
    private val atLoc = IntArray(2)

    fun drawAt(canvas: Canvas, view: View, clip: Path, radius: Float, x: Int, y: Int, scale: Float, lift: Boolean = false): Boolean {
        val b = _active.value ?: return false
        val loc = atLoc.also { it[0] = x; it[1] = y }
        // Glass on Android 13+: the lens shader ([radius] is the outline's corner radius).
        val lifted = lift && b.mode == RenderMode.GLASS
        if (lifted) GlassLift.shadow(canvas, clip, view.resources.displayMetrics.density)
        val glint = if (lifted) GlassLift.GLINT else 0f
        if (b.mode == RenderMode.GLASS && Build.VERSION.SDK_INT >= 33 &&
            GlassShader.draw(canvas, view, clip, radius, b.bitmap, b.screenW, b.screenH, loc, scale, glint)
        ) {
            return true
        }
        canvas.withClip(clip) {
            scale(1f / scale, 1f / scale)
            translate(-loc[0].toFloat(), -loc[1].toFloat())
            dst.set(0f, 0f, b.screenW.toFloat(), b.screenH.toFloat())
            drawBitmap(b.bitmap, null, dst, paint)
        }
        return true
    }

    /**
     * How much of a surface's own colour to keep over the blur. A [dark] colour (dark mode)
     * keeps more, so folders and panels still read dark over a light wallpaper.
     */
    fun fillShare(dark: Boolean): Float = when (_active.value?.mode) {
        RenderMode.FROSTED -> if (dark) 0.85f else 0.55f
        RenderMode.GLASS -> if (dark) 0.65f else 0.3f
        else -> 1f
    }

    /** [fillShare] for an ARGB colour, judged by its brightness. */
    fun fillShareFor(color: Int): Float = fillShare(dark = androidx.core.graphics.ColorUtils.calculateLuminance(color or (0xFF shl 24)) < 0.5)

    /**
     * Redraws [view] whenever it moves on screen (page scroll, edit-mode zoom) while a blur is
     * shown, so the blur stays still under it. Install once, from the view's constructor.
     */
    fun track(view: View) {
        tracked.add(view)
        val last = IntArray(2) { Int.MIN_VALUE }
        val now = IntArray(2)
        var lastScale = 0f
        val listener = ViewTreeObserver.OnPreDrawListener {
            if (_active.value != null && !quiet()) {
                view.getLocationOnScreen(now)
                var s = 1f
                var v: View? = view
                while (v != null) { s *= v.scaleX; v = v.parent as? View }
                if (now[0] != last[0] || now[1] != last[1] || s != lastScale) {
                    last[0] = now[0]; last[1] = now[1]; lastScale = s
                    view.invalidate()
                }
            }
            true
        }
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = v.viewTreeObserver.addOnPreDrawListener(listener)
            override fun onViewDetachedFromWindow(v: View) = v.viewTreeObserver.removeOnPreDrawListener(listener)
        })
    }

    // Whole-screen animations (the Apps screen sliding over home, the unlock and return zoom,
    // edit mode's zoom) move every tracked view on every frame. Re-aligning each one's blur then
    // redrew every folder and widget, glass shader included, 60 times a second, and broke the
    // hardware layer those animations draw home through: smooth on the A54, choppy on the A03.
    // Meanwhile the blur moves with the screen (nobody sees it at that speed) and every view
    // re-aligns once at the end.
    private val tracked: MutableSet<View> = java.util.Collections.newSetFromMap(java.util.WeakHashMap())
    private var held = false
    private var quietUntil = 0L
    // Re-aligning in one frame made every blur jump into place as the animation ended, so each
    // glides there instead, from where it was last drawn, over a few frames of a still screen.
    private val realign = Runnable {
        if (held || SystemClock.uptimeMillis() < quietUntil) return@Runnable
        pending = false
        val views = tracked.toList()
        if (!Motion.enabled()) {
            views.forEach { it.invalidate() }
            return@Runnable
        }
        settler.cancel()
        views.forEach { v -> drawnAt[v]?.let { settleFrom[v] = it.copyOf() } }
        settle = 0f
        settler.start()
    }

    /** Where each tracked view's blur was last drawn: screen x, y and scale. */
    private val drawnAt = java.util.WeakHashMap<View, FloatArray>()
    private val settleFrom = java.util.WeakHashMap<View, FloatArray>()

    /** Progress of the glide back into line; 1 = lined up. */
    private var settle = 1f
    private const val SETTLE_MS = 180L
    private val settler by lazy {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SETTLE_MS
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                settle = it.animatedValue as Float
                tracked.toList().forEach { v -> v.invalidate() }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    settle = 1f
                    settleFrom.clear()
                }
            })
        }
    }

    /** Quiet has ended but [realign] has not run yet: views must not snap into line before it. */
    private var pending = false

    private fun quiet() = held || pending || SystemClock.uptimeMillis() < quietUntil

    /**
     * The effects follow every frame of whole-screen animations ([hold] and [quietFor] do
     * nothing): seamless, at the cost of redrawing every effect on every frame (a setting).
     */
    @Volatile
    var followAnimations = false
        set(value) {
            field = value
            if (value) {
                held = false
                quietUntil = 0L
                if (pending) main.post(realign)
            }
        }

    /** Holds re-alignment while [on] (a gesture-driven whole-screen move, such as the Apps screen). */
    fun hold(on: Boolean) {
        if (followAnimations) return
        if (held == on) return
        held = on
        // A new whole-screen move: the glide stops where it is (redrawing on every frame is
        // what the hold avoids).
        if (on) settler.cancel()
        if (!on) {
            pending = true
            main.post(realign)
        }
    }

    /** No re-alignment for [ms] (a whole-screen animation of that length), then once. */
    fun quietFor(ms: Long) {
        if (followAnimations) return
        quietUntil = maxOf(quietUntil, SystemClock.uptimeMillis() + ms)
        pending = true
        main.removeCallbacks(realign)
        settler.cancel()
        main.postDelayed(realign, quietUntil - SystemClock.uptimeMillis() + 16)
    }
}
