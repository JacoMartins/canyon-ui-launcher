package io.github.jacomartins.canyonui.ui.home

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * Home surface: pages, page indicator, dock and the first-run hint, stacked from the top inset
 * to the bottom inset. Laid out by hand so nothing moves when the insets or page count change.
 */
@SuppressLint("ViewConstructor") // Created in code only; never inflated from XML.
class HomeScreenLayout(context: Context, columns: Int, rows: Int, dockSlots: Int) : ViewGroup(context) {

    private val d = resources.displayMetrics.density

    val workspace = Workspace(context)
    val indicator = PageIndicatorView(context)
    val searchBar = HomeSearchBar(context)
    val hotseat = CellLayout(context, dockSlots, 1)
    val hint = TextView(context)

    private val dockBackground = GradientDrawable().apply { cornerRadius = 28 * d }

    private var insetTop = 0
    private var insetBottom = 0
    private var insetLeft = 0
    private var insetRight = 0

    private val dockHeight = (96 * d).toInt()
    // Sizes measured on One UI 9 (1080 px wide at 2.8125 px per dp).
    private val dockMarginH = (10 * d).toInt()
    private val dockMarginBottom = 0
    private val dotsHeight = (24 * d).toInt()
    private val barHeight = (49.5f * d).toInt()
    private val barArea = (61 * d).toInt()
    private val barMarginH = (27.5f * d).toInt()
    private val widgetMarginH = ((14.4f + io.github.jacomartins.canyonui.ui.widget.WidgetFrame.INSET_DP) * d).toInt()
    private val indicatorHeight get() = if (searchBarMode) barArea else dotsHeight

    /**
     * The full-width bar's place (its left edge, height, and bottom's distance from home's
     * bottom), also when the compact button stands there: the search field grows to it.
     */
    var fullBarLeft = 0
        private set
    var fullBarHeight = 0
        private set
    var fullBarBottom = 0
        private set

    /** The search bar takes the page dots' place (a setting); the dots are then not shown. */
    var searchBarMode = false
        set(value) {
            if (field == value) return
            field = value
            applySearchViews()
            indicator.alpha = if (editing) 0f else restDotsAlpha
            requestLayout()
        }

    /** A search widget chosen to stand in the bar's place (null: Canyon's own bar). */
    var searchWidget: android.view.View? = null
        set(value) {
            if (field === value) return
            field?.let { removeView(it) }
            field = value
            if (value != null) {
                (value.parent as? ViewGroup)?.removeView(value)
                addView(value, indexOfChild(searchBar))
            }
            applySearchViews()
            requestLayout()
        }

    /** What stands in the dots' place now (Canyon's bar or the chosen widget). */
    val searchView: android.view.View get() = searchWidget ?: searchBar

    /**
     * The Apps screen's (or search's) own field stands in for the bar while the screen opens
     * from home: the bar is hidden meanwhile (by visibility, so no fade of home's can show it).
     */
    var searchHeld = false
        set(value) {
            if (field == value) return
            field = value
            applySearchViews()
        }

    private fun applySearchViews() {
        // With the bar on, the dots are not shown at all (hidden, not only see-through: a fade
        // of home's must not bring them back).
        indicator.visibility = if (searchBarMode) INVISIBLE else VISIBLE
        searchBar.visibility = when {
            !searchBarMode || searchWidget != null -> GONE
            searchHeld -> INVISIBLE
            else -> VISIBLE
        }
        searchWidget?.visibility = if (searchBarMode) VISIBLE else GONE
        searchView.alpha = if (editing) 0f else 1f
    }

    /** Edit mode hides both (the edit bar names the page). */
    var editing = false

    /** The page dots' opacity when nothing is moving. */
    val restDotsAlpha get() = if (searchBarMode) 0f else 1f

    /** Matches the dock's inset so page columns line up with dock icons, as on One UI. */
    private val pagePaddingH = (14.4f * d).toInt()
    // One UI 9 starts the grid nearer the status bar.
    private val pagePaddingTop = (12.8f * d).toInt()
    private val pagePaddingBottom = (4 * d).toInt()

