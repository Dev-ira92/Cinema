plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace  = "com.cinema"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.cinema"
        minSdk        = 26   // required by the torrent engine (jlibtorrent AAR)
        targetSdk     = 35
        versionCode   = 1
        versionName   = "1.0"

        // The torrent engine ships native code for every ABI: keep the two that real phones use.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }

        val tmdbKey = (providers.gradleProperty("TMDB_API_KEY").orNull
            ?: System.getenv("TMDB_API_KEY")
            ?: "b8682ea087c2699ba1eb9caab08d9077")
        buildConfigField("String", "TMDB_DEFAULT_KEY", "\"$tmdbKey\"")
    }

    buildTypes {
        release {
            isMinifyEnabled   = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    buildFeatures {
        compose     = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.webkit)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)

    implementation(libs.navigation.compose)

    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation("org.jsoup:jsoup:1.17.2")

    implementation(libs.coroutines.android)
    implementation(libs.coil.compose)

    // Media3 ExoPlayer — پخش مستقیم HLS/MP4
    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.3.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.3.1")
    // 2.1.3.0 is still "unreleased" upstream (not on Maven); 2.0.15.3 is the latest published release.
    implementation("com.frostwire:jlibtorrent-android:2.0.15.3")
    implementation("androidx.media3:media3-ui:1.3.1")
    // On-device subtitle translation (offline once the ~30 MB language model is downloaded)
    implementation("com.google.mlkit:translate:17.0.3")

    testImplementation("junit:junit:4.13.2")
    implementation("androidx.media3:media3-datasource-okhttp:1.3.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
