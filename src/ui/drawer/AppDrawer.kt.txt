package io.github.jacomartins.canyonui.ui.drawer

import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.draw.drawBehind
import android.graphics.Rect
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.jacomartins.canyonui.ui.home.AppIconView
import io.github.jacomartins.canyonui.R
import io.github.jacomartins.canyonui.ui.design.MenuEntry
import io.github.jacomartins.canyonui.ui.design.BackdropSource
import io.github.jacomartins.canyonui.ui.design.LocalBackdropHaze
import io.github.jacomartins.canyonui.ui.design.backdrop
import io.github.jacomartins.canyonui.ui.design.backdropColor
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.runtime.CompositionLocalProvider
import io.github.jacomartins.canyonui.data.AppInfo
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import io.github.jacomartins.canyonui.ui.design.PrimaryButton
import io.github.jacomartins.canyonui.ui.design.SecondaryButton
import io.github.jacomartins.canyonui.ui.design.Spacing
import io.github.jacomartins.canyonui.ui.design.oneDepthBorder
import io.github.jacomartins.canyonui.ui.design.oneDepthTopBorder
import io.github.jacomartins.canyonui.ui.home.DragLayer
import kotlin.math.roundToInt
import io.github.jacomartins.canyonui.ui.design.homeBarSurface
import androidx.compose.ui.layout.positionInRoot

/** What the drawer asks the activity to do. */
interface DrawerActions {
    fun launch(app: AppInfo, bounds: Rect?)
    fun appInfo(app: AppInfo, bounds: Rect?)
    fun uninstall(app: AppInfo)
    fun editApp(app: AppInfo)

    /** Shows the shared long-press menu next to [anchor] (window coordinates). */
    fun showMenu(anchor: Rect, entries: List<MenuEntry>)
    fun addToHome(app: AppInfo)
    fun openSettings()

    /** Long-press in the drawer: moving the finger then drags the app onto the home screen. */
    fun armDrag(app: AppInfo, bounds: Rect?)

    /** Null when no speech recognizer is installed (the mic button is then hidden). */
    val voiceSearch: (() -> Unit)?

    /** Opens the music search app set in settings (the button shows only when one is). */
    fun musicSearch()

    // Canyon search's other results.
    fun openShortcut(shortcut: io.github.jacomartins.canyonui.search.ShortcutResult, bounds: Rect?)
    /** Opens another app's screen (settings page, contact, web search...); says so if none can. */
    fun openIntent(intent: android.content.Intent, bounds: Rect?)
    fun requestContacts()
    fun requestCalendar()
    fun copyText(text: String)

    /** Calls [number] straight away once allowed (asks the first time; the dialer if refused). */
    fun placeCall(number: String)
}

private const val COLUMNS = 4

/**
 * The Apps screen's colour over what is behind it, by the Transparency setting: fairly solid
 * when translucent, a light tint over glass, and a medium one over the frosted blur.
 */
@Composable
private fun drawerTint(): Color {
    val blur by io.github.jacomartins.canyonui.ui.design.WallpaperBackdrop.active.collectAsState()
    val dark = io.github.jacomartins.canyonui.ui.design.isDarkSurface()
    val alpha = when (blur?.mode) {
        io.github.jacomartins.canyonui.data.RenderMode.GLASS -> if (dark) 0.32f else 0.2f
        io.github.jacomartins.canyonui.data.RenderMode.FROSTED -> if (dark) 0.62f else 0.5f
        else -> 0.9f
    }
    return MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = alpha)
}
private val SearchPillHeight = 56.dp

/** The search field's place above the bottom (or the keyboard). */
private val PillRest = 12.dp

/** How far open the Apps screen is when the field leaves home's bar for its own place. */
private const val TRAVEL_DOWN_FROM = 0.55f

/** The field's growth from home's compact Search button to the full bar, once the screen is open. */
private const val GROW_MS = 280

/** The part of the growth in which the button's contents fade out; the full field's fade in after. */
private const val GROW_FADE_OUT = 0.35f

