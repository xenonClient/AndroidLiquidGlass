import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Temporary module: renders the same cases with the Compose library (:backdrop) and the View library
// (:liquidglass) so that instrumented tests can compare screenshots. Removed in step 50.
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "io.github.xenonclient.liquidglass.parity"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "io.github.xenonclient.liquidglass.parity"
        minSdk = 33
        targetSdk = 37
        versionCode = 1
        versionName = "0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.kyant.shapes)
    implementation(project(":backdrop"))
    implementation(project(":liquidglass"))

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.junit)
}

// The instrumented tests write their images and metrics to the additional test output, which AGP
// pulls into this module's build directory. Collect them where the reports are expected.
val collectParityReports by tasks.registering(Sync::class) {
    from(layout.buildDirectory.dir("outputs/connected_android_test_additional_output/debugAndroidTest/connected")) {
        include("**/parity/**")
        eachFile { path = path.substringAfter("parity/") }
        includeEmptyDirs = false
    }
    into(rootProject.layout.buildDirectory.dir("reports/parity"))
}

tasks.matching { it.name == "connectedDebugAndroidTest" }.configureEach {
    finalizedBy(collectParityReports)
}
