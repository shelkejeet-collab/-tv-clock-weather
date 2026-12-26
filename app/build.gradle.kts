plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val tmdbKey = (System.getenv("TMDB_API_KEY") ?: "").replace("\"", "")

android {
    namespace = "com.example.fasttvlauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.fasttvlauncher"
        minSdk = 26
        targetSdk = 34
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "3").toInt()
        versionName = "2.1"
        buildConfigField("String", "TMDB_API_KEY", "\"$tmdbKey\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
}