/** Where in the growth the full field's contents start to fade in. */
private const val GROW_FADE_IN = 0.55f

/** How grown the field is before its mic and music buttons start to fade in. */
private const val ICONS_FROM = 0.8f

/** How long Go waits for the results of the text just typed. */
private const val GO_WAIT_MS = 1000L

/** The Apps screen's top corners while it slides (square when fully open). */
private val DRAWER_CORNER = 28.dp

/** The corner radius for the screen slid down by [offsetY]: full near the bottom, 0 at the top. */
private fun drawerCorner(offsetY: Float, height: Float, cornerPx: Float): Float =
    (offsetY / height.coerceAtLeast(1f) * 6f).coerceIn(0f, 1f) * cornerPx

/** The header row (options button) at the top of the Apps screen. */
private val TopBarHeight = 56.dp

@Composable
fun AppDrawer(model: DrawerModel, touch: DragLayer.DrawerTouchState, actions: DrawerActions) {
    val results by model.results.collectAsState()
    var showHidden by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()
    val goScope = androidx.compose.runtime.rememberCoroutineScope()

    // The parent closes the drawer on a downward drag only when the grid is at its top.
    LaunchedEffect(Unit) {
        snapshotFlow { gridState.canScrollBackward }.collect { touch.contentAtTop = !it }
    }
    // A new query starts at the top. The list keeps its first visible row in place when rows
    // are inserted above it, so results that arrive a moment after the apps (actions, contacts,
    // shortcuts, the calculator, all placed above or among them) ended up above the screen. The
    // request to start at the top is now made after the new rows are in the list (this runs
    // once their composition is applied) and taken at the list's next layout.
    val extrasNow by model.search.extras.collectAsState()
    LaunchedEffect(model.query, results, extrasNow) {
        if (model.query.isNotBlank()) gridState.requestScrollToItem(0)
    }
    LaunchedEffect(model.query.isBlank()) { gridState.requestScrollToItem(0) }
    // Each opening starts at the top, and so does the keyboard coming up over an empty search
    // (its space below the list must not leave the first rows above the screen).
    LaunchedEffect(model.scrollTopRequests) { if (model.scrollTopRequests > 0) gridState.requestScrollToItem(0) }
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val imeUp = WindowInsets.isImeVisible
    LaunchedEffect(imeUp) { if (imeUp && model.query.isBlank()) gridState.requestScrollToItem(0) }

    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.ime)
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    val listBottomInsets = WindowInsets.navigationBars.union(WindowInsets.imeAnimationTarget)

    val haze = remember { HazeState() }
    val cornerPx = with(LocalDensity.current) { DRAWER_CORNER.toPx() }
    CompositionLocalProvider(LocalBackdropHaze provides haze) {
    // The search field sits outside the screen's clipped sheet: opening from home's search bar
    // it holds over that bar, above the sheet's top edge while the sheet slides up.
    Box(Modifier.fillMaxSize()) {
    Box(
        Modifier
            .fillMaxSize()
            // Rounded top corners while the screen slides; square once it is all the way up.
            // Read in the layer only, so the slide redraws without recomposing.
            .graphicsLayer {
                val r = drawerCorner(model.offsetY, size.height, cornerPx)
                shape = androidx.compose.foundation.shape.RoundedCornerShape(topStart = r, topEnd = r)
                clip = r > 0.5f
            }
            // The interface border on the top edge and corners while they are rounded.
            .oneDepthTopBorder(DRAWER_CORNER) { h -> drawerCorner(model.offsetY, h, cornerPx) },
    ) {
        // Behind the apps, by the Transparency setting: a see-through colour, or the blurred
        // wallpaper (frosted) or glass under a lighter tint, kept still against the wallpaper
        // while the screen slides (offsetY, read while drawing). Glass is the folders' lens
        // shader over glass's own light blur (light enough for every frame of the slide, unlike
        // Haze's glass over the whole screen); frosted, and phones without the shader, draw the
        // whole-screen copy. The search field keeps its own live glass.
        BackdropSource(haze) { model.offsetY }
        val blur by io.github.jacomartins.canyonui.ui.design.WallpaperBackdrop.active.collectAsState()
        val blurImage = remember(blur) { blur?.screen?.asImageBitmap() }
        val hostView = androidx.compose.ui.platform.LocalView.current
        val glassPath = remember { android.graphics.Path() }
        val glassLoc = remember { IntArray(2) }
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    // The system's live blur is behind the whole window: nothing to draw here.
                    if (model.liveBlur) return@drawBehind
                    // An animated wallpaper's live frame redraws this.
                    io.github.jacomartins.canyonui.ui.design.WallpaperBackdrop.frame.intValue
                    val b = blur ?: return@drawBehind
                    val img = blurImage ?: return@drawBehind
                    if (b.mode == io.github.jacomartins.canyonui.data.RenderMode.GLASS && android.os.Build.VERSION.SDK_INT >= 33) {
                        // Where the screen is now (it slides by translation), and its top corners.
                        hostView.getLocationOnScreen(glassLoc)
                        val r = drawerCorner(model.offsetY, size.height, cornerPx)
                        glassPath.rewind()
                        glassPath.addRoundRect(
                            0f, 0f, size.width, size.height,
                            floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f), android.graphics.Path.Direction.CW,
                        )
                        val drew = io.github.jacomartins.canyonui.ui.design.GlassShader.draw(
                            drawContext.canvas.nativeCanvas, hostView, glassPath, r,
                            b.bitmap, b.screenW, b.screenH, glassLoc, 1f,
                        )
                        if (drew) return@drawBehind
                    }
                    drawImage(
                        img,
                        dstOffset = IntOffset(0, -model.offsetY.roundToInt()),
                        dstSize = IntSize(b.screenW, b.screenH),
                        filterQuality = FilterQuality.Low,
                    )
                }
                .background(drawerTint()),
        )
        // The apps scroll under the header (it floats over them) instead of being cut off at it;
        // the letter dots stay between the header and the search field.
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + TopBarHeight
        // The apps are a Haze source too, so the glass search field bends the icons under it.
        Box(Modifier.fillMaxSize().hazeSource(haze, zIndex = 1f)) {
            // The room the keyboard will take, not where it is in its slide: following the slide
            // rebuilt this whole screen and laid the list out again on every frame of it.
            // Room under the list for the search field.
            val restBar = model.bar
            val bottom = listBottomInsets.asPaddingValues().calculateBottomPadding() +
                (if (restBar != null) with(LocalDensity.current) { restBar.height.toDp() } else SearchPillHeight) + 24.dp
            val searching = model.query.isNotBlank()
            val extras = extrasNow
            val askContacts by model.search.askContacts.collectAsState()
            val recents by model.search.recents.collectAsState()
            when {
                // Canyon search with nothing typed: suggested apps and recent searches.
                model.searchOnly && !searching -> AppGrid(
                    model.suggestions, gridState, top, bottom, actions, model,
                    header = { searchStart(model.suggestions.isNotEmpty()) },
                    footer = { searchRecents(recents, model) },
                )
                // Apps first, then every other kind of result (the calculator above them).
                searching -> AppGrid(
                    results, gridState, top, bottom, actions, model,
                    header = { searchTop(extras, model, actions, nothing = results.isEmpty() && extras.isEmpty) },
                    footer = { searchBottom(extras, askContacts, model, actions) },
                )
                else -> {
                    AppGrid(results, gridState, top, bottom, actions, model)
                    // The letter dots, for the full list.
                    if (!model.moving) {
                        AlphabetScrubber(results, gridState, touch, Modifier.align(Alignment.CenterEnd).padding(top = top, bottom = bottom))
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars)) {
            TopBar(onShowHidden = { showHidden = true }, onSettings = actions::openSettings, showMenu = actions::showMenu)
        }
    }
        SearchPill(
            model = model,
            voiceSearch = actions.voiceSearch,
            musicSearch = actions::musicSearch,
            onGo = { goScope.launch { openTop(model, actions) } },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(bottomInsets)
                .padding(bottom = PillRest),
        )
    }

    }

    if (showHidden) {
        HiddenAppsDialog(model, onDismiss = { showHidden = false })
    }
}

