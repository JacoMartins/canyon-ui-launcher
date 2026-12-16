package io.github.jacomartins.canyonui.ui.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp

/*
 * The search bars' one look (home's bar, the Apps screen's and search's field, the widget
 * picker's search): a black field (a light one in light mode), the bold search icon,
 * "Search"-style text.
 */

/** The least opacity of a search field that is not home's bar ([searchBarFill]). */
private const val OWN_FIELD_OPACITY = 0.92f

/** How much darker than the theme's highest container the bar is in light mode. */
private const val DARKEN_LIGHT = 0.12f

/**
 * The "Search bar opacity" setting: how much of the bar's colour covers what is behind it, as
 * the final opacity (the frosted or glass effect does not thin it further). Set from settings.
 */
object SearchBarLook {
    const val DEFAULT_OPACITY = 0.35f
    val opacity = kotlinx.coroutines.flow.MutableStateFlow(DEFAULT_OPACITY)
}

/**
 * The search bars' fill: black in dark mode (see-through, like folders, with no frost of its
 * own), a light field in light mode; both at the "Search bar opacity" setting.
 */
@Composable
fun searchBarFill(ownField: Boolean = false): Color {
    // The Apps screen's or search's own field (home's bar off, or a widget in its place) sits
    // over lists that scroll under it: it stays nearly solid whatever the setting, or the rows
    // show through its text.
    val set = SearchBarLook.opacity.collectAsState().value
    val opacity = if (ownField) maxOf(set, OWN_FIELD_OPACITY) else set
    return if (isDarkSurface()) Color.Black.copy(alpha = opacity)
    else lerp(MaterialTheme.colorScheme.surfaceContainerHighest, Color.Black, DARKEN_LIGHT).copy(alpha = opacity)
}

/** The placeholder, the mic and clear icons on the bars. */
@Composable
fun searchBarContent(): Color = if (isDarkSurface()) Color(0xFFBDBDC2) else MaterialTheme.colorScheme.onSurfaceVariant

/** How much nearer white the microphone is than the placeholder (asked lighter). */
const val MIC_LIGHTEN = 0.45f

/**
 * The microphone's (and music button's) colour on the bars: the placeholder's, lighter on the
 * dark bar; the placeholder's own on the light one (lighter, it faded into a light wallpaper).
 */
fun searchBarMic(content: Int, dark: Boolean): Int =
    if (dark) androidx.core.graphics.ColorUtils.blendARGB(content, 0xFFFFFFFF.toInt(), MIC_LIGHTEN) else content

/** Typed text on the bars. */
@Composable
fun searchBarInk(): Color = if (isDarkSurface()) Color(0xFFF2F2F4) else MaterialTheme.colorScheme.onSurface

/** The widget picker's field keeps this much of the bars' opacity. */
const val HOME_BAR_OPACITY = 0.875f

/** Home's bar's height. */
val SearchBarHeight = 49.5.dp

/** The text in the bars: 16sp medium, centred by the font itself, no extra letter spacing. */
@Composable
fun searchBarText(): TextStyle = MaterialTheme.typography.titleMedium.copy(
    lineHeight = TextUnit.Unspecified,
    letterSpacing = TextUnit.Unspecified,
    lineHeightStyle = null,
)

/**
 * Home's search bar's own background on a Compose surface: the search screen's field while it
 * stands for home's bar is drawn by the same code as the bar (the wallpaper lens with its lift,
 * the fill, the frost in light mode, the depth ring), so nothing changes look as the screen
 * opens. [fill] is the bar's colour; [dark] the dark theme (no frost, the dark ring); [travel]
 * the field's current vertical offset (its graphicsLayer travel), as it moves every frame and
 * the lens must follow it on screen. Put it after the layer, with the layout position measured
 * before it ([basePosition]).
 */
fun Modifier.homeBarSurface(
    fill: Color,
    dark: Boolean,
    basePosition: () -> androidx.compose.ui.geometry.Offset,
    travel: androidx.compose.ui.unit.Density.() -> Float,
): Modifier = composed {
    val view = androidx.compose.ui.platform.LocalView.current
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val ring = androidx.compose.runtime.remember(density) { DepthRingPainter(density) }
    val path = androidx.compose.runtime.remember { android.graphics.Path() }
    val rect = androidx.compose.runtime.remember { android.graphics.RectF() }
    val loc = androidx.compose.runtime.remember { IntArray(2) }
    val fillPaint = androidx.compose.runtime.remember { android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG) }
    val hazePaint = androidx.compose.runtime.remember {
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Frost.HAZE }
    }
    drawBehind {
        WallpaperBackdrop.frame.intValue // An animated wallpaper's live frame redraws this.
        val nc = drawContext.canvas.nativeCanvas
        val r = size.height / 2f
        rect.set(0f, 0f, size.width, size.height)
        path.reset()
        path.addRoundRect(rect, r, r, android.graphics.Path.Direction.CW)
        // Where the field is on screen now: the screen's (the Apps screen moves as it opens),
        // its place in it, and its travel.
        view.getLocationOnScreen(loc)
        val base = basePosition()
        val x = (loc[0] + base.x).roundToInt()
        val y = (loc[1] + base.y + travel()).roundToInt()
        WallpaperBackdrop.drawAt(nc, view, path, r, x, y, 1f, lift = true)
        fillPaint.color = fill.toArgb()
        nc.drawRoundRect(rect, r, r, fillPaint)
        if (!dark) nc.drawRoundRect(rect, r, r, hazePaint)
        ring.draw(nc, rect, r, dark)
    }
}
