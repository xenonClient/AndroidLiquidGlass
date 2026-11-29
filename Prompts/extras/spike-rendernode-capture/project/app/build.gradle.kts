plugins {
    id("com.android.application")
}

android {
    namespace = "spike.glass"
    compileSdk = 37
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "spike.glass"
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "0"
    }
}
