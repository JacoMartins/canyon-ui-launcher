package io.github.jacomartins.canyonui.ui.home

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import io.github.jacomartins.canyonui.R
import kotlin.math.roundToInt
import io.github.jacomartins.canyonui.ui.design.DepthRingPainter
import io.github.jacomartins.canyonui.ui.design.WallpaperBackdrop

/**
 * The search bar above the dock, in place of the page dots (a setting): a frosted pill with the
 * search icon, "Search" in the phone's font, and the voice search microphone. Over the wallpaper
 * effect (frosted or glass) it adds a light frost of its own: a faint haze.
 *
 * [plain]: drawn without the wallpaper effect (the copy that travels into the Apps screen's
 * search field while it slides up).
 */
@SuppressLint("ViewConstructor") // Created in code only; never inflated from XML.
class HomeSearchBar(context: Context, private val plain: Boolean = false) : View(context), io.github.jacomartins.canyonui.ui.design.AppFont.Follower {
    private val d = resources.displayMetrics.density
    private val rect = RectF()
    private val path = Path()
    private val ring = DepthRingPainter(d)
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private var solid = false
    private val haze = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = io.github.jacomartins.canyonui.ui.design.Frost.HAZE }
    // The field's text: 16sp in the phone's font, medium weight (the theme's titleMedium).
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 16f, resources.displayMetrics)
        typeface = io.github.jacomartins.canyonui.ui.design.AppFont.typeface(context, 500)
    }
    // Bold here (asked for, the one exception to the regular icons), as in the search field.
    private val icon = ContextCompat.getDrawable(context, R.drawable.ph_search_bold)!!.mutate()
    private val mic = ContextCompat.getDrawable(context, R.drawable.ph_mic_fill)!!.mutate()
    private val note = ContextCompat.getDrawable(context, R.drawable.ph_waveform)!!.mutate()
    private val label = resources.getString(R.string.search)

    /** Shows the microphone (when the phone has voice search). */
    var voice = false
        set(value) {
            if (field != value) { field = value; invalidate() }
        }

    /** Shows the music search button (when a music search app is set in settings). */
    var music = false
        set(value) {
            if (field != value) { field = value; invalidate() }
        }

    /**
     * The small button (iOS's style): a centred pill with a magnifier and "Search", both in the
     * text's colour (asked for); its parent sizes it by [compactWidth].
     */
    var compact = false
        set(value) {
            if (field == value) return
            field = value
            text.textSize = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, if (value) 15f else 16f, resources.displayMetrics)
            requestLayout()
            invalidate()
        }

    /** The button's size: 18dp in, a 16dp magnifier, 6dp, the label, 20dp out; 40dp tall. */
    fun compactWidth(): Int = ((18 + 16 + 6 + 20) * d + text.measureText(label)).roundToInt()

    fun compactHeight(): Int = (40 * d).roundToInt()

    override fun onAppFontChanged() {
        text.typeface = io.github.jacomartins.canyonui.ui.design.AppFont.typeface(context, 500)
        requestLayout()
        invalidate()
    }

    /** Light labels (dark wallpaper behind) or dark ones. */
    var darkBehind = true
        private set

    private var lastTouchX = -1f

    private var styled = false

    /** Colours by the wallpaper behind, until [setStyle] gives the search field's own. */
    fun setColors(labelColor: Int, darkBehind: Boolean) {
        this.darkBehind = darkBehind
        if (styled) { invalidate(); return }
        applyContent(labelColor)
        fill.color = when {
            plain && darkBehind -> 0xB3101216.toInt()
            plain -> 0xB3F4F4F6.toInt()
            darkBehind -> io.github.jacomartins.canyonui.ui.design.Frost.TINT_DARK
            else -> io.github.jacomartins.canyonui.ui.design.Frost.TINT_LIGHT
        }
        invalidate()
    }

    /**
     * The Apps screen's search field's look ([fill], [content], ARGB), at the opacity from
     * settings: the same bar on home and in the screen.
     */
    fun setStyle(fill: Int, content: Int, dark: Boolean) {
        styled = true
        val g = io.github.jacomartins.canyonui.ui.design.SearchIconGradient.colors(dark)
        if (!g.contentEquals(gradColors)) {
            gradColors = g
            gradSize = -1
        }
        // The field's own opacity (the "Search bar opacity" setting); dark mode has no frost.
        solid = dark
        this.fill.color = fill
        applyContent(content)
        PorterDuffColorFilter(io.github.jacomartins.canyonui.ui.design.searchBarMic(content, dark), PorterDuff.Mode.SRC_IN).let { mic.colorFilter = it; note.colorFilter = it }
        invalidate()
    }

    private fun applyContent(color: Int) {
        text.color = color
        val filter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        mic.colorFilter = filter
        note.colorFilter = filter
    }

    // The search icon: white, then the gradient laid over it (kept to its shape).
    private var gradColors = io.github.jacomartins.canyonui.ui.design.SearchIconGradient.colors(dark = true)
    private var gradSize = -1
    private val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = android.graphics.PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
    }

    private fun drawSearchIcon(canvas: Canvas, left: Int, top: Int, size: Int) {
        icon.colorFilter = PorterDuffColorFilter(0xFFFFFFFF.toInt(), PorterDuff.Mode.SRC_IN)
        icon.setBounds(left, top, left + size, top + size)
        if (gradSize != size) {
            gradSize = size
            gradPaint.shader = android.graphics.LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), gradColors, null, android.graphics.Shader.TileMode.CLAMP)
        }
        val layer = canvas.saveLayer(left.toFloat(), top.toFloat(), (left + size).toFloat(), (top + size).toFloat(), null)
        icon.draw(canvas)
        canvas.translate(left.toFloat(), top.toFloat())
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), gradPaint)
        canvas.restoreToCount(layer)
    }

    init {
        contentDescription = label
        isClickable = !plain
        isFocusable = !plain
        if (plain) importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        setColors(0xFFFFFFFF.toInt(), true)
        if (!plain) WallpaperBackdrop.track(this)
        io.github.jacomartins.canyonui.ui.design.AppFont.follow(this)
    }

    /** Whether the last tap was on the microphone. */
    fun tappedMic(): Boolean = !compact && voice && lastTouchX >= width - MIC_AREA_DP * d

    /** Whether the last tap was on the music button (left of the microphone, or in its place). */
    fun tappedMusic(): Boolean {
        if (!music || compact) return false
        val end = if (voice) width - MIC_AREA_DP * d else width.toFloat()
        return lastTouchX >= end - (if (voice) MUSIC_AREA_DP else MIC_AREA_DP) * d && lastTouchX < end
    }

    @SuppressLint("ClickableViewAccessibility") // Only notes where the tap was; the click is the usual one.
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_UP) lastTouchX = event.x
        return super.onTouchEvent(event)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        rect.set(0f, 0f, w.toFloat(), h.toFloat())
        path.reset()
        path.addRoundRect(rect, h / 2f, h / 2f, Path.Direction.CW)
    }

    private var compactTint = 0
    private var compactFilter: PorterDuffColorFilter? = null

    override fun onDraw(canvas: Canvas) {
        val r = height / 2f
        if (!plain) WallpaperBackdrop.draw(canvas, this, path, r, lift = true)
        canvas.drawRoundRect(rect, r, r, fill)
        // The frost: a faint haze over the effect.
        if (!solid) canvas.drawRoundRect(rect, r, r, haze)
        ring.draw(canvas, rect, r, darkBehind)
        // The field's layout: a 24dp search icon 18dp in (in its gradient), the text 12dp after
        // it, a 20dp microphone 18dp from the end.
        // Rounded to whole pixels as the search field's layout rounds dp (to the nearest, not
        // down), so the two bars line up to the pixel.
        val baseline = height / 2f - (text.descent() + text.ascent()) / 2f
        if (compact) {
            val size = (16 * d).roundToInt()
            val left = (18 * d).roundToInt()
            val top = (height - size) / 2
            // The text's colour, made once per colour (not on every frame).
            if (compactTint != text.color) {
                compactTint = text.color
                compactFilter = PorterDuffColorFilter(text.color, PorterDuff.Mode.SRC_IN)
            }
            icon.colorFilter = compactFilter
            icon.setBounds(left, top, left + size, top + size)
            icon.draw(canvas)
            canvas.drawText(label, (left + size + (6 * d).roundToInt()).toFloat(), baseline, text)
            return
        }
        val iconSize = (24 * d).roundToInt()
        val left = (18 * d).roundToInt()
        drawSearchIcon(canvas, left, (height - iconSize) / 2, iconSize)
        canvas.drawText(label, (left + iconSize + (12 * d).roundToInt()).toFloat(), baseline, text)
        if (voice) {
            val size = (20 * d).roundToInt()
            val top = (height - size) / 2
            val right = width - (18 * d).toInt()
            mic.setBounds(right - size, top, right, top + size)
            mic.draw(canvas)
        }
        if (music) {
            // Left of the microphone, its centre 48dp from the microphone's as the search
            // field's two 48dp buttons sit, or in the microphone's place without one.
            val size = (20 * d).roundToInt()
            val top = (height - size) / 2
            val right = width - (18 * d).toInt() - if (voice) (48 * d).roundToInt() else 0
            note.setBounds(right - size, top, right, top + size)
            note.draw(canvas)
        }
    }

    private companion object {
        const val MIC_AREA_DP = 56
        const val MUSIC_AREA_DP = 48

        /** Home's bar keeps this much of the field's opacity. */
    }
}
