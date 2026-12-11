plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ewfgit.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ewfgit.app"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    // Map shallow custom source/resource folders to the Android main source set.
    sourceSets {
        getByName("main") {
            // Keep frequently edited Kotlin source separate from the Android manifest.
            java.srcDirs("java")
            // Keep custom resources shallow while retaining Android resource processing.
            res.srcDirs("resources")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
