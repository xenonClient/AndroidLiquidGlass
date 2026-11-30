import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    // AGP 9 compiles Kotlin itself; there is no separate Kotlin plugin.
    alias(libs.plugins.android.library)
    `maven-publish`
}

// The coordinates consumers use. With includeBuild, Gradle substitutes this project for
// io.github.xenonclient:liquidglass only if group and project name match.
group = "io.github.xenonclient"
version = "0.1.0"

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

    publishing {
        singleVariant("release") {
            withSourcesJar()
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}

// Local publishing only (publishToMavenLocal). Signing and Maven Central are not set up yet.
publishing {
    publications {
        register<MavenPublication>("release") {
            artifactId = "liquidglass"
            afterEvaluate { from(components["release"]) }
            pom {
                name = "liquidglass"
                description = "Liquid glass effects for Android views, rendered from RenderNode-captured backdrops."
                licenses {
                    license {
                        name = "The Apache License, Version 2.0"
                        url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                    }
                }
            }
        }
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
