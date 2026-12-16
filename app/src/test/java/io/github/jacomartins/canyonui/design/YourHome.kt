package io.github.jacomartins.canyonui.design

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageInfo
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.os.Process
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import java.io.File
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first

/**
 * The owner's own home, from an unzipped Canyon backup (design.backup) with the OneDepth icon
 * pack's drawables (design.iconpack, its res folder). Neither is in this repository: the shots
 * that use them only run where both paths are given.
 */
object YourHome {
    val backup: File? = System.getProperty("design.backup")?.let(::File)?.takeIf { it.isDirectory }
    val pack: File? = System.getProperty("design.iconpack")?.let(::File)?.takeIf { it.isDirectory }
    val available get() = backup != null && pack != null

    /**
     * The backup's settings into the app's settings DataStore. The app may already have opened
     * it (and cached the defaults) before the test runs, so the file is read through a second
     * DataStore on a copy and written through the open one; with none open, the copy is enough.
     */
    private fun loadSettings(src: File, context: Context) {
        val target = File(context.filesDir, "datastore/settings.preferences_pb").apply { parentFile!!.mkdirs() }
        val open = FakeDevice.openSettings() ?: run { src.copyTo(target, true); return }
        val tmp = File(context.cacheDir, "backup-settings.preferences_pb").also { src.copyTo(it, true) }
        kotlinx.coroutines.runBlocking {
            val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.SupervisorJob())
            val prefs = androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = scope) { tmp }
                .data.first()
            scope.cancel()
            open.updateData { prefs }
        }
    }

    fun install(context: Context) {
        val b = backup ?: return
        val res = pack ?: return
        // The backup's files where the app keeps them.
        val data = context.filesDir.parentFile!!
        File(b, "databases").listFiles()?.forEach { f -> f.copyTo(context.getDatabasePath(f.name).apply { parentFile!!.mkdirs() }, true) }
        loadSettings(File(b, "datastore/settings.preferences_pb"), context)
        File(b, "shared_prefs").listFiles()?.forEach { f -> f.copyTo(File(data, "shared_prefs/${f.name}").apply { parentFile!!.mkdirs() }, true) }

        // Every app the layout names, with the pack's icon for it.
        val filter = Regex("""component="ComponentInfo\{([^/]+)/([^}]+)\}"\s+drawable="([^"]+)"""")
            .findAll(File(res, "xml/appfilter.xml").readText())
            .associate { (it.groupValues[1] + "/" + it.groupValues[2]) to it.groupValues[3] }
        val byPackage = filter.entries.associate { it.key.substringBefore('/') to it.value }
        val components = LinkedHashSet<Pair<String, String>>()
        for (db in File(b, "databases").listFiles().orEmpty().filter { it.name.endsWith(".db") }) {
            val sql = android.database.sqlite.SQLiteDatabase.openDatabase(db.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY)
            sql.rawQuery("SELECT packageName, className FROM items WHERE type = 0 AND packageName != ''", null).use { c ->
                while (c.moveToNext()) components += c.getString(0) to c.getString(1)
            }
            sql.close()
        }
        val pm = shadowOf(context.packageManager)
        val launcher = shadowOf(context.getSystemService(LauncherApps::class.java))
        val user = Process.myUserHandle()
        for ((i, comp) in components.withIndex()) {
            val (pkg, cls) = comp
            if (pkg == context.packageName) continue // the launcher itself is already installed
            val drawableName = filter["$pkg/$cls"] ?: byPackage[pkg]
            val label = drawableName?.removePrefix("ic_")?.split('_')?.joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
                ?: pkg.substringAfterLast('.').replaceFirstChar(Char::uppercase)
            val appInfo = ApplicationInfo().apply {
                packageName = pkg; nonLocalizedLabel = label; flags = ApplicationInfo.FLAG_INSTALLED; enabled = true
                icon = ICON_RES + i
            }
            val activity = ActivityInfo().apply {
                packageName = pkg; name = cls; nonLocalizedLabel = label; applicationInfo = appInfo
                exported = true; enabled = true; icon = ICON_RES + i
            }
            pm.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = appInfo; activities = arrayOf(activity) })
            val png = drawableName?.let { File(res, "drawable-xxhdpi/$it.png") }?.takeIf { it.exists() }
            val icon = png?.let { BitmapDrawable(context.resources, BitmapFactory.decodeFile(it.path)) }
                ?: android.graphics.drawable.AdaptiveIconDrawable(android.graphics.drawable.ColorDrawable(Color.rgb(90, 98, 110)), null)
            pm.addDrawableResolution(pkg, ICON_RES + i, icon)
            pm.setApplicationIcon(pkg, icon)
            launcher.addActivity(user, FakeDevice.launcherActivity(context, activity, user))
        }
    }

    private const val ICON_RES = 0x7f980000
}
