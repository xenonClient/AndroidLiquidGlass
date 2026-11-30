// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    // Not applied: AGP 9 compiles Kotlin itself, with the Kotlin Gradle plugin on this classpath.
    // Declaring it pins the Kotlin version (2.4.10); without it AGP falls back to its own (2.2.10).
    alias(libs.plugins.kotlin.android) apply false
    id("com.vanniktech.maven.publish") version "0.36.0" apply false
}
