package io.github.jacomartins.canyonui.design

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.jacomartins.canyonui.SettingsActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Settings on a very tall phone, so the whole page fits in one picture, and the About page
 * reached the way a person gets there (tap the About row). 2x density keeps the files small.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class SettingsShots {
    @org.junit.After fun forgetSettings() = FakeDevice.freshSettings()

    @get:Rule val rule = createAndroidComposeRule<SettingsActivity>()

    @Test @Config(qualifiers = TALL_LIGHT) fun settingsfull_light() = full("light")
    @Test @Config(qualifiers = TALL_DARK) fun settingsfull_dark() = full("dark")
    @Test @Config(qualifiers = "pt-rBR-$TALL_DARK") fun settingsfull_ptbr() = full("ptbr")
    @Test @Config(qualifiers = PHONE_LIGHT) fun about_light() = about("light")
    @Test @Config(qualifiers = PHONE_DARK) fun about_dark() = about("dark")

    private fun full(mode: String) {
        rule.waitForIdle()
        save("settingsfull-$mode")
    }

    private fun about(mode: String) {
        rule.waitForIdle()
        installSelf()
        rule.onNodeWithText("About Canyon UI").performScrollTo().performClick()
        rule.mainClock.advanceTimeBy(2000)
        rule.waitForIdle()
        save("about-$mode")
    }

    /** About asks the package manager for the launcher's own icon; register the app with it. */
    private fun installSelf() {
        val ctx = rule.activity
        val info = android.content.pm.PackageInfo().apply {
            packageName = ctx.packageName
            applicationInfo = ctx.applicationInfo
            versionName = "1.9.8"
        }
        val pm = org.robolectric.Shadows.shadowOf(ctx.packageManager)
        pm.installPackage(info)
        pm.setApplicationIcon(ctx.packageName, ctx.getDrawable(ctx.applicationInfo.icon))
    }

    private fun save(name: String) {
        val out = File(System.getProperty("design.out") ?: "design/shots").apply { mkdirs() }
        rule.onRoot().captureRoboImage(File(out, "$name.png").path)
    }
}

/** 411dp wide like [PHONE], tall enough for every settings group, at 2x. */
const val TALL_LIGHT = "w411dp-h4600dp-normal-long-notround-port-notnight-xhdpi-keyshidden-nonav"
const val TALL_DARK = "w411dp-h4600dp-normal-long-notround-port-night-xhdpi-keyshidden-nonav"
const val PHONE_LIGHT = "w411dp-h891dp-normal-long-notround-port-notnight-xxhdpi-keyshidden-nonav"
const val PHONE_DARK = "w411dp-h891dp-normal-long-notround-port-night-xxhdpi-keyshidden-nonav"
