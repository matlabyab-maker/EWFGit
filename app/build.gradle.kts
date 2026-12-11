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

    // Keep the custom launcher icon within the four-level project folder limit.
    sourceSets {
        getByName("main") {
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
