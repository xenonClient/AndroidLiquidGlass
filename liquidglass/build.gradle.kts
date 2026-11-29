import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    // The Android Gradle Plugin is already on the root build classpath; AGP 9 compiles Kotlin itself.
    id("com.android.library")
}

android {
    namespace = "io.github.xenonclient.liquidglass"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        minSdk = 21
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    lint {
        // Code paths below API 33 never run on the verification device, so lint is the guard.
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
    implementation(libs.androidx.annotation)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.junit)
}