    var showDockBackground = false

    /** Long-press on an empty part of a page. */
    var onEmptyLongPress: (() -> Unit)? = null

    /** Tap on an empty part of a page (closes edit mode). */
    var onEmptyTap: (() -> Unit)? = null

    /** Tap on the plus page at the end in edit mode. */
    var onAddPage: (() -> Unit)? = null

    private var addPageShown = false

    /** Edit mode: the last page is the "add a page" plus page. */
    fun setAddPage(show: Boolean) {
        addPageShown = show
        applyAddPage()
    }

    private fun applyAddPage() {
        val last = workspace.childCount - 1
        for (i in 0..last) workspace.pageAt(i)?.addPagePlaceholder = addPageShown && i == last
    }

    private var backdropColor = 0x26FFFFFF
    private var hintColor = 0x40FFFFFF
    private var backdrops = false

    /** Edit mode's full-screen background (the Transparency effect behind clear pages). */
    val editBackdrop = EditBackdropView(context)

    /** Edit mode: every page shows its outline, over the faded-in edit background. */
    fun setPageBackdrops(show: Boolean) {
        backdrops = show
        editBackdrop.show(show)
        for (i in 0 until workspace.childCount) workspace.pageAt(i)?.showBackdrop = show
    }

    fun setEditColors(backdrop: Int, hint: Int) {
        backdropColor = backdrop
        hintColor = hint
        editBackdrop.tintColor = backdrop
        for (i in 0 until workspace.childCount) workspace.pageAt(i)?.setColors(hint, backdrop)
        hotseat.setColors(hint, backdrop)
    }

    var gridColumns = columns
        private set
    var gridRows = rows
        private set

