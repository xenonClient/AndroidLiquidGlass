import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    // AGP 9 compiles Kotlin itself; there is no separate Kotlin plugin.
    alias(libs.plugins.android.library)
    // Published to Maven Central. The coordinates and the POM are in gradle.properties: the root's for
    // what the repository shares, this module's for the artifact id, name and description.
    alias(libs.plugins.maven.publish)
}

// The publish plugin reads GROUP for the publication only and leaves the project's group alone. With
// includeBuild, Gradle substitutes this project for social.xenon.oss:liquidglass only if the
// project's own group and name match.
group = property("GROUP").toString()

android {
    namespace = "social.xenon.oss.liquidglass"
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

// The golden test writes its images and metrics to the additional test output, which AGP pulls
// into this module's build directory. Collect them where the reports are expected.
val collectGoldenReports by tasks.registering(Sync::class) {
    from(layout.buildDirectory.dir("outputs/connected_android_test_additional_output/debugAndroidTest/connected")) {
        include("**/golden/**")
        eachFile { path = path.substringAfter("golden/") }
        includeEmptyDirs = false
    }
    into(rootProject.layout.buildDirectory.dir("reports/golden"))
}

tasks.matching { it.name == "connectedDebugAndroidTest" }.configureEach {
    finalizedBy(collectGoldenReports)
}
