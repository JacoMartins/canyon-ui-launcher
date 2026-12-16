package io.github.jacomartins.canyonui.ui.overlay

import android.graphics.Rect
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.EnterExitState
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.util.lerp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import io.github.jacomartins.canyonui.ui.design.ColorPicker
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import io.github.jacomartins.canyonui.ui.design.screenFrost
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.sp
import io.github.jacomartins.canyonui.R
import io.github.jacomartins.canyonui.data.AppEntry
import io.github.jacomartins.canyonui.data.FolderEntry
import io.github.jacomartins.canyonui.ui.design.IconPillButton
import io.github.jacomartins.canyonui.ui.design.backdrop
import io.github.jacomartins.canyonui.ui.design.BackdropSource
import io.github.jacomartins.canyonui.ui.design.LocalBackdropHaze
import dev.chrisbanes.haze.HazeState
import io.github.jacomartins.canyonui.ui.design.backdropColor
import io.github.jacomartins.canyonui.ui.design.PrimaryButton
import io.github.jacomartins.canyonui.ui.design.SecondaryButton
import io.github.jacomartins.canyonui.ui.design.MenuLayer
import io.github.jacomartins.canyonui.ui.design.Spacing
import io.github.jacomartins.canyonui.ui.design.oneDepthBorder
import io.github.jacomartins.canyonui.ui.home.AppIconView
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Folder colours offered in the folder popup (0 = theme default). */
val FolderColors = listOf(0, 0xA65B8DEF.toInt(), 0xA63FB27F.toInt(), 0xA6F2B63D.toInt(), 0xA6F0805A.toInt(), 0xA6E86A8F.toInt(), 0xA69B7BE8.toInt())

private val PanelShape = RoundedCornerShape(32.dp)

@Composable
fun HomeOverlay(state: OverlayState, actions: OverlayActions) {
    val haze = remember { HazeState() }
    androidx.compose.runtime.CompositionLocalProvider(LocalBackdropHaze provides haze) {
    Box(Modifier.fillMaxSize()) {
        // Frosted and glass: the wallpaper copy the panels' Haze effects sample, or, behind an
        // open folder, a copy of the home screen (wallpaper, icons and widgets) so they show
        // through the panel. It is dropped once the folder has faded out.
        BackdropSource(haze, content = state.folderBackdrop)
        androidx.compose.runtime.LaunchedEffect(state.folder == null) {
            if (state.folder == null) {
                kotlinx.coroutines.delay(CLOSE_MS.toLong())
                state.folderBackdrop = null
            }
        }
        val chrome = state.editMode && state.folder == null && state.picker == null && !state.dragging
        AnimatedVisibility(
            visible = chrome,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier.align(Alignment.TopCenter),
        ) { EditTopBar(state, actions) }
        AnimatedVisibility(
            visible = chrome,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            EditBottomBar(actions)
        }

        state.picker?.let { WidgetPicker(it, actions) }
        // Folder: the dim fades in and out, and the panel grows out of the folder's tile on the
        // home screen (and shrinks back into it). No size animation of the container: that
        // revealed the dim from a corner.
        AnimatedContent(
            targetState = state.folder,
            contentKey = { it?.id },
            transitionSpec = { EnterTransition.None togetherWith ExitTransition.None using null },
            label = "folder",
        ) { f ->
            if (f != null) {
                val open by transition.animateFloat(
                    transitionSpec = { tween(if (targetState == EnterExitState.Visible) OPEN_MS else CLOSE_MS, easing = FastOutSlowInEasing) },
                    label = "folderOpen",
                ) { if (it == EnterExitState.Visible) 1f else 0f }
                FolderPopup(f, state, actions, open = { open })
            }
        }
        // Above an open folder: the app being edited may be inside it.
        state.editApp?.let { EditAppSheet(it, actions) }
        AnimatedContent(
            targetState = state.menu,
            transitionSpec = { fadeIn(tween(MENU_MS)) togetherWith fadeOut(tween(MENU_MS)) using null },
            label = "menu",
        ) { m ->
            if (m != null) {
                // Zooms out of the pressed item, and back into it.
                val open by transition.animateFloat(
                    transitionSpec = { tween(MENU_MS, easing = FastOutSlowInEasing) },
                    label = "menuOpen",
                ) { if (it == EnterExitState.Visible) 1f else 0f }
                MenuLayer(m.anchor, m.entries, { state.menu = null }, progress = { open })
            }
        }
        state.confirmDeletePage?.let { DeletePageDialog(it, state, actions) }
        if (state.confirmCategorize) CategorizeDialog(state, actions)
        SnackHost(state, Modifier.align(Alignment.BottomCenter))
    }
    }
}

