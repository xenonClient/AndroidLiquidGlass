import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The catalog app, ported from the Compose catalog (app/, androidApp/) to Android views.
// Framework APIs only: no androidx at runtime besides what :liquidglass brings (androidx.annotation).
plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "io.github.xenonclient.liquidglass.catalog"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "io.github.xenonclient.liquidglass.catalog"
        minSdk = 23
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    lint {
        error += "NewApi"
        abortOnError = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

dependencies {
    implementation(project(":liquidglass"))

    testImplementation(libs.junit)
    // Reference spring trajectories (A01). Test source set only.
    testImplementation(libs.androidx.compose.animation.core)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.junit)
}
