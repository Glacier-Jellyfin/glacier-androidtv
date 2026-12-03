plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "io.github.glacier_jellyfin.androidtv.core.player"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        minSdk = 28
        // DolbyVisionBaseLayerTest: ./gradlew :core:player:connectedDebugAndroidTest on a device or emulator.
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Glacier's Log calls android.util.Log, which the JVM tests only have as stubs.
    testOptions.unitTests.isReturnDefaultValues = true
    testOptions.unitTests.isIncludeAndroidResources = true

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":core:log"))
    api(libs.media3.exoplayer)
    api(libs.media3.ui.compose)
    // SubtitleView: Media3 has no Compose subtitle renderer yet.
    api(libs.media3.ui)
    implementation(libs.media3.exoplayer.hls)
    implementation(libs.media3.effect)
    // FFmpeg audio decoder for formats the device cannot decode (see core/ffmpeg/README.md).
    implementation(project(":core:ffmpeg"))
    // Full ASS/SSA rendering (signs, fonts, animation) that Media3's own parser lacks.
    api(libs.libass.media)

    constraints {
        // Media3 brings lifecycle-runtime 2.9, whose lint checks call an API that current lint no longer has
        // (ObsoleteLintCustomCheck). The app's own lifecycle version fixes that.
        implementation(libs.androidx.lifecycle.runtime)
    }

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.media3.test.utils)
    testImplementation(libs.media3.test.utils.robolectric)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}
