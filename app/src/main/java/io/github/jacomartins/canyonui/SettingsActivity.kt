package io.github.jacomartins.canyonui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.core.graphics.drawable.toDrawable
import androidx.compose.foundation.layout.size
import io.github.jacomartins.canyonui.data.IconShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.foundation.Canvas
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.Slider
import kotlin.math.roundToInt
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import io.github.jacomartins.canyonui.ui.design.Spacing
import io.github.jacomartins.canyonui.ui.design.isDarkSurface
import io.github.jacomartins.canyonui.ui.design.SectionHeader
import io.github.jacomartins.canyonui.ui.design.SettingsSection
import io.github.jacomartins.canyonui.ui.design.settingsPageColor
import androidx.lifecycle.lifecycleScope
import io.github.jacomartins.canyonui.data.AppInfo
import io.github.jacomartins.canyonui.data.IconSize
import io.github.jacomartins.canyonui.data.HomeRepository
import io.github.jacomartins.canyonui.data.LauncherSettings
import io.github.jacomartins.canyonui.data.LayoutMode
import io.github.jacomartins.canyonui.data.SettingsStore
import io.github.jacomartins.canyonui.ui.drawer.DrawerModel
import io.github.jacomartins.canyonui.ui.drawer.HiddenAppsDialog
import io.github.jacomartins.canyonui.ui.design.ChoiceButton
import io.github.jacomartins.canyonui.ui.design.PrimaryButton
import io.github.jacomartins.canyonui.ui.design.SecondaryButton
import io.github.jacomartins.canyonui.gesture.LauncherAccessibilityService
import io.github.jacomartins.canyonui.ui.design.WallpaperBackdrop
import io.github.jacomartins.canyonui.data.RenderMode
import io.github.jacomartins.canyonui.ui.settings.IconPackPicker
import io.github.jacomartins.canyonui.ui.settings.AppTargetPicker
import io.github.jacomartins.canyonui.ui.settings.SEARCH_ACTIONS
import io.github.jacomartins.canyonui.ui.settings.WALLPAPER_ACTIONS
import io.github.jacomartins.canyonui.ui.settings.targetLabel
import io.github.jacomartins.canyonui.ui.theme.HomeTheme
import io.github.jacomartins.canyonui.ui.design.ListGroup
import io.github.jacomartins.canyonui.ui.design.ListRow
import io.github.jacomartins.canyonui.ui.design.ListSwitchRow
import io.github.jacomartins.canyonui.ui.design.ListRadioRow
import io.github.jacomartins.canyonui.ui.design.ListContentRow
import io.github.jacomartins.canyonui.ui.design.Tiles
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.launch

