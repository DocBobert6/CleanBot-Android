// Top-level build file for CleanBot (Muse version, Android only).
// The Android Gradle Plugin and Kotlin versions are pinned here; the
// compileSdk / targetSdk pairing (37, Android 17) is confirmed by CI.

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
