package io.github.jacomartins.canyonui.design

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.github.takahirom.roborazzi.captureRoboImage
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Looper
import io.github.jacomartins.canyonui.HomeActivity
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/** Home and the Apps screen with made-up apps over a wallpaper (drawn under the window, as Android does). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class HomeShots {
    @Test @Config(qualifiers = PHONE_DARK) fun home_dark() = shot("home-dark", drawer = false)
    @Test @Config(qualifiers = PHONE_LIGHT) fun home_light() = shot("home-light", drawer = false)
    @Test @Config(qualifiers = PHONE_DARK) fun drawer_dark() = shot("drawer-dark", drawer = true)
    @Test @Config(qualifiers = PHONE_LIGHT) fun drawer_light() = shot("drawer-light", drawer = true)

    // The owner's home from their backup and icon pack (skipped where those aren't given).
    @Test @Config(qualifiers = PHONE_DARK) fun yours_dark() = yours("yours-dark", drawer = false)
    @Test @Config(qualifiers = PHONE_DARK) fun yourspage2_dark() = yours("yourspage2-dark", drawer = false, page = 1)
    @Test @Config(qualifiers = PHONE_LIGHT) fun yours_light() = yours("yours-light", drawer = false)

    @org.junit.After fun forgetSettings() = FakeDevice.freshSettings()

    private fun yours(name: String, drawer: Boolean, page: Int = 0) {
        org.junit.Assume.assumeTrue(YourHome.available)
        YourHome.install(RuntimeEnvironment.getApplication())
        capture(name, drawer, page)
    }

    private fun shot(name: String, drawer: Boolean) {
        FakeDevice.install(RuntimeEnvironment.getApplication())
        capture(name, drawer)
    }

    private fun capture(name: String, drawer: Boolean, page: Int = 0) {
        FakeDevice.installWallpaper(RuntimeEnvironment.getApplication())
        val activity = Robolectric.buildActivity(HomeActivity::class.java).setup().get()
        settle()
        if (page > 0) {
            val home = HomeActivity::class.java.getDeclaredField("home").apply { isAccessible = true }.get(activity)
                as io.github.jacomartins.canyonui.ui.home.HomeScreenLayout
            home.workspace.snapToPage(page, animate = false)
            settle()
        }
        if (drawer) {
            val c = HomeActivity::class.java.getDeclaredField("drawer").apply { isAccessible = true }.get(activity)
            c.javaClass.getMethod("open", Boolean::class.javaPrimitiveType).invoke(c, true)
            settle()
        }
        if (System.getProperty("design.dump") != null) {
            val la = activity.getSystemService(android.content.pm.LauncherApps::class.java)
            println("profiles=" + la.profiles + " activities=" + la.profiles.sumOf { la.getActivityList(null, it).size })
            dump(activity.window.decorView, 0)
        }
        val out = File(System.getProperty("design.out") ?: "design/shots").apply { mkdirs() }
        val raw = File(out, "$name.raw.png")
        activity.window.decorView.captureRoboImage(raw.path)
        // The window is see-through where the wallpaper shows: lay it over the wallpaper.
        val top = BitmapFactory.decodeFile(raw.path)
        val bmp = Bitmap.createBitmap(top.width, top.height, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply {
            drawBitmap(FakeDevice.wallpaper, null, Rect(0, 0, top.width, top.height), null)
            drawBitmap(top, 0f, 0f, null)
        }
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        raw.delete()
    }

    private fun dump(v: android.view.View, d: Int) {
        if (d > 7) return
        println("  ".repeat(d) + v.javaClass.simpleName + " vis=" + v.visibility + " " + v.width + "x" + v.height + " a=" + v.alpha + " ty=" + v.translationY)
        if (v is android.view.ViewGroup) for (i in 0 until minOf(v.childCount, 8)) dump(v.getChildAt(i), d + 1)
    }

    /** Home loads its layout and icons on background threads: give them real time too. */
    private fun settle() = repeat(40) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        Thread.sleep(75)
    }
}
