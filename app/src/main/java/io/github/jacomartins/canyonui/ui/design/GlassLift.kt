package io.github.jacomartins.canyonui.ui.design

import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/**
 * What lifts the glass off the wallpaper, as iOS's liquid glass does: a wide, faint ambient
 * shadow under the pane, and a glint along the rim where it faces the light (top left, and its
 * reflection at the bottom right). The glint is drawn by the lens ([GlassShader]); the depth
 * ring still draws the border on top. Glass surfaces only (folders, the search bar, widget
 * cards), never icons.
 */
object GlassLift {
    /** The shadow's blur and drop, in dp, and its darkness (0..1). */
    const val SHADOW_BLUR_DP = 12f
    const val SHADOW_DROP_DP = 3f
    const val SHADOW_ALPHA = 0.20f

    /** The rim glint's strength (0..1). */
    const val GLINT = 0.675f // 0.75 of the first pass: on the phone it read too strong

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var blurFor = -1f

    /** The shadow under [clip] (the pane's outline), drawn before the pane covers its middle. */
    fun shadow(canvas: Canvas, clip: Path, density: Float) {
        val blur = SHADOW_BLUR_DP * density
        if (blur != blurFor) {
            blurFor = blur
            paint.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }
        paint.color = (SHADOW_ALPHA * 255).toInt() shl 24
        val save = canvas.save()
        canvas.translate(0f, SHADOW_DROP_DP * density)
        canvas.drawPath(clip, paint)
        canvas.restoreToCount(save)
    }
}