// ------------------------------------------------------------------------------- edit mode

/**
 * Just above the focused page in edit mode: make it the home page (left; a filled house when it
 * already is) and delete it (right). Only the two buttons are drawn and take touches; the row
 * between them is empty space. Hidden on the plus page at the end.
 */
@Composable
private fun EditTopBar(state: OverlayState, actions: OverlayActions) {
    val page = state.currentPage
    if (page >= state.pageCount) return
    val isHome = page == HOME_PAGE
    val density = LocalDensity.current
    val minTop = WindowInsets.statusBars.getTop(density)
    val gap = with(density) { Spacing.sm.roundToPx() }
    Row(
        Modifier
            .fillMaxWidth(state.editScale)
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                // Bottom edge a little above the page; never under the status bar.
                val y = (state.editPageTop - p.height - gap).coerceAtLeast(minTop + gap)
                layout(p.width, y + p.height) { p.place(0, y) }
            },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageIconButton(
            icon = if (isHome) R.drawable.ph_house_fill else R.drawable.ph_house,
            label = stringResource(if (isHome) R.string.home_page else R.string.make_home_page),
            enabled = !isHome,
        ) { actions.makeHomePage(page) }
        // Category mode: file the loose apps on the pages after the home page. Styled like
        // the two page buttons beside it.
        if (state.categoryMode) {
            // A step smaller than the other buttons' 16sp (asked for): it sits between the two
            // round page buttons and read too large there.
            io.github.jacomartins.canyonui.ui.design.PillButton({ state.confirmCategorize = true }, kind = io.github.jacomartins.canyonui.ui.design.ButtonKind.Secondary) {
                Text(stringResource(R.string.categorize_apps), style = io.github.jacomartins.canyonui.ui.design.ButtonText.copy(fontSize = 14.sp), maxLines = 1)
                Icon(painterResource(R.drawable.ph_stack), contentDescription = null, modifier = Modifier.size(16.dp))
            }
        }
        PageIconButton(R.drawable.ph_trash, stringResource(R.string.delete_page), enabled = !isHome && state.pageCount > 1) {
            state.confirmDeletePage = page
        }
    }
}

/** A round secondary button, icon only. */
@Composable
private fun PageIconButton(@DrawableRes icon: Int, label: String, enabled: Boolean, onClick: () -> Unit) =
    IconPillButton(icon, label, onClick, enabled = enabled)

@Composable
private fun EditBottomBar(actions: OverlayActions) {
    Surface(
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = Spacing.lg)
            .shadow(Spacing.sm, PanelShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.375f))
            .oneDepthBorder(cornerRadius = 32.dp)
            .backdrop(PanelShape),
        shape = PanelShape,
        color = backdropColor(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f)),
    ) {
        Row(Modifier.padding(Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            ToolButton(R.drawable.ph_wallpaper, stringResource(R.string.wallpaper), actions::chooseWallpaper)
            ToolButton(R.drawable.ph_widgets, stringResource(R.string.widgets), actions::openWidgets)
            ToolButton(R.drawable.ph_settings, stringResource(R.string.settings), actions::openSettings)
        }
    }
}

