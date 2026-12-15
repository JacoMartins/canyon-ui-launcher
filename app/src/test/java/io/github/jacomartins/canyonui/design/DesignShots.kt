package io.github.jacomartins.canyonui.design

import android.app.Activity
import android.os.Looper
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.jacomartins.canyonui.HomeActivity
import io.github.jacomartins.canyonui.SettingsActivity
import io.github.jacomartins.canyonui.WallpaperActivity
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Design previews, not assertions: each test opens a real screen on the JVM and saves a PNG to
 * design/shots/<screen>-<mode>.png. Run with `./gradlew :app:testDebugUnitTest --tests '*DesignShots*'`
 * (or design/watch.sh, which re-renders on every save).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = PHONE)
class DesignShots {

    @Test fun settings_light() = shot<SettingsActivity>("settings", night = false)
    @Test fun settings_dark() = shot<SettingsActivity>("settings", night = true)
    @Test fun wallpaper_light() = shot<WallpaperActivity>("wallpaper", night = false)
    @Test fun wallpaper_dark() = shot<WallpaperActivity>("wallpaper", night = true)
    @Test fun home_light() = shot<HomeActivity>("home", night = false)
    @Test fun home_dark() = shot<HomeActivity>("home", night = true)

    private inline fun <reified A : Activity> shot(name: String, night: Boolean) {
        RuntimeEnvironment.setQualifiers(if (night) "+night" else "+notnight")
        val activity = Robolectric.buildActivity(A::class.java).setup().get()
        settle()
        val out = File(System.getProperty("design.out") ?: "design/shots")
        out.mkdirs()
        activity.window.decorView.captureRoboImage(File(out, "$name-${if (night) "dark" else "light"}.png").path)
    }

    /** Let Compose, coroutines and posted work run so the frame shows loaded state. */
    private fun settle() {
        repeat(20) {
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100))
            Thread.sleep(10)
        }
    }
}

/** A mid-size phone: 411x891dp at 420dpi (Pixel-class), portrait. */
const val PHONE = "w411dp-h891dp-normal-long-notround-port-xxhdpi-keyshidden-nonav"