/** The keyboard's Go key: the first app, else what the query is (a number, a link), else the first other result, else the web. */
private suspend fun openTop(model: DrawerModel, actions: DrawerActions) {
    val q = model.query.trim()
    if (q.isEmpty()) return
    // The results for exactly this text (Go can come before they are worked out).
    val extras = kotlinx.coroutines.withTimeoutOrNull(GO_WAIT_MS) { model.search.extras.first { it.query == q } }
        ?: model.search.extras.value
    if (model.query.trim() != q) return
    model.rememberQuery()
    val app = model.results.value.firstOrNull()
    val current = extras.query == q
    when {
        current && extras.goFirst && extras.top.isNotEmpty() -> extras.top.first().let { model.search.record(it.key, it.person); runAction(it, null, actions) }
        app != null -> actions.launch(app, null)
        current && extras.top.isNotEmpty() -> extras.top.first().let { model.search.record(it.key, it.person); runAction(it, null, actions) }
        extras.direct.isNotEmpty() -> actions.openIntent(extras.direct.first().intent(), null)
        extras.shortcuts.isNotEmpty() -> actions.openShortcut(extras.shortcuts.first(), null)
        extras.contacts.isNotEmpty() -> actions.openIntent(android.content.Intent(android.content.Intent.ACTION_VIEW, extras.contacts.first().uri), null)
        else -> actions.openIntent(io.github.jacomartins.canyonui.search.HandOff(io.github.jacomartins.canyonui.search.HandOff.Kind.WEB, model.query.trim()).intent(), null)
    }
}

