// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // Se declara aquí (sin aplicar) y se aplica en app/build.gradle.kts
    alias(libs.plugins.kotlin.serialization) apply false
}