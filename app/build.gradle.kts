plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val pairingApiBaseUrl = providers.gradleProperty("PAIRING_API_BASE_URL").orElse("").get()

android {
    namespace = "com.alin4k.iptv"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.alin4k.iptv"
        minSdk = 21
        targetSdk = 34
        versionCode = 5
        versionName = "1.0-update-5"
        buildConfigField("String", "PAIRING_API_BASE_URL", "\\\"$pairingApiBaseUrl\\\"")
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

    buildFeatures {
        compose = true
        buildConfig = true
    }

    defaultConfig {
        buildConfigField("String", "PAIRING_API_BASE_URL", "\\"$pairingApiBaseUrl\\"")
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.8"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // ExoPlayer (Media3) لتشغيل القنوات والأفلام
    implementation("androidx.media3:media3-exoplayer:1.2.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.2.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.2.1")
    implementation("androidx.media3:media3-exoplayer-rtsp:1.2.1")
    implementation("androidx.media3:media3-ui:1.2.1")

    // تحميل الصور والشعارات
    implementation("io.coil-kt:coil-compose:2.5.0")

    // توليد ومسح QR Code بالكاميرا
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}
