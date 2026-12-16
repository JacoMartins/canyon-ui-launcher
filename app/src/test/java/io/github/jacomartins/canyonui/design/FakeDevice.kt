package io.github.jacomartins.canyonui.design

import android.content.ComponentName
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Process
import io.github.jacomartins.canyonui.R
import io.github.jacomartins.canyonui.wallpaper.DayGradient
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import java.io.File

/**
 * A believable phone for design shots: about two dozen made-up apps (generic names, Phosphor
 * glyphs on coloured plates, no real brands) and a wallpaper behind home's glass.
 */
object FakeDevice {
    private class App(val label: String, val glyph: Int, val color: Int, val category: Int = ApplicationInfo.CATEGORY_UNDEFINED)

    private val apps = listOf(
        App("Phone", R.drawable.ph_phone, 0xFF34C759.toInt(), ApplicationInfo.CATEGORY_SOCIAL),
        App("Messages", R.drawable.ph_chat_circle, 0xFF30B0C7.toInt(), ApplicationInfo.CATEGORY_SOCIAL),
        App("Browser", R.drawable.ph_globe, 0xFF3D7BF5.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Camera", R.drawable.ph_video_camera, 0xFF5B6470.toInt(), ApplicationInfo.CATEGORY_IMAGE),
        App("Music", R.drawable.ph_waveform, 0xFFF2384F.toInt(), ApplicationInfo.CATEGORY_AUDIO),
        App("Mail", R.drawable.ph_envelope_simple, 0xFF2F8CFF.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Calendar", R.drawable.ph_calendar, 0xFFE5484D.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Clock", R.drawable.ph_alarm, 0xFF1C1C1E.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Maps", R.drawable.ph_map_pin, 0xFF2E9E6B.toInt(), ApplicationInfo.CATEGORY_MAPS),
        App("Weather", R.drawable.ph_sun, 0xFF4A90E2.toInt(), ApplicationInfo.CATEGORY_NEWS),
        App("Notes", R.drawable.ph_edit, 0xFFF5B83D.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Files", R.drawable.ph_hard_drives, 0xFF5E7CE2.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Wallet", R.drawable.ph_contactless_payment, 0xFF1F2937.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Podcasts", R.drawable.ph_speaker_high, 0xFF8E4FD8.toInt(), ApplicationInfo.CATEGORY_AUDIO),
        App("Photos", R.drawable.ph_wallpaper, 0xFFFF7A45.toInt(), ApplicationInfo.CATEGORY_IMAGE),
        App("Translate", R.drawable.ph_translate, 0xFF2BB3C0.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Calculator", R.drawable.ph_calculator, 0xFFFF9F0A.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Contacts", R.drawable.ph_user_circle, 0xFF8E8E93.toInt(), ApplicationInfo.CATEGORY_SOCIAL),
        App("Store", R.drawable.ph_storefront, 0xFF0A84FF.toInt(), ApplicationInfo.CATEGORY_UNDEFINED),
        App("Rides", R.drawable.ph_car, 0xFF111111.toInt(), ApplicationInfo.CATEGORY_MAPS),
        App("Arcade", R.drawable.ph_play, 0xFFFF453A.toInt(), ApplicationInfo.CATEGORY_GAME),
        App("Printer", R.drawable.ph_printer, 0xFF2D5BD0.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Keyboard", R.drawable.ph_keyboard, 0xFF3A3A3C.toInt(), ApplicationInfo.CATEGORY_PRODUCTIVITY),
        App("Lumen", R.drawable.ph_lightning, 0xFFFFC53D.toInt(), ApplicationInfo.CATEGORY_UNDEFINED),
        App("Orbit", R.drawable.ph_moon_stars, 0xFF5856D6.toInt(), ApplicationInfo.CATEGORY_NEWS),
    )

    private const val ICON_RES = 0x7f990000

    /** The apps that answer the intents home's first layout asks for (dock, then the first row). */
    private val roles = mapOf(
        "Phone" to listOf(android.content.Intent(android.content.Intent.ACTION_DIAL)),
        "Messages" to listOf(android.content.Intent.makeMainSelectorActivity(android.content.Intent.ACTION_MAIN, android.content.Intent.CATEGORY_APP_MESSAGING)),
        "Browser" to listOf(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://example.com")).addCategory(android.content.Intent.CATEGORY_BROWSABLE)),
        "Camera" to listOf(android.content.Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)),
        "Photos" to listOf(android.content.Intent.makeMainSelectorActivity(android.content.Intent.ACTION_MAIN, android.content.Intent.CATEGORY_APP_GALLERY)),
        "Calendar" to listOf(android.content.Intent.makeMainSelectorActivity(android.content.Intent.ACTION_MAIN, android.content.Intent.CATEGORY_APP_CALENDAR)),
        "Clock" to listOf(android.content.Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)),
    )

    /** Installs the apps and the wallpaper copy; call before the activity is created. */
    fun install(context: Context) {
        val pm = shadowOf(context.packageManager)
        val launcher = shadowOf(context.getSystemService(LauncherApps::class.java))
        val user = Process.myUserHandle()
        for ((i, a) in apps.withIndex()) {
            val pkg = "com.example.fake." + a.label.lowercase()
            val appInfo = ApplicationInfo().apply {
                packageName = pkg
                nonLocalizedLabel = a.label
                category = a.category
                flags = ApplicationInfo.FLAG_INSTALLED
                enabled = true
            }
            val activity = ActivityInfo().apply {
                packageName = pkg
                name = "$pkg.Main"
                nonLocalizedLabel = a.label
                applicationInfo = appInfo
                icon = ICON_RES + i
                exported = true
                enabled = true
            }
            pm.installPackage(PackageInfo().apply {
                packageName = pkg
                applicationInfo = appInfo
                activities = arrayOf(activity)
                firstInstallTime = 1_700_000_000_000L + i * 86_400_000L
            })
            val icon = icon(context, a)
            pm.setApplicationIcon(pkg, icon)
            pm.addActivityIcon(ComponentName(pkg, activity.name), icon)
            // LauncherActivityInfo.getIcon loads the activity's icon resource through the package manager.
            pm.addDrawableResolution(pkg, ICON_RES + i, icon)
            appInfo.icon = ICON_RES + i
            val info = launcherActivity(context, activity, user)
            launcher.addActivity(user, info)
            roles[a.label]?.forEach { intent ->
                pm.addResolveInfoForIntent(intent, android.content.pm.ResolveInfo().apply { activityInfo = activity })
            }
        }
        installWallpaper(context)
        seedHome(context)
    }

    /**
     * Home as a person would have it: a row and a folder over the dock, the search bar on, the
     * squircle shape, the swipe-up hint already seen. Written before the activity starts.
     */
    private fun seedHome(context: Context) = kotlinx.coroutines.runBlocking {
        val store = io.github.jacomartins.canyonui.data.SettingsStore(context)
        store.setIconShape(io.github.jacomartins.canyonui.data.IconShape.SQUIRCLE)
        store.setSearchBar(true)
        store.setDrawerHintSeen()
        store.setFirstRunDone()
        store.setShowHomeLabels(io.github.jacomartins.canyonui.data.LayoutMode.HOME_AND_DRAWER, true)
        val db = io.github.jacomartins.canyonui.data.LauncherDatabase.create(context, io.github.jacomartins.canyonui.data.LayoutMode.HOME_AND_DRAWER)
        val dao = db.dao()
        val page = dao.ensurePages(1).first()
        fun item(label: String, container: Int, x: Int, y: Int, pageId: Long = page, parent: Long = 0) =
            io.github.jacomartins.canyonui.data.ItemEntity(
                container = container, pageId = pageId, cellX = x, cellY = y, parentId = parent,
                packageName = "com.example.fake." + label.lowercase(), className = "com.example.fake." + label.lowercase() + ".Main",
                userSerial = 0,
            )
        val desktop = io.github.jacomartins.canyonui.model.Container.DESKTOP
        val dock = io.github.jacomartins.canyonui.model.Container.DOCK
        val inFolder = io.github.jacomartins.canyonui.model.Container.FOLDER
        dao.insertItems(listOf("Phone", "Messages", "Browser", "Camera").mapIndexed { i, a -> item(a, dock, i, 0, pageId = 0) })
        dao.insertItems(listOf("Mail", "Music", "Maps", "Photos").mapIndexed { i, a -> item(a, desktop, i, 4) })
        dao.insertItems(listOf("Weather", "Calendar", "Wallet").mapIndexed { i, a -> item(a, desktop, i + 1, 5) })
        val folder = dao.insertItem(
            io.github.jacomartins.canyonui.data.ItemEntity(
                type = io.github.jacomartins.canyonui.data.ItemEntity.TYPE_FOLDER, container = desktop, pageId = page,
                cellX = 0, cellY = 5, packageName = "", className = "", userSerial = 0, title = "Tools",
            ),
        )
        dao.insertItems(listOf("Calculator", "Files", "Notes", "Clock", "Translate", "Printer").mapIndexed { i, a -> item(a, inFolder, i, 0, pageId = 0, parent = folder) })
        // Small (1x1) folders, as on the prints: a full one and one with only a few apps.
        suspend fun smallFolder(title: String, x: Int, y: Int, apps: List<String>) {
            val id = dao.insertItem(
                io.github.jacomartins.canyonui.data.ItemEntity(
                    type = io.github.jacomartins.canyonui.data.ItemEntity.TYPE_FOLDER, container = desktop, pageId = page,
                    cellX = x, cellY = y, packageName = "", className = "", userSerial = 0, title = title,
                ),
            )
            dao.insertItems(apps.mapIndexed { i, a -> item(a, inFolder, i, 0, pageId = 0, parent = id) })
        }
        smallFolder("Play", 0, 3, listOf("Arcade", "Podcasts", "Lumen", "Orbit", "Store", "Rides", "Contacts", "Keyboard", "Messages"))
        smallFolder("Media", 3, 3, listOf("Music", "Photos", "Camera"))
        db.close()
    }

    /** LauncherActivityInfo's constructor is hidden: build it the way Android does. */
    fun launcherActivity(context: Context, activity: ActivityInfo, user: android.os.UserHandle): LauncherActivityInfo {
        val internalClass = Class.forName("android.content.pm.LauncherActivityInfoInternal")
        val statesClass = Class.forName("android.content.pm.IncrementalStatesInfo")
        val states = statesClass.declaredConstructors.first { it.parameterCount == 3 }
            .apply { isAccessible = true }.newInstance(false, 1f, 0L)
        val internal = ReflectionHelpers.callConstructor(
            internalClass,
            ClassParameter.from(ActivityInfo::class.java, activity),
            ClassParameter(statesClass, states),
            ClassParameter.from(android.os.UserHandle::class.java, user),
            ClassParameter.from(Boolean::class.javaPrimitiveType, false),
        )
        return ReflectionHelpers.callConstructor(
            LauncherActivityInfo::class.java,
            ClassParameter.from(Context::class.java, context),
            ClassParameter(internalClass, internal),
        )
    }

    /** An adaptive icon: a gently lit plate and a white glyph, shaped by the launcher. */
    private fun icon(context: Context, a: App): AdaptiveIconDrawable {
        val top = blend(a.color, Color.WHITE, 0.18f)
        val plate = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, a.color))
        val glyph = context.getDrawable(a.glyph)!!.mutate().apply { setTint(Color.WHITE) }
        return AdaptiveIconDrawable(plate, InsetDrawable(glyph, 0.33f))
    }

    private fun blend(c: Int, w: Int, t: Float): Int = Color.rgb(
        (Color.red(c) * (1 - t) + Color.red(w) * t).toInt(),
        (Color.green(c) * (1 - t) + Color.green(w) * t).toInt(),
        (Color.blue(c) * (1 - t) + Color.blue(w) * t).toInt(),
    )

    /**
     * Canyon's own day gradient at dusk, drawn here so the shots use no outside picture. It is
     * worked out at a quarter size (the gradient is smooth) and scaled up.
     */
    val wallpaper: Bitmap by lazy {
        val w = 270
        val h = 585
        val sky = DayGradient.at(WALLPAPER_MINUTE)
        val palette = DayGradient.palette(sky)
        val aspect = h.toFloat() / w
        val pixels = IntArray(w * h) { i ->
            val c = DayGradient.color(palette, sky, (i % w + 0.5f) / w, (i / w + 0.5f) / h, aspect)
            Color.rgb((c[0].coerceIn(0f, 1f) * 255).toInt(), (c[1].coerceIn(0f, 1f) * 255).toInt(), (c[2].coerceIn(0f, 1f) * 255).toInt())
        }
        Bitmap.createScaledBitmap(Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888), w * 4, h * 4, true)
    }