    init {
        clipChildren = false
        // One UI shows the dock without a backing surface; the drawable stays for later styles.
        dockBackground.setColor(0)
        hotseat.background = dockBackground
        hotseat.setPadding((4 * d).toInt(), 0, (4 * d).toInt(), 0)
        hint.apply {
            gravity = Gravity.CENTER
            textSize = 13f
            setPadding((16 * d).toInt(), (8 * d).toInt(), (16 * d).toInt(), (8 * d).toInt())
            background = GradientDrawable().apply { cornerRadius = 20 * d }
            alpha = 0f
            visibility = GONE
        }
        addView(editBackdrop)
        addView(workspace)
        addView(indicator)
        searchBar.visibility = GONE
        addView(searchBar)
        addView(hotseat)
        addView(hint)

        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            if (bars.top != insetTop || bars.bottom != insetBottom || bars.left != insetLeft || bars.right != insetRight) {
                insetTop = bars.top; insetBottom = bars.bottom; insetLeft = bars.left; insetRight = bars.right
                requestLayout()
            }
            insets
        }
    }

    /** Creates [CellLayout] pages until the workspace has [count]; removes extras. */
    fun setPageCount(count: Int) {
        while (workspace.childCount < count) {
            workspace.addView(CellLayout(context, gridColumns, gridRows).apply {
                setPadding(pagePaddingH, pagePaddingTop, pagePaddingH, pagePaddingBottom)
                // Icons consume their own long-press; this only fires on empty cells.
                setOnLongClickListener { v ->
                    v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                    onEmptyLongPress?.invoke()
                    onEmptyLongPress != null
                }
                setOnClickListener { v -> if ((v as CellLayout).addPagePlaceholder) onAddPage?.invoke() else onEmptyTap?.invoke() }
                setColors(hintColor, backdropColor)
                showBackdrop = backdrops
            })
        }
        while (workspace.childCount > count) workspace.removeViewAt(workspace.childCount - 1)
        indicator.pageCount = count
        applyAddPage()
    }

    fun setGrid(columns: Int, rows: Int, dockSlots: Int) {
        gridColumns = columns
        gridRows = rows
        for (i in 0 until workspace.childCount) workspace.pageAt(i)?.setGridSize(columns, rows)
        hotseat.setGridSize(dockSlots, 1)
    }

    /** Colours that depend on the wallpaper: light or dark labels, dock and hint surfaces. */
    fun setSurfaceColors(dockColor: Int, hintBackground: Int, hintText: Int, indicatorColor: Int) {
        dockBackground.setColor(if (showDockBackground) dockColor else 0)
        (hint.background as GradientDrawable).setColor(hintBackground)
        hint.setTextColor(hintText)
        indicator.color = indicatorColor
        // A light label colour means a dark wallpaper behind.
        searchBar.setColors(indicatorColor, (indicatorColor and 0xFF) > 0x80)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        val contentW = w - insetLeft - insetRight
        val dockTop = h - insetBottom - dockMarginBottom - dockHeight
        val indicatorTop = dockTop - indicatorHeight
        val workspaceH = (indicatorTop - insetTop).coerceAtLeast(0)
        editBackdrop.measure(exactly(w), exactly(h))
        workspace.measure(exactly(contentW), exactly(workspaceH))
        indicator.measure(exactly(contentW), exactly(dotsHeight))
        // The button: as wide as its content (never wider than the bar), centred below.
        if (searchBar.compact) {
            searchBar.measure(exactly(minOf(searchBar.compactWidth(), contentW - 2 * barMarginH)), exactly(searchBar.compactHeight()))
        } else {
            searchBar.measure(exactly(contentW - 2 * barMarginH), exactly(barHeight))
        }
        // A widget gets the width of a full-width widget on the pages, and the whole area's height.
        searchWidget?.measure(exactly(contentW - 2 * widgetMarginH), exactly(barArea))
        hotseat.measure(exactly(contentW - 2 * dockMarginH), exactly(dockHeight))
        hint.measure(MeasureSpec.makeMeasureSpec(contentW - 2 * dockMarginH, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val w = r - l
        val h = b - t
        val dockTop = h - insetBottom - dockMarginBottom - dockHeight
        val indicatorTop = dockTop - indicatorHeight
        editBackdrop.layout(0, 0, w, h)
        workspace.layout(insetLeft, insetTop, insetLeft + workspace.measuredWidth, insetTop + workspace.measuredHeight)
        // The dots in the middle of their area (the bar's, when it is on).
        val dotsTop = indicatorTop + (dockTop - indicatorTop - dotsHeight) / 2
        indicator.layout(insetLeft, dotsTop, insetLeft + indicator.measuredWidth, dotsTop + dotsHeight)
        val sbH = searchBar.measuredHeight
        val barTop = indicatorTop + (dockTop - indicatorTop - sbH) / 2
        val barLeft = if (searchBar.compact) insetLeft + (w - insetLeft - insetRight - searchBar.measuredWidth) / 2 else insetLeft + barMarginH
        searchBar.layout(barLeft, barTop, barLeft + searchBar.measuredWidth, barTop + sbH)
        // Where the full-width bar would be: the search field grows from the button to it.
        fullBarLeft = insetLeft + barMarginH
        fullBarHeight = barHeight
        fullBarBottom = h - (indicatorTop + (dockTop - indicatorTop - barHeight) / 2 + barHeight)
        searchWidget?.let { v ->
            v.layout(insetLeft + widgetMarginH, indicatorTop, insetLeft + widgetMarginH + v.measuredWidth, indicatorTop + v.measuredHeight)
        }
        val dockLeft = insetLeft + dockMarginH
        hotseat.layout(dockLeft, dockTop, dockLeft + hotseat.measuredWidth, dockTop + dockHeight)
        // Centred in the page area, which is empty on first run (default apps sit in the last row).
        val hintLeft = (w - hint.measuredWidth) / 2
        val hintTop = insetTop + (workspace.measuredHeight - hint.measuredHeight) / 2
        hint.layout(hintLeft, hintTop, hintLeft + hint.measuredWidth, hintTop + hint.measuredHeight)
    }

    private fun exactly(size: Int) = MeasureSpec.makeMeasureSpec(size.coerceAtLeast(0), MeasureSpec.EXACTLY)
}