@Composable
private fun TopBar(onShowHidden: () -> Unit, onSettings: () -> Unit, showMenu: (Rect, List<MenuEntry>) -> Unit) {
    val coords = remember { Coords() }
    val hidden = stringResource(R.string.hidden_apps)
    val settings = stringResource(R.string.home_settings)
    Row(
        Modifier.fillMaxWidth().height(TopBarHeight).padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = {
                coords.bounds()?.let {
                    showMenu(it, listOf(MenuEntry(R.drawable.ph_eye, hidden, onShowHidden), MenuEntry(R.drawable.ph_settings, settings, onSettings)))
                }
            },
            modifier = Modifier.onPlaced { coords.value = it },
        ) {
            Icon(painterResource(R.drawable.ph_more), contentDescription = stringResource(R.string.drawer_options), tint = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/**
 * Floating search field at the bottom. Compact and centred while browsing; widens to full width
 * when focused or holding a query. Sits above the keyboard.
 */
@Composable
private fun SearchPill(
    model: DrawerModel,
    voiceSearch: (() -> Unit)?,
    musicSearch: () -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val expanded = focused || model.query.isNotEmpty()
    val widthFraction by animateFloatAsState(if (expanded) 1f else 0.66f, label = "searchWidth")
    val focus = remember { FocusRequester() }
    val searchLabel = stringResource(R.string.search)
    // Only "Search", focused or not.
    val placeholder = searchLabel
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    LaunchedEffect(model.focusRequests) {
        if (model.focusRequests > 0) {
            focus.requestFocus()
            keyboard?.show()
        }
    }

    val blurOn = io.github.jacomartins.canyonui.ui.design.WallpaperBackdrop.active.collectAsState().value != null
    // Home's compact Search button: the field keeps the button's size while the screen slides
    // up, then grows to the full bar once it is open (growing during the slide felt rushed);
    // its contents fade a little as it grows, and the mic and music fade in once it is wide.
    val grows = model.bar?.grows == true
    val screenOpen by remember { androidx.compose.runtime.derivedStateOf { model.progress >= 0.97f } }
    val growAnim by animateFloatAsState(
        if (grows && screenOpen) 1f else 0f,
        androidx.compose.animation.core.tween(GROW_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "fieldGrow",
    )
    val grow = if (grows) growAnim else 1f
    // Out with the button's look, in with the field's: the contents are hidden while the shape grows,
    // so the squeezed "Se…" of the small button never shows stretched.
    val contentAlpha = when {
        !grows || grow >= 1f -> 1f
        grow < GROW_FADE_OUT -> 1f - grow / GROW_FADE_OUT
        grow < GROW_FADE_IN -> 0f
        else -> (grow - GROW_FADE_IN) / (1f - GROW_FADE_IN)
    }
    val homeBar = model.bar?.let { b ->
        if (!b.grows) b else {
            fun mix(a: Int, z: Int) = (a + (z - a) * grow).roundToInt()
            DrawerModel.Bar(mix(b.bottom, b.fullBottom), mix(b.side, b.fullSide), mix(b.height, b.fullHeight))
        }
    }
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val navInsets = WindowInsets.navigationBars
    val darkTheme = io.github.jacomartins.canyonui.ui.design.isDarkSurface()
    val pillFill = io.github.jacomartins.canyonui.ui.design.searchBarFill(ownField = homeBar == null)
    val pillContent = io.github.jacomartins.canyonui.ui.design.searchBarContent()
    // The text as home's bar draws it (16sp medium, centred by the font itself, no extra
    // letter spacing), so the bar and this field look the same.
    val barText = io.github.jacomartins.canyonui.ui.design.searchBarText()
    val gradColors = io.github.jacomartins.canyonui.ui.design.SearchIconGradient.colors(darkTheme).map { Color(it) }
    // Opening from home with its search bar: over home's bar while the screen slides (against
    // the slide), then up with the keyboard, or down to its place here. A function of the
    // screen's state, so both the layer and the bar's lens (which must follow it) can ask.
    fun androidx.compose.ui.unit.Density.travel(): Float {
        val bar = homeBar
        if (bar == null || !model.barTravel) return 0f
        val ime = imeInsets.getBottom(this).toFloat()
        val nav = navInsets.getBottom(this).toFloat()
        val rest = PillRest.toPx()
        val laidOut = maxOf(nav, ime) + rest // where the layout puts it (its bottom's height)
        val target = if (model.keyboardTravel) {
            maxOf(bar.bottom.toFloat(), laidOut)
        } else {
            val k = ((model.progress - TRAVEL_DOWN_FROM) / (1f - TRAVEL_DOWN_FROM)).coerceIn(0f, 1f)
            val m = k * k * (3f - 2f * k)
            maxOf(bar.bottom + (nav + rest - bar.bottom) * m, ime + rest)
        }
        return laidOut - target - model.offsetY
    }
    // The field's place in the screen before its travel (for the bar's lens).
    val basePos = remember { arrayOf(androidx.compose.ui.geometry.Offset.Zero) }
    // Home's bar wears this look.
    androidx.compose.runtime.SideEffect { model.onPillStyle?.invoke(pillFill.toArgb(), pillContent.toArgb(), darkTheme) }
    Surface(
        modifier = modifier
            .then(
                if (homeBar != null) {
                    // Home's search bar's exact size.
                    with(density) { Modifier.padding(horizontal = homeBar.side.toDp()).fillMaxWidth().height(homeBar.height.toDp()) }
                } else {
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth(widthFraction).height(SearchPillHeight)
                },
            )
            .onGloballyPositioned { basePos[0] = it.positionInRoot() }
            .graphicsLayer { translationY = travel() }
            .then(
                if (homeBar != null) {
                    // Standing for home's bar: drawn by the bar's own code (its lens with lift,
                    // fill, frost and ring), so nothing changes look as the screen opens.
                    Modifier.homeBarSurface(pillFill, darkTheme, { basePos[0] }, { travel() })
                } else {
                    Modifier
                        // No shadow under a see-through (blurred) field: it showed through and darkened it.
                        .then(
                            if (blurOn) Modifier
                            else Modifier.shadow(Spacing.sm, CircleShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.375f)),
                        )
                        .oneDepthBorder()
                        // Glass or frosted (by the Transparency setting) over the apps and the wallpaper.
                        .backdrop(CircleShape, withContent = true)
                },
            ),
        shape = CircleShape,
        // Its own field: the bar's tint with an effect behind it, the theme's solid field
        // without one. Standing for home's bar, its background is drawn above instead.
        color = if (homeBar != null) Color.Transparent else pillFill,
        onClick = { focus.requestFocus() },
    ) {
        Row(
            Modifier
                .graphicsLayer { alpha = contentAlpha }
                .drawBehind {
                    if (homeBar == null && blurOn && !darkTheme) drawRect(Color(io.github.jacomartins.canyonui.ui.design.Frost.HAZE))
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A bigger search icon in the light blue to teal gradient (deeper in dark mode).
            // Bold here (asked for, the one exception to the regular icons).
            Icon(
                painterResource(R.drawable.ph_search_bold), contentDescription = null, tint = Color.White,
                modifier = Modifier
                    .padding(start = 18.dp, end = 12.dp)
                    .size(24.dp)
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            androidx.compose.ui.graphics.Brush.linearGradient(gradColors),
                            blendMode = androidx.compose.ui.graphics.BlendMode.SrcIn,
                        )
                    },
            )
            BasicTextField(
                value = model.query,
                onValueChange = { model.query = it },
                singleLine = true,
                interactionSource = interaction,
                textStyle = barText.copy(color = io.github.jacomartins.canyonui.ui.design.searchBarInk()),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focus)
                    .semantics { contentDescription = searchLabel },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (model.query.isEmpty()) {
                            Text(placeholder, style = barText, color = pillContent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        inner()
                    }
                },
            )
            when {
                model.query.isNotEmpty() -> IconButton(onClick = { model.query = "" }, modifier = Modifier.padding(end = 8.dp)) {
                    Icon(painterResource(R.drawable.ph_close), contentDescription = stringResource(R.string.clear_search), tint = pillContent, modifier = Modifier.size(20.dp))
                }
                // While the field is still narrow (growing from the button) the buttons wait,
                // then fade in, so the text is never squeezed.
                (voiceSearch != null || model.music) && grow > ICONS_FROM -> Row(
                    Modifier.padding(end = 4.dp).graphicsLayer { alpha = ((grow - ICONS_FROM) / (1f - ICONS_FROM)).coerceIn(0f, 1f) },
                ) {
                    val iconTint = Color(io.github.jacomartins.canyonui.ui.design.searchBarMic(pillContent.toArgb(), darkTheme))
                    if (model.music) {
                        IconButton(onClick = musicSearch) {
                            Icon(painterResource(R.drawable.ph_waveform), contentDescription = stringResource(R.string.music_search), tint = iconTint, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (voiceSearch != null) {
                        IconButton(onClick = voiceSearch) {
                            Icon(painterResource(R.drawable.ph_mic_fill), contentDescription = stringResource(R.string.voice_search), tint = iconTint, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                else -> Spacer(Modifier.width(20.dp))
            }
        }
    }
}

/** Holds an item's layout coordinates without causing recomposition when they change. */
private class Coords {
    var value: LayoutCoordinates? = null

    fun bounds(): Rect? {
        val c = value?.takeIf { it.isAttached } ?: return null
        val b = c.boundsInWindow()
        return Rect(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt())
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppGrid(
    apps: List<AppInfo>,
    state: LazyGridState,
    top: androidx.compose.ui.unit.Dp,
    bottom: androidx.compose.ui.unit.Dp,
    actions: DrawerActions,
    model: DrawerModel,
    header: LazyGridScope.() -> Unit = {},
    footer: LazyGridScope.() -> Unit = {},
) {
    val optionsLabel = stringResource(R.string.action_options)
    val haptics = LocalHapticFeedback.current
    val addHome = stringResource(R.string.menu_add_to_home)
    val info = stringResource(R.string.menu_app_info)
    val editLabel = stringResource(R.string.menu_edit_app)
    val hide = stringResource(R.string.menu_hide)
    val uninstall = stringResource(R.string.menu_uninstall)
    fun appMenu(app: AppInfo, bounds: Rect) = buildList {
        add(MenuEntry(R.drawable.ph_plus, addHome) { actions.addToHome(app) })
        add(MenuEntry(R.drawable.ph_info, info) { actions.appInfo(app, bounds) })
        add(MenuEntry(R.drawable.ph_edit, editLabel) { actions.editApp(app) })
        add(MenuEntry(R.drawable.ph_hide, hide) { model.setHidden(app, true) })
        if (!app.isSystem) add(MenuEntry(R.drawable.ph_trash, uninstall) { actions.uninstall(app) })
    }
    // Same rule as the home screen: a share of the column width, capped.
    val size by model.iconSize.collectAsState()
    val windowWidthDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value }
    val iconDp = minOf((windowWidthDp - 16f) / COLUMNS * size.cellFraction, size.maxDp.toFloat()).dp
    val labelStyle = MaterialTheme.typography.bodySmall.copy(fontSize = AppIconView.LABEL_SP.sp, lineHeight = (AppIconView.LABEL_SP + 2).sp)
    // Read only inside the draw phase of clock icons, so a tick repaints them without recomposing.
    val clockTick = model.clockTicks.collectAsState()
    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        state = state,
        // Room at the end for the letter dots.
        contentPadding = PaddingValues(start = 8.dp, end = 24.dp, top = top + 8.dp, bottom = bottom),
        modifier = Modifier.fillMaxSize(),
    ) {
        header()
        items(apps, key = { it.key.toString() }, contentType = { 0 }) { app ->
            val coords = remember { Coords() }
            Box {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .onPlaced { coords.value = it }
                        .clip(RoundedCornerShape(20.dp))
                        .combinedClickable(
                            role = Role.Button,
                            onLongClickLabel = optionsLabel,
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                coords.bounds()?.let { b -> actions.showMenu(b, appMenu(app, b)) }
                                actions.armDrag(app, coords.bounds())
                            },
                            onClick = {
                                model.rememberQuery()
                                actions.launch(app, coords.bounds())
                            },
                        )
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        app.image,
                        contentDescription = null,
                        modifier = Modifier
                            .size(iconDp)
                            // A clock's bitmap is redrawn in place each minute; reading the tick
                            // here repaints just this icon.
                            .then(if (app.isClock) Modifier.drawWithContent { clockTick.value; drawContent() } else Modifier),
                    )
                    Spacer(Modifier.height(AppIconView.LABEL_GAP_DP.dp))
                    Text(
                        app.label,
                        style = labelStyle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
        footer()
    }
}

@Composable
fun HiddenAppsDialog(model: DrawerModel, onDismiss: () -> Unit) {
    val hidden by model.hidden.collectAsState()
    io.github.jacomartins.canyonui.ui.design.SheetDialog(
        onDismissRequest = onDismiss,
        confirmButton = { PrimaryButton(stringResource(R.string.done), onDismiss) },
        title = { Text(stringResource(R.string.hidden_apps)) },
        text = {
            if (hidden.isEmpty()) {
                Text(stringResource(R.string.hidden_apps_empty))
            } else {
                LazyColumn {
                    items(hidden, key = { it.key.toString() }) { app ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Image(app.image, contentDescription = null, modifier = Modifier.size(36.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            SecondaryButton(stringResource(R.string.show), onClick = { model.setHidden(app, false) }, icon = R.drawable.ph_eye)
                        }
                    }
                }
            }
        },
    )
}