    /**
     * Forgets the settings DataStore the previous test opened. Its `preferencesDataStore`
     * delegate keeps one instance per JVM, so without this a test reads the last test's
     * settings (the owner's backup leaked into the made-up home). Called after each test: the
     * next test's app opens its own as it starts.
     */
    fun freshSettings() = instanceField().let { (f, d) -> f.set(d, null) }

    /** The settings DataStore the app has opened in this test, if any. */
    @Suppress("UNCHECKED_CAST")
    fun openSettings() = instanceField().let { (f, d) ->
        f.get(d) as androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>?
    }

    private fun instanceField(): Pair<java.lang.reflect.Field, Any> {
        val kt = Class.forName("io.github.jacomartins.canyonui.data.SettingsStoreKt")
        val delegate = kt.getDeclaredField("dataStore\$delegate").apply { isAccessible = true }.get(null)
        return delegate.javaClass.getDeclaredField("INSTANCE").apply { isAccessible = true } to delegate
    }

    fun installWallpaper(context: Context) {
        File(context.filesDir, "wallpaper_copy.png").outputStream().use { wallpaper.compress(Bitmap.CompressFormat.PNG, 100, it) }
        context.getSharedPreferences("wallpaper_copy", Context.MODE_PRIVATE).edit().putBoolean("valid", true).commit()
    }
}

/** Dusk (18:30), when the day gradient has the most colour to blur and refract. */
private const val WALLPAPER_MINUTE = 18 * 60 + 30f