@Composable
private fun ToolButton(@DrawableRes icon: Int, label: String, onClick: () -> Unit) {
    Column(
        Modifier
            .widthIn(min = 72.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Spacing.sm, vertical = Spacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xsSm),
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(48.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}

// ------------------------------------------------------------------------------- long-press menu



// ------------------------------------------------------------------------------- folder popup

private class Coords {
    var value: LayoutCoordinates? = null

    fun bounds(): Rect? {
        val c = value?.takeIf { it.isAttached } ?: return null
        val b = c.boundsInWindow()
        return Rect(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt())
    }
}

/** An open folder is always three columns by four rows of apps, page after page. */
internal const val FOLDER_COLUMNS = 3
internal const val FOLDER_ROWS = 4
internal const val FOLDER_PER_PAGE = FOLDER_COLUMNS * FOLDER_ROWS

/** Space under an open folder's panel, above the navigation bar. */
private val FOLDER_BOTTOM = 40.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderPopup(folder: FolderEntry, state: OverlayState, actions: OverlayActions, open: () -> Float) {
    var title by remember(folder.id) { mutableStateOf(folder.title) }
    var showColors by remember(folder.id) { mutableStateOf(false) }
    var showPicker by remember(folder.id) { mutableStateOf(false) }
    val pickerLabel = stringResource(R.string.folder_custom_color)
    fun close() {
        if (title.trim() != folder.title) actions.renameFolder(folder, title)
        actions.closeFolder()
    }
    val frostBlur = io.github.jacomartins.canyonui.ui.design.WallpaperBackdrop.active.collectAsState().value
    // Behind the panel the home screen is frosted in the frosted mode (a blur of the home
    // screen's copy taken as the folder opened); then dimmed.
    Box(Modifier.fillMaxSize()) {
    // Frosted only: in the glass mode home stays clear behind the folder (dimmed).
    if (frostBlur?.mode == io.github.jacomartins.canyonui.data.RenderMode.FROSTED) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = open() }.screenFrost(FOLDER_FROST_BLUR))
    }
    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val t = open()
                drawRect(Color.Black.copy(alpha = FOLDER_DIM * t))
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() }
            .windowInsetsPadding(WindowInsets.ime)
            // Low on the screen, within a thumb's reach (as One UI 9 does), above the gesture bar.
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = FOLDER_BOTTOM),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // The name and colour choice float above the panel, over the dimmed home screen; the
        // panel holds only the apps.
        Column(Modifier.padding(horizontal = Spacing.md).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.padding(horizontal = Spacing.lg).graphicsLayer { alpha = open() }, verticalAlignment = Alignment.CenterVertically) {
                val nameLabel = stringResource(R.string.folder_name)
                BasicTextField(
                    value = title,
                    onValueChange = { title = it.take(40) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.headlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, color = Color.White, textAlign = TextAlign.Center, shadow = TitleShadow),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (title.trim() != folder.title) actions.renameFolder(folder, title) }),
                    modifier = Modifier.weight(1f).semantics { contentDescription = nameLabel },
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.Center) {
                            if (title.isEmpty()) Text(stringResource(R.string.folder_default_title), style = MaterialTheme.typography.headlineMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium, shadow = TitleShadow), color = Color.White.copy(alpha = 0.7f))
                            inner()
                        }
                    },
                )
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { showColors = !showColors },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ph_palette), contentDescription = stringResource(R.string.folder_color), tint = Color.White)
                }
            }
            AnimatedVisibility(visible = showColors) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.padding(top = Spacing.smMd), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        for (c in FolderColors) {
                            val selected = folder.color == c
                            Box(
                                Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (c == 0) MaterialTheme.colorScheme.surfaceVariant else Color(c))
                                    .border(if (selected) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                    .clickable(role = Role.RadioButton) { actions.setFolderColor(folder, c) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) Icon(painterResource(R.drawable.ph_check), contentDescription = null, modifier = Modifier.size(16.dp), tint = if (c == 0) MaterialTheme.colorScheme.onSurfaceVariant else Color.White)
                            }
                        }
                        // Any colour, with transparency.
                        val custom = folder.color != 0 && folder.color !in FolderColors
                        Box(
                            Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Brush.sweepGradient(RainbowColors))
                                .border(if (custom || showPicker) 2.dp else 0.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.folder_custom_color)) { showPicker = !showPicker }
                                .semantics { contentDescription = pickerLabel },
                        )
                    }
                    // Any colour, in a sheet of its own (the folder keeps its room).
                    if (showPicker) {
                        io.github.jacomartins.canyonui.ui.design.SheetDialog(
                            onDismissRequest = { showPicker = false },
                            title = { Text(pickerLabel) },
                            text = {
                                ColorPicker(
                                    initial = folder.color,
                                    labels = listOf(
                                        stringResource(R.string.color_hue), stringResource(R.string.color_saturation),
                                        stringResource(R.string.color_brightness), stringResource(R.string.color_opacity),
                                    ),
                                    onCommit = { actions.setFolderColor(folder, it) },
                                    modifier = Modifier.padding(top = Spacing.sm),
                                )
                            },
                            confirmButton = { io.github.jacomartins.canyonui.ui.design.PrimaryButton(stringResource(R.string.done), { showPicker = false }) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(Spacing.md))

            val iconSize = state.homeIconDp.dp
            val rowHeight = Spacing.smMd * 2 + iconSize + AppIconView.LABEL_GAP_DP.dp +
                with(LocalDensity.current) { (AppIconView.LABEL_SP + 3).sp.toDp() }
            // Where the panel ends up (window px), measured outside its own transform.
            var bounds by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
            Surface(
                modifier = Modifier
                    .onGloballyPositioned { c -> bounds = c.boundsInWindow() }
                    // As One UI's: the folder grows into the panel, in proportion, from the tile's
                    // top-left (its first three rows lie over the tile's three), the apps it
                    // shows staying where they are inside it.
                    .graphicsLayer {
                        val t = open()
                        val from = state.folderFrom
                        if (from == null || bounds.isEmpty) {
                            alpha = t
                            return@graphicsLayer
                        }
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                        val s = lerp(from.width / bounds.width, 1f, t)
                        scaleX = s
                        scaleY = s
                        translationX = (from.left - bounds.left) * (1f - t)
                        translationY = (from.top - bounds.top) * (1f - t)
                        alpha = (t * 6f).coerceIn(0f, 1f)
                    }
                    // Square cells: each column is as wide as a row is tall.
                    .width(rowHeight * FOLDER_COLUMNS + Spacing.sm * 2)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { } // keep taps inside
                    .oneDepthBorder(cornerRadius = 32.dp)
                    .backdrop(PanelShape),
                shape = PanelShape,
                // The folder's colour (its own, else the one from settings), as the tile shows
                // it, opacity included (asked for: the panel matched no colour choice). With
                // none, the theme's: more see-through than the other panels, so the apps float
                // over the glass or blur.
                color = (folder.color.takeIf { it != 0 } ?: state.folderColorDefault.takeIf { it != 0 })
                    ?.let { Color(it) }
                    ?: backdropColor(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = FOLDER_PANEL_ALPHA)),
            ) {
                Column(
                    Modifier.padding(vertical = Spacing.md),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val pages = (folder.apps.size + FOLDER_PER_PAGE - 1) / FOLDER_PER_PAGE
                    val pager = rememberPagerState { pages.coerceAtLeast(1) }
                    // Always four rows of three square cells (even with fewer apps), with icons at
                    // the home screen's size, so every folder opens at the same size.
                    val rowsPerPage = FOLDER_PER_PAGE / FOLDER_COLUMNS
                    HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth()) { page ->
                        val apps = folder.apps.drop(page * FOLDER_PER_PAGE).take(FOLDER_PER_PAGE)
                        Column(
                            Modifier
                                .padding(horizontal = Spacing.sm)
                                .height(rowHeight * rowsPerPage)
                                // Where a dragged app lands when it is dropped back in the folder.
                                .onGloballyPositioned { c ->
                                    if (page == pager.currentPage) {
                                        val b = c.boundsInWindow()
                                        state.folderGrid.set(b.left, b.top, b.right, b.bottom)
                                        state.folderPage = page
                                    }
                                },
                            verticalArrangement = Arrangement.Top,
                        ) {
                            for ((r, row) in apps.chunked(FOLDER_COLUMNS).withIndex()) {
                                // The rows past the tile's three are drawn behind the others: their
                                // apps come out from behind the stack and the row above.
                                val behind = page == 0 && r >= TILE_ROWS
                                Row(Modifier.fillMaxWidth().height(rowHeight).zIndex(if (behind) -1f else 0f)) {
                                    for ((c, app) in row.withIndex()) {
                                        // The app being dragged leaves a gap where it was.
                                        val m = Modifier.weight(1f).graphicsLayer { alpha = if (state.folderDragId == app.id) 0f else 1f }
                                        // The apps behind the tile's last cell join the stack there (fanned a
                                        // little behind its top app, a bigger stack), and it sends them all
                                        // out at once to their places. The others are already where they are.
                                        val i = r * FOLDER_COLUMNS + c
                                        val cellPx = with(LocalDensity.current) { rowHeight.toPx() }
                                        val fanPx = with(LocalDensity.current) { STACK_FAN.toPx() }
                                        val entry = if (page != 0 || folder.apps.size <= STACK_CELL + 1 || i <= STACK_CELL) {
                                            null
                                        } else {
                                            val depth = i - STACK_CELL
                                            StackOut(
                                                androidx.compose.ui.geometry.Offset(
                                                    (STACK_CELL % FOLDER_COLUMNS - c) * cellPx + depth * fanPx,
                                                    (STACK_CELL / FOLDER_COLUMNS - r) * cellPx + depth * fanPx,
                                                ),
                                                delay = 0f,
                                            )
                                        }
                                        FolderApp(app, folder, actions, iconSize, m, entry, open)
                                    }
                                    repeat(FOLDER_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                    if (pages > 1) {
                        // Like the home screen's: filled circles, the page in view opaque, the
                        // others faint, following the swipe.
                        Row(Modifier.padding(top = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            repeat(pages) { i ->
                                Icon(
                                    painterResource(R.drawable.ph_circle_fill),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .size(9.dp)
                                        .graphicsLayer {
                                            val pos = pager.currentPage + pager.currentPageOffsetFraction
                                            val t = (1f - kotlin.math.abs(pos - i)).coerceIn(0f, 1f)
                                            alpha = 0.35f + 0.65f * t
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}

private val RainbowColors = listOf(
    Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF00FFFF),
    Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000),
)

/** Keeps white text readable over a light wallpaper behind the dimmed backdrop. */
private val TitleShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 8f)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderApp(
    app: AppEntry,
    folder: FolderEntry,
    actions: OverlayActions,
    iconSize: androidx.compose.ui.unit.Dp,
    modifier: Modifier,
    entry: StackOut? = null,
    open: () -> Float = { 1f },
) {
    val coords = remember { Coords() }
    val haptics = LocalHapticFeedback.current
    Column(
        modifier
            // In the stack behind its top app at first; slides out of it to its place. The
            // whole cell moves (its icon is not clipped by the cell's own rounded shape on the way).
            .graphicsLayer {
                val e = entry ?: return@graphicsLayer
                val k = ((open() - e.delay) / (1f - e.delay)).coerceIn(0f, 1f)
                val eased = k * k * (3f - 2f * k)
                translationX = e.from.x * (1f - eased)
                translationY = e.from.y * (1f - eased)
            }
            .onPlaced { coords.value = it }
            .clip(RoundedCornerShape(20.dp))
            .combinedClickable(
                role = Role.Button,
                onClick = { actions.launchFromFolder(app, coords.bounds()) },
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    coords.bounds()?.let { actions.armDragFromFolder(app, folder, it) }
                },
            )
            .padding(vertical = Spacing.smMd),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            app.app.image, contentDescription = null,
            modifier = Modifier.size(iconSize),
        )
        Spacer(Modifier.height(AppIconView.LABEL_GAP_DP.dp))
        Text(
            app.app.label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = AppIconView.LABEL_SP.sp, lineHeight = (AppIconView.LABEL_SP + 3).sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            // The names come in last, once the icons are nearly in place.
            modifier = Modifier.padding(horizontal = Spacing.xs).graphicsLayer { alpha = ((open() - 0.6f) / 0.4f).coerceIn(0f, 1f) },
        )
    }
}

/** The tile's last preview cell, where the apps past it are stacked (0-based). */
private const val STACK_CELL = 8

/** The rows a folder tile shows. */
private const val TILE_ROWS = 3

/** An app hidden in the tile's stack: slides out of it, from [from] (px from its place), after [delay] of the opening. */
private class StackOut(val from: androidx.compose.ui.geometry.Offset, val delay: Float)

/** How far each app behind the stack's top one peeks out (down and to the end). */
private val STACK_FAN = 3.dp

// ------------------------------------------------------------------------------- snackbar

@Composable
private fun SnackHost(state: OverlayState, modifier: Modifier) {
    val snack = state.snack
    LaunchedEffect(snack?.id) {
        if (snack != null) {
            delay(SNACK_MS)
            if (state.snack === snack) state.snack = null
        }
    }
    AnimatedVisibility(
        visible = snack != null,
        enter = fadeIn() + scaleIn(initialScale = 0.92f),
        exit = fadeOut() + scaleOut(targetScale = 0.92f),
        modifier = modifier,
    ) {
        val s = snack ?: return@AnimatedVisibility
        // Swiped sideways far enough, the message goes away early.
        var dx by remember(s.id) { mutableFloatStateOf(0f) }
        val dismissPx = with(LocalDensity.current) { 96.dp.toPx() }
        Surface(
            modifier = Modifier
                .graphicsLayer {
                    translationX = dx
                    alpha = (1f - kotlin.math.abs(dx) / (dismissPx * 1.5f)).coerceIn(0f, 1f)
                }
                .pointerInput(s.id) {
                    detectHorizontalDragGestures(
                        onDragEnd = { if (kotlin.math.abs(dx) > dismissPx) state.snack = null else dx = 0f },
                        onDragCancel = { dx = 0f },
                    ) { change, amount -> change.consume(); dx += amount }
                }
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 128.dp, start = Spacing.md, end = Spacing.md)
                .shadow(Spacing.sm, PanelShape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.375f))
                .oneDepthBorder(cornerRadius = 32.dp)
                .backdrop(PanelShape),
            shape = PanelShape,
            // The mode's own surface (not the inverted one), like every other panel.
            color = backdropColor(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.97f)),
        ) {
            Row(Modifier.padding(start = Spacing.mdLg, end = Spacing.xs, top = Spacing.xs, bottom = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Text(s.message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(end = Spacing.md))
                val undo = s.onUndo
                if (undo != null) PrimaryButton(stringResource(R.string.undo), { state.snack = null; undo() })
                IconPillButton(R.drawable.ph_close, stringResource(R.string.dismiss), { state.snack = null }, Modifier.padding(start = Spacing.xs), size = 40.dp)
            }
        }
    }
}

/** Asks before the loose apps are filed into category folders. */
@Composable
private fun CategorizeDialog(state: OverlayState, actions: OverlayActions) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { state.confirmCategorize = false },
        title = { Text(stringResource(R.string.categorize_title)) },
        text = { Text(stringResource(R.string.categorize_message)) },
        confirmButton = {
            PrimaryButton(stringResource(R.string.categorize_apps), {
                state.confirmCategorize = false
                actions.categorizeApps()
            })
        },
        dismissButton = { SecondaryButton(stringResource(R.string.cancel), { state.confirmCategorize = false }) },
        shape = RoundedCornerShape(28.dp),
    )
}

/** Asks before a page is deleted (with everything on it). */
@Composable
private fun DeletePageDialog(page: Int, state: OverlayState, actions: OverlayActions) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { state.confirmDeletePage = null },
        title = { Text(stringResource(R.string.delete_page_title)) },
        text = { Text(stringResource(R.string.delete_page_message)) },
        confirmButton = {
            PrimaryButton(stringResource(R.string.delete), {
                state.confirmDeletePage = null
                actions.deletePage(page)
            })
        },
        dismissButton = { SecondaryButton(stringResource(R.string.cancel), { state.confirmDeletePage = null }) },
        shape = RoundedCornerShape(28.dp),
    )
}

private const val SNACK_MS = 5000L

/** The open folder's panel colour (before the Transparency effect thins it further). */
private const val FOLDER_PANEL_ALPHA = 0.72f

/** How dark the home screen gets behind an open folder. */
private const val FOLDER_DIM = 0.45f

/** How much home is blurred behind an open folder in the frosted mode. */
private val FOLDER_FROST_BLUR = 28.dp
private const val OPEN_MS = 320
private const val CLOSE_MS = 260
private const val MENU_MS = 220

/** The first page is the home page (the house in the page indicator); it cannot be deleted. */
private const val HOME_PAGE = 0
