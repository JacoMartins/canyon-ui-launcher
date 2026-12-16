import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "io.github.jacomartins.canyonui"
    // compileSdk 37 is required by Haze 2.0.1's transitive AndroidX dependencies
    // (lifecycle-runtime-compose 2.11.0 declares minCompileSdk=37). It only affects
    // which APIs the compiler can see; runtime behaviour is set by targetSdk.
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.jacomartins.canyonui"
        minSdk = 29
        targetSdk = 37
        versionCode = 192
        versionName = "2.0.2"
    }

    signingConfigs {
        // Project-local debug key, committed on purpose: builds from any machine or session
        // are signed with the same key, so `adb install -r` upgrades keep the home layout.
        // Not a secret; never use it for a real release.
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Optimized build for on-device performance checks, still signed with the debug key.
            signingConfig = signingConfigs.getByName("debug")
        }
        // The release build with timing switched on (res/values bool usage_timing, see
        // data/UsageTiming): measures on the phone at release speed. Never published.
        create("profiling") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            // The design screenshots run only when asked for (design/render.sh passes -Pdesign):
            // they start Robolectric and render whole screens, far slower than the other tests.
            if (!project.hasProperty("design")) it.exclude("**/design/*Shots*")
            it.systemProperty("robolectric.graphicsMode", "NATIVE")
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            it.systemProperty("roborazzi.test.record", "true")
            it.systemProperty("design.out", rootProject.file("design/shots").absolutePath)
            it.maxHeapSize = "3g"
            // design.dump, design.backup (an unzipped Canyon backup), design.iconpack (OneDepth's res folder).
            for (k in listOf("design.dump", "design.backup", "design.iconpack")) System.getProperty(k)?.let { v -> it.systemProperty(k, v) }
            it.testLogging.showStandardStreams = System.getProperty("design.dump") != null
        }
    }

    lint {
        abortOnError = true
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        optIn.add("dev.chrisbanes.haze.ExperimentalHazeApi")
        optIn.add("kotlinx.coroutines.FlowPreview")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.dynamicanimation)
    implementation(libs.datastore.preferences)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)

    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.haze.glass)

    testImplementation(libs.junit)
    // Design previews: real screens rendered on the JVM (Robolectric) and saved as PNGs (Roborazzi).
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