/** Home screen settings. Grows in Stage 5; Stage 1.2 has layout mode, grid and hidden apps. */
class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val app = application as LauncherApp
        val hiddenModel = DrawerModel(this, app.apps, app.settings, lifecycleScope)
        setContent {
            val settings by app.settings.settings.collectAsState(initial = null)
            HomeTheme(phonePalette = settings?.phonePalette == true) {
                Surface(Modifier.fillMaxSize(), color = settingsPageColor()) {
                    val apps by app.apps.apps.collectAsState()
                    settings?.let { SettingsScreen(it, app.settings, hiddenModel, apps.orEmpty(), app.home) }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(s: LauncherSettings, store: SettingsStore, hiddenModel: DrawerModel, apps: List<AppInfo>, home: HomeRepository) {
    val scope = rememberCoroutineScope()
    var showHidden by remember { mutableStateOf(false) }
    var showPacks by remember { mutableStateOf(false) }
    var showSwipeUp by remember { mutableStateOf(false) }
    var showWallpaperApp by remember { mutableStateOf(false) }
    var showMusicApp by remember { mutableStateOf(false) }
    var showPlaylists by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    val context = LocalContext.current
    io.github.jacomartins.canyonui.ui.design.ScreenSwitch(showAbout, depth = { if (it) 1 else 0 }) { about ->
    if (about) AboutScreen(onBack = { showAbout = false }, onLicenses = { showLicenses = true }) else Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // Page title (h1): semibold, 24sp (smaller, asked for), lined up with the text inside
        // the containers.
        Text(
            stringResource(R.string.home_settings),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
            modifier = Modifier.padding(start = Spacing.mdLg, top = Spacing.lg, bottom = Spacing.md),
        )
        // Radio buttons and switches without Material's extra 48dp touch padding, so they line
        // up with the text; the whole row is the touch target.
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {

        val str = @Composable { id: Int -> stringResource(id) }
        ListGroup(title = str(R.string.layout_mode), footer = str(R.string.layout_separate_note)) {
            for (mode in LayoutMode.entries) {
                row {
                    val (title, summary) = when (mode) {
                        LayoutMode.HOME_AND_DRAWER -> R.string.layout_home_and_apps to R.string.layout_home_and_apps_summary
                        LayoutMode.HOME_ONLY -> R.string.layout_home_only to R.string.layout_home_only_summary
                    }
                    ListRadioRow(
                        stringResource(title),
                        if (mode == LayoutMode.HOME_AND_DRAWER) R.drawable.ph_squares_four else R.drawable.ph_house,
                        if (mode == LayoutMode.HOME_AND_DRAWER) Tiles.Blue else Tiles.Green,
                        selected = s.layoutMode == mode,
                        onSelect = { scope.launch { store.setLayoutMode(mode) } },
                        subtitle = stringResource(summary),
                    )
                }
            }
            if (s.layoutMode == LayoutMode.HOME_ONLY) {
                row {
                    ListSwitchRow(
                        stringResource(R.string.auto_categories), R.drawable.ph_stack, Tiles.Orange,
                        checked = s.autoCategories,
                        onChange = { on ->
                            scope.launch {
                                // Folders first, then the switch, so new apps never see a half-built layout.
                                if (on) {
                                    // The home page gets a Google search bar when there is room for one.
                                    if (home.organizeByCategory()) store.setPendingSearchWidget(true)
                                } else {
                                    home.unlockCategories()
                                }
                                store.setAutoCategories(on)
                            }
                        },
                        subtitle = stringResource(R.string.auto_categories_summary),
                    )
                }
                // The Apps screen is off in this mode, so its swipe is free for an app of choice.
                row {
                    ListRow(
                        stringResource(R.string.swipe_up), R.drawable.ph_navigation_arrow, Tiles.Purple,
                        subtitle = stringResource(R.string.swipe_up_summary),
                        value = s.swipeUpTarget?.let { targetLabel(context, it) } ?: stringResource(R.string.swipe_up_none),
                        onClick = { showSwipeUp = true },
                    )
                }
            }
        }

        // Tablets (and unfolded phones) get bigger grids; phones the sizes that fit them,
        // plus the current one if it was set on a bigger screen.
        val tablet = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp >= 600
        val maxColumns = if (tablet) SettingsStore.MAX_COLUMNS else maxOf(SettingsStore.PHONE_MAX_COLUMNS, s.columns)
        val minRows = if (tablet) SettingsStore.MIN_ROWS else minOf(SettingsStore.PHONE_MIN_ROWS, s.rows)
        val maxRows = if (tablet) SettingsStore.MAX_ROWS else maxOf(SettingsStore.PHONE_MAX_ROWS, s.rows)
        ListGroup(title = str(R.string.home_screen_section)) {
            row {
                ListContentRow {
                    Text(stringResource(R.string.grid_columns), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (c in SettingsStore.MIN_COLUMNS..maxColumns) {
                            ChoiceButton("$c", s.columns == c, { scope.launch { store.setGrid(s.layoutMode, c, s.rows) } }, Modifier.weight(1f))
                        }
                    }
                }
            }
            row {
                ListContentRow {
                    Text(stringResource(R.string.grid_rows), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (r in minRows..maxRows) {
                            ChoiceButton("$r", s.rows == r, { scope.launch { store.setGrid(s.layoutMode, s.columns, r) } }, Modifier.weight(1f))
                        }
                    }
                }
            }
            row {
                ListSwitchRow(
                    stringResource(R.string.home_search_bar), R.drawable.ph_search, Tiles.Blue,
                    checked = s.searchBar,
                    onChange = { scope.launch { store.setSearchBar(it) } },
                    subtitle = stringResource(R.string.home_search_bar_summary),
                )
            }
            if (s.searchBar) row {
                ListContentRow {
                    Text(stringResource(R.string.search_style), style = MaterialTheme.typography.bodyLarge)
                    androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceButton(stringResource(R.string.search_style_button), s.searchButton, { scope.launch { store.setSearchButton(true) } }, Modifier.weight(1f))
                        ChoiceButton(stringResource(R.string.search_style_bar), !s.searchButton, { scope.launch { store.setSearchButton(false) } }, Modifier.weight(1f))
                    }
                }
            }
            row {
                ListContentRow {
                    // Saved when the finger lifts; the bar follows live meanwhile.
                    var opacity by remember(s.searchBarOpacity) { mutableFloatStateOf(s.searchBarOpacity) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.search_bar_opacity), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        Text("${(opacity * 100).roundToInt()}%", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = opacity,
                        onValueChange = {
                            opacity = it
                            io.github.jacomartins.canyonui.ui.design.SearchBarLook.opacity.value = it
                        },
                        onValueChangeFinished = { scope.launch { store.setSearchBarOpacity(opacity) } },
                        valueRange = 0.1f..1f,
                    )
                    Text(stringResource(R.string.search_bar_opacity_summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            row {
                ListRow(
                    stringResource(R.string.music_search_app), R.drawable.ph_waveform, Tiles.Pink,
                    subtitle = stringResource(R.string.music_search_app_summary),
                    value = s.musicSearchTarget?.let { targetLabel(context, it) } ?: stringResource(R.string.music_search_none),
                    onClick = { showMusicApp = true },
                )
            }
            row {
                ListRow(
                    stringResource(R.string.saved_playlists), R.drawable.ph_play, Tiles.Green,
                    subtitle = stringResource(R.string.saved_playlists_summary),
                    onClick = { showPlaylists = true },
                )
            }
            row {
                ListRow(
                    stringResource(R.string.hidden_apps), R.drawable.ph_hide, Tiles.Grey,
                    subtitle = stringResource(R.string.hidden_apps_per_layout),
                    value = pluralHidden(s.hiddenApps.size),
                    onClick = { showHidden = true },
                )
            }
        }

        ListGroup(title = str(R.string.settings_icons)) {
            row {
                ListContentRow {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (size in IconSize.entries) {
                            val label = when (size) {
                                IconSize.SMALL -> R.string.icon_size_small
                                IconSize.MEDIUM -> R.string.icon_size_medium
                                IconSize.LARGE -> R.string.icon_size_large
                            }
                            ChoiceButton(stringResource(label), s.grid.iconSize == size, { scope.launch { store.setIconSize(s.layoutMode, size) } }, Modifier.weight(1f))
                        }
                    }
                }
            }
            row {
                ListRow(
                    stringResource(R.string.icon_pack), R.drawable.ph_package, Tiles.Pink,
                    value = s.iconPack?.let { pkg ->
                        runCatching { context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(pkg, 0)).toString() }
                            .getOrDefault(pkg)
                    } ?: stringResource(R.string.icon_pack_default),
                    onClick = { showPacks = true },
                )
            }
            row {
                ListContentRow {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (shape in IconShape.entries) {
                            ShapeChoice(shape, s.iconStyle.shape == shape, Modifier.weight(1f)) {
                                scope.launch { store.setIconShape(shape) }
                            }
                        }
                    }
                    Text(stringResource(R.string.icon_shape_summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (Build.VERSION.SDK_INT >= 33) {
                row {
                    ListSwitchRow(
                        stringResource(R.string.themed_icons), R.drawable.ph_paint_brush, Tiles.Purple,
                        checked = s.iconStyle.themed,
                        onChange = { scope.launch { store.setThemedIcons(it) } },
                        subtitle = stringResource(R.string.themed_icons_summary),
                    )
                }
            }
            if (s.iconPack != null) {
                row {
                    ListSwitchRow(
                        stringResource(R.string.pack_style), R.drawable.ph_squares_four, Tiles.Pink,
                        checked = s.iconStyle.packStyle,
                        onChange = { scope.launch { store.setPackStyle(it) } },
                        subtitle = stringResource(R.string.pack_style_summary),
                    )
                }
            }
            row {
                ListSwitchRow(
                    stringResource(R.string.show_home_labels), R.drawable.ph_house, Tiles.Green,
                    checked = s.grid.showHomeLabels,
                    onChange = { scope.launch { store.setShowHomeLabels(s.layoutMode, it) } },
                )
            }
            row {
                ListSwitchRow(
                    stringResource(R.string.show_dock_labels), R.drawable.ph_app_window, Tiles.Teal,
                    checked = s.grid.showDockLabels,
                    onChange = { scope.launch { store.setShowDockLabels(s.layoutMode, it) } },
                    subtitle = stringResource(R.string.labels_summary),
                )
            }
        }

        ListGroup(title = str(R.string.settings_look)) {
            row {
                ListSwitchRow(
                    stringResource(R.string.app_font), R.drawable.ph_text_aa, Tiles.Blue,
                    checked = s.appFont,
                    onChange = { scope.launch { store.setAppFont(it) } },
                    subtitle = stringResource(R.string.app_font_summary),
                )
            }
            row {
                ListSwitchRow(
                    stringResource(R.string.phone_palette), R.drawable.ph_palette, Tiles.Purple,
                    checked = s.phonePalette,
                    onChange = { scope.launch { store.setPhonePalette(it) } },
                    subtitle = stringResource(R.string.phone_palette_summary),
                )
            }
            row {
                ListRow(
                    stringResource(R.string.wallpaper_app), R.drawable.ph_wallpaper, Tiles.Teal,
                    subtitle = stringResource(R.string.wallpaper_app_summary),
                    value = s.wallpaperTarget?.let { targetLabel(context, it) } ?: stringResource(R.string.wallpaper_app_own),
                    onClick = { showWallpaperApp = true },
                )
            }
            row { FolderColorRow(s.folderColor, store, home) }
        }

        ListGroup(title = str(R.string.render_mode), footer = if (s.renderMode != RenderMode.TRANSLUCENT) str(R.string.effects_summary) else null) {
            for (m in RenderMode.entries) {
                row {
                    val (title, summary) = when (m) {
                        RenderMode.TRANSLUCENT -> R.string.render_translucent to R.string.render_translucent_summary
                        RenderMode.FROSTED -> R.string.render_frosted to R.string.render_frosted_summary
                        RenderMode.GLASS -> R.string.render_glass to R.string.render_glass_summary
                    }
                    val (icon, tile) = when (m) {
                        RenderMode.TRANSLUCENT -> R.drawable.ph_eye to Tiles.Grey
                        RenderMode.FROSTED -> R.drawable.ph_moon_stars to Tiles.Teal
                        RenderMode.GLASS -> R.drawable.ph_sun to Tiles.Blue
                    }
                    ListRadioRow(
                        stringResource(title), icon, tile,
                        selected = s.renderMode == m,
                        onSelect = { scope.launch { store.setRenderMode(m) } },
                        subtitle = stringResource(summary),
                    )
                }
            }
            if (s.renderMode != RenderMode.TRANSLUCENT) {
                row { ListContentRow { RenderModePhoto() } }
                row { LiveBlurRow(s.liveBlur) { scope.launch { store.setLiveBlur(it) } } }
                row {
                    ListSwitchRow(
                        stringResource(R.string.effects_widgets), R.drawable.ph_widgets, Tiles.Teal,
                        checked = s.widgetEffects,
                        onChange = { scope.launch { store.setWidgetEffects(it) } },
                    )
                }
                row {
                    ListSwitchRow(
                        stringResource(R.string.effects_drag), R.drawable.ph_stack, Tiles.Purple,
                        checked = s.dragEffects,
                        onChange = { scope.launch { store.setDragEffects(it) } },
                    )
                }
                row {
                    ListSwitchRow(
                        stringResource(R.string.effects_follow), R.drawable.ph_play, Tiles.Blue,
                        checked = s.effectsFollow,
                        onChange = { scope.launch { store.setEffectsFollow(it) } },
                        subtitle = stringResource(R.string.effects_follow_summary),
                    )
                }
            }
        }

        ListGroup(title = str(R.string.widgets)) {
            row {
                ListSwitchRow(
                    stringResource(R.string.big_builtin_widgets), R.drawable.ph_widgets, Tiles.Blue,
                    checked = s.bigSamsungWidgets,
                    onChange = { scope.launch { store.setBigSamsungWidgets(it) } },
                    subtitle = stringResource(R.string.big_builtin_widgets_summary),
                )
            }
            row {
                ListSwitchRow(
                    stringResource(R.string.resize_any_widget), R.drawable.ph_enlarge, Tiles.Orange,
                    checked = s.resizeAnyWidget,
                    onChange = { scope.launch { store.setResizeAnyWidget(it) } },
                    subtitle = stringResource(R.string.resize_any_widget_summary),
                )
            }
            row {
                ListSwitchRow(
                    stringResource(R.string.widget_border), R.drawable.ph_eye, Tiles.Grey,
                    checked = s.widgetBorder,
                    onChange = { scope.launch { store.setWidgetBorder(it) } },
                )
            }
            row {
                ListSwitchRow(
                    stringResource(R.string.full_cell_widget_sizes), R.drawable.ph_widget_settings, Tiles.Blue,
                    checked = s.fullCellWidgetSizes,
                    onChange = { scope.launch { store.setFullCellWidgetSizes(it) } },
                    subtitle = stringResource(R.string.full_cell_widget_sizes_summary),
                )
            }
        }

        ListGroup(title = str(R.string.settings_badges_gestures)) {
            row { ListContentRow { Text(stringResource(R.string.badges), style = MaterialTheme.typography.bodyLarge); BadgeSettings(s, store) } }
            row { ListContentRow { GestureSettings(s, store) } }
        }

        ListGroup(title = str(R.string.backup)) {
            row { ListContentRow { BackupSettings() } }
        }

        ListGroup {
            row {
                ListRow(
                    stringResource(R.string.about), R.drawable.ph_info, Tiles.Blue,
                    value = io.github.jacomartins.canyonui.BuildConfigInfo.versionName(context),
                    onClick = { showAbout = true },
                )
            }
        }
        }
    }
    }
    if (showLicenses) {
        val text = remember { context.assets.open("licenses/phosphor-icons.txt").bufferedReader().use { it.readText() } }
        val interLicense = remember { context.assets.open("licenses/inter.txt").bufferedReader().use { it.readText() } }
        io.github.jacomartins.canyonui.ui.design.SheetDialog(
            onDismissRequest = { showLicenses = false },
            confirmButton = { PrimaryButton(stringResource(R.string.done), { showLicenses = false }) },
            title = { Text(stringResource(R.string.licenses)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Phosphor Icons", style = MaterialTheme.typography.titleSmall)
                    Text(text, style = MaterialTheme.typography.bodySmall)
                    Text("Inter", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = Spacing.md))
                    Text(interLicense, style = MaterialTheme.typography.bodySmall)
                }
            },
        )
    }
    if (showHidden) HiddenAppsDialog(hiddenModel, onDismiss = { showHidden = false })
    if (showPlaylists) io.github.jacomartins.canyonui.ui.settings.PlaylistsDialog(onDismiss = { showPlaylists = false })
    if (showMusicApp) {
        AppTargetPicker(
            title = stringResource(R.string.music_search_app),
            noneLabel = stringResource(R.string.music_search_none),
            specialHeader = stringResource(R.string.music_search_apps),
            actions = io.github.jacomartins.canyonui.ui.settings.MUSIC_ACTIONS,
            selected = s.musicSearchTarget,
            apps = apps,
            onSelect = { scope.launch { store.setMusicSearchTarget(it) }; showMusicApp = false },
            onDismiss = { showMusicApp = false },
        )
    }
    if (showWallpaperApp) {
        AppTargetPicker(
            title = stringResource(R.string.wallpaper_app),
            noneLabel = stringResource(R.string.wallpaper_app_own),
            specialHeader = stringResource(R.string.wallpaper_apps),
            actions = WALLPAPER_ACTIONS,
            selected = s.wallpaperTarget,
            apps = apps,
            onSelect = { scope.launch { store.setWallpaperTarget(it) }; showWallpaperApp = false },
            onDismiss = { showWallpaperApp = false },
        )
    }
    if (showSwipeUp) {
        AppTargetPicker(
            title = stringResource(R.string.swipe_up),
            noneLabel = stringResource(R.string.swipe_up_none),
            specialHeader = stringResource(R.string.swipe_up_search_apps),
            actions = SEARCH_ACTIONS,
            selected = s.swipeUpTarget,
            apps = apps,
            onSelect = { scope.launch { store.setSwipeUpTarget(it) }; showSwipeUp = false },
            onDismiss = { showSwipeUp = false },
        )
    }
    if (showPacks) {
        IconPackPicker(
            selected = s.iconPack,
            apps = apps,
            onSelect = { scope.launch { store.setIconPack(it) } },
            onDismiss = { showPacks = false },
        )
    }
}

/** Back up the launcher to a file, or restore one (after asking). */
@Composable
private fun BackupSettings() {
    val context = LocalContext.current
    val app = context.applicationContext as LauncherApp
    val scope = rememberCoroutineScope()
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val save = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) scope.launch {
            val ok = io.github.jacomartins.canyonui.data.Backup.export(app, uri)
            android.widget.Toast.makeText(context, if (ok) R.string.backup_done else R.string.backup_failed, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    val open = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri -> restoreUri = uri }
    Text(stringResource(R.string.backup_summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SecondaryButton(stringResource(R.string.backup_save), { save.launch("canyon-ui-backup.zip") }, Modifier.weight(1f))
        SecondaryButton(stringResource(R.string.backup_restore), { open.launch(arrayOf("application/zip", "application/octet-stream")) }, Modifier.weight(1f))
    }
    restoreUri?.let { uri ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text(stringResource(R.string.backup_restore_title)) },
            text = { Text(stringResource(R.string.backup_restore_message)) },
            confirmButton = {
                PrimaryButton(stringResource(R.string.backup_restore), {
                    restoreUri = null
                    scope.launch {
                        if (!io.github.jacomartins.canyonui.data.Backup.restore(app, uri)) {
                            android.widget.Toast.makeText(context, R.string.backup_not_valid, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                })
            },
            dismissButton = { SecondaryButton(stringResource(R.string.cancel), { restoreUri = null }) },
            shape = RoundedCornerShape(28.dp),
        )
    }
}

/** Badges off, as dots or as numbers, and the notification access they need. */
@Composable
private fun BadgeSettings(s: LauncherSettings, store: SettingsStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var access by remember { mutableStateOf(io.github.jacomartins.canyonui.badges.Badges.hasAccess(context)) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) access = io.github.jacomartins.canyonui.badges.Badges.hasAccess(context)
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((mode, label) in listOf("off" to R.string.badges_off, "dots" to R.string.badges_dots, "numbers" to R.string.badges_numbers)) {
            ChoiceButton(stringResource(label), s.badges == mode, { scope.launch { store.setBadges(mode) } }, Modifier.weight(1f))
        }
    }
    if (s.badges != "off" && !access) {
        Text(stringResource(R.string.badges_need_access), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PrimaryButton(stringResource(R.string.badges_allow), { io.github.jacomartins.canyonui.badges.Badges.openAccessSettings(context) }, icon = R.drawable.ph_settings)
    }
}

/** Tap to lock (off, double, triple) and swipe down for notifications, with the service they need. */
@Composable
private fun GestureSettings(s: LauncherSettings, store: SettingsStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Read again whenever settings come back to the front (the user may have just turned it on).
    var serviceOn by remember { mutableStateOf(LauncherAccessibilityService.isOn) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) serviceOn = LauncherAccessibilityService.isOn
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    Text(stringResource(R.string.gesture_lock), style = MaterialTheme.typography.bodyLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((taps, label) in listOf(0 to R.string.gesture_lock_off, 2 to R.string.gesture_lock_double, 3 to R.string.gesture_lock_triple)) {
            ChoiceButton(stringResource(label), s.lockTaps == taps, { scope.launch { store.setLockTaps(taps) } }, Modifier.weight(1f))
        }
    }
    SwitchRow(
        title = stringResource(R.string.gesture_notifications),
        checked = s.swipeDownNotifications,
        onChange = { scope.launch { store.setSwipeDownNotifications(it) } },
    )
    if ((s.lockTaps >= 2 || s.swipeDownNotifications) && !serviceOn) {
        Text(stringResource(R.string.gesture_needs_service), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        // Said before it is turned on: banking apps react to it.
        Text(stringResource(R.string.gesture_bank_warning), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        PrimaryButton(stringResource(R.string.gesture_open_settings), { LauncherAccessibilityService.openSettings(context) }, icon = R.drawable.ph_settings)
    }
    if (serviceOn) {
        Text(stringResource(R.string.gesture_bank_warning_on), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SecondaryButton(stringResource(R.string.gesture_turn_off), {
            LauncherAccessibilityService.turnOff()
            serviceOn = false
        })
    }
}

/** Translucent, frosted or glass (one at a time), and the wallpaper photo the blur needs. */
/** The wallpaper photo the frosted and glass effects need: whether there is one, and getting one. */
@Composable
private fun RenderModePhoto() {
    val context = LocalContext.current
    val hasCopy by WallpaperBackdrop.hasCopy.collectAsState()
    val colorsOnly by WallpaperBackdrop.colorsOnly.collectAsState()
    run {
        Text(
            stringResource(
                when {
                    hasCopy -> R.string.render_has_photo
                    colorsOnly -> R.string.render_colors_only
                    else -> R.string.render_needs_photo
                },
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val label = stringResource(R.string.render_pick_photo)
        val onPick = { context.startActivity(android.content.Intent(context, WallpaperActivity::class.java)) }
        val capture = {
            context.startActivity(
                android.content.Intent(context, HomeActivity::class.java)
                    .setAction(HomeActivity.ACTION_CAPTURE_WALLPAPER)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        // Wraps when both labels don't fit on one line (pt-BR, large font sizes) instead of
        // cutting the second one off.
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            if (hasCopy) SecondaryButton(label, onPick, icon = R.drawable.ph_wallpaper) else PrimaryButton(label, onPick, icon = R.drawable.ph_wallpaper)
            SecondaryButton(stringResource(R.string.render_capture), capture)
        }
    }
}

@Composable
private fun pluralHidden(n: Int): String =
    androidx.compose.ui.res.pluralStringResource(R.plurals.hidden_count, n, n)

/**
 * Folder colour: the colour of every folder without its own (default: the theme's, which follows
 * light and dark mode). The dialog's "Apply to all folders" also replaces single folders' colours.
 */
@Composable
private fun FolderColorRow(color: Int, store: SettingsStore, home: HomeRepository) {
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    ListRow(
        stringResource(R.string.folder_color), R.drawable.ph_folder_simple, Tiles.Amber,
        subtitle = stringResource(if (color == 0) R.string.folder_color_default else R.string.folder_color_custom),
        onClick = { open = true },
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (color == 0) colors.surfaceContainerHighest else Color(color)),
        )
    }
    if (open) {
        // What the picker shows, from the start (with no colour set yet it shows its own blue,
        // which "Apply" must apply, not "default").
        var picked by remember { mutableIntStateOf(io.github.jacomartins.canyonui.ui.design.startColor(color)) }
        io.github.jacomartins.canyonui.ui.design.SheetDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(R.string.folder_color)) },
            text = {
                Column {
                    Text(stringResource(R.string.folder_color_summary), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    io.github.jacomartins.canyonui.ui.design.ColorPicker(
                        initial = color,
                        labels = listOf(
                            stringResource(R.string.color_hue), stringResource(R.string.color_saturation),
                            stringResource(R.string.color_brightness), stringResource(R.string.color_opacity),
                        ),
                        onCommit = { picked = it },
                        onChange = { picked = it },
                        modifier = Modifier.padding(top = Spacing.md),
                    )
                }
            },
            confirmButton = {
                PrimaryButton(stringResource(R.string.folder_color_apply_all), {
                    open = false
                    scope.launch {
                        store.setFolderColor(picked)
                        home.clearFolderColors()
                    }
                })
            },
            dismissButton = {
                SecondaryButton(stringResource(R.string.folder_color_use_default), {
                    open = false
                    scope.launch { store.setFolderColor(0) }
                })
            },
        )
    }
}

/**
 * Live blur: the switch where the phone offers window blur to apps (Android 12+, not in battery
 * saver), and in any case a line saying whether it does.
 */
@Composable
private fun LiveBlurRow(on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val available = remember {
        android.os.Build.VERSION.SDK_INT >= 31 &&
            context.getSystemService(android.view.WindowManager::class.java).isCrossWindowBlurEnabled
    }
    if (available) {
        ListSwitchRow(stringResource(R.string.live_blur), R.drawable.ph_lightning, Tiles.Amber, checked = on, onChange = onChange, subtitle = stringResource(R.string.live_blur_summary))
    } else {
        ListRow(stringResource(R.string.live_blur), R.drawable.ph_lightning, Tiles.Amber, subtitle = stringResource(R.string.live_blur_unavailable))
    }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** A shape preview with its name; the selected one is filled with the primary colour. */
@Composable
private fun ShapeChoice(shape: IconShape, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val label = stringResource(
        when (shape) {
            IconShape.SYSTEM -> R.string.shape_system
            IconShape.CIRCLE -> R.string.shape_circle
            IconShape.SQUIRCLE -> R.string.shape_squircle
            IconShape.ROUNDED -> R.string.shape_rounded
            IconShape.SQUARE -> R.string.shape_square
        },
    )
    val colors = MaterialTheme.colorScheme
    val fill = if (selected) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.35f)
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(Modifier.size(40.dp)) {
            val p = shape.path(size.minDimension)
            if (p != null) {
                drawPath(p.asComposePath(), fill)
            } else {
                // The phone's own mask.
                val probe = android.graphics.drawable.AdaptiveIconDrawable(0.toDrawable(), 0.toDrawable())
                probe.setBounds(0, 0, size.minDimension.toInt(), size.minDimension.toInt())
                drawPath(probe.iconMask.asComposePath(), fill)
            }
        }
        // Five shapes share the row: a long name ("Arredondado") shrinks a step to fit its column
        // instead of being cut off.
        val style = MaterialTheme.typography.labelMedium
        androidx.compose.foundation.text.BasicText(
            label,
            style = style.copy(color = if (selected) colors.primary else colors.onSurfaceVariant),
            maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                minFontSize = androidx.compose.ui.unit.TextUnit(9f, androidx.compose.ui.unit.TextUnitType.Sp), maxFontSize = style.fontSize, stepSize = androidx.compose.ui.unit.TextUnit(0.5f, androidx.compose.ui.unit.TextUnitType.Sp),
            ),
        )
    }
}

/**
 * About: a back button and the page title, the launcher's logo, name and version, then what it
 * promises (no internet, analytics or ads) and the licenses of what it is built with.
 */
@Composable
private fun AboutScreen(onBack: () -> Unit, onLicenses: () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onBack)
    val context = LocalContext.current
    val logo = remember {
        val icon = context.packageManager.getApplicationIcon(context.packageName)
        val bmp = androidx.core.graphics.createBitmap(432, 432)
        icon.setBounds(0, 0, 432, 432)
        icon.draw(android.graphics.Canvas(bmp))
        bmp.asImageBitmap()
    }
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        // A sub-page: the caret back, then the title, lined up like the Settings title.
        Row(
            Modifier.padding(start = Spacing.xs, top = Spacing.md, bottom = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.material3.IconButton(onClick = onBack) {
                androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ph_caret_left), contentDescription = stringResource(R.string.back), modifier = Modifier.size(24.dp))
            }
            Text(stringResource(R.string.about_title), style = MaterialTheme.typography.headlineMedium)
        }
        Column(
            Modifier.fillMaxWidth().padding(top = Spacing.lg, bottom = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            androidx.compose.foundation.Image(logo, contentDescription = null, modifier = Modifier.size(128.dp))
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = Spacing.mdLg),
            )
            Text(
                stringResource(R.string.about_version, io.github.jacomartins.canyonui.BuildConfigInfo.versionName(context)),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.xs),
            )
        }
        ListGroup {
            row {
                ListRow(
                    stringResource(R.string.about_private), R.drawable.ph_shield_check, Tiles.Green,
                    subtitle = stringResource(R.string.about_private_summary),
                )
            }
            row { ListRow(stringResource(R.string.licenses), R.drawable.ph_code, Tiles.Grey, onClick = onLicenses) }
        }
        // Profiling build only: the usage statistics' timings (see data/UsageTiming).
        if (io.github.jacomartins.canyonui.data.UsageTiming.enabled) {
            Text(
                io.github.jacomartins.canyonui.data.UsageTiming.summary(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.mdLg, vertical = Spacing.md),
            )
        }
    }
}
