// Top-level build file. Module config lives in app/build.gradle.kts.
plugins {
    alias(libs.plugins.android.application) apply false
    // Declared (not applied) so AGP's built-in Kotlin uses this exact Kotlin version.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
