plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val pairingApiBaseUrl = providers.gradleProperty("PAIRING_API_BASE_URL").orElse("").get()
val officialClientToken = providers.gradleProperty("OFFICIAL_CLIENT_TOKEN").orElse("").get()
val defaultIptvSubscriptionUrl = providers.gradleProperty("IPTV_DEFAULT_SUBSCRIPTION_URL").orElse("").get()
val releaseKeystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
val releaseKeystorePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
val releaseKeyAlias = System.getenv("ANDROID_KEY_ALIAS")
val releaseKeyPassword = System.getenv("ANDROID_KEY_PASSWORD")
fun String.asBuildConfigString(): String = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

android {
    namespace = "com.alin4k.iptv"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.alin4k.iptv"
        minSdk = 21
        targetSdk = 34
        versionCode = 420
        versionName = "4.1.10"
        buildConfigField("String", "PAIRING_API_BASE_URL", pairingApiBaseUrl.asBuildConfigString())
        buildConfigField("String", "OFFICIAL_CLIENT_TOKEN", officialClientToken.asBuildConfigString())
        buildConfigField("String", "IPTV_DEFAULT_SUBSCRIPTION_URL", defaultIptvSubscriptionUrl.asBuildConfigString())
    }

    signingConfigs {
        create("stableRelease") {
            if (!releaseKeystorePath.isNullOrBlank()) {
                storeFile = file(releaseKeystorePath)
            }
            storePassword = releaseKeystorePassword
            keyAlias = releaseKeyAlias
            keyPassword = releaseKeyPassword
        }
    }

    buildTypes {
        debug {
            // Debug builds remain available for local development.
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("stableRelease")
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

    implementation("androidx.media3:media3-exoplayer:1.2.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.2.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.2.1")
    implementation("androidx.media3:media3-exoplayer-rtsp:1.2.1")
    implementation("androidx.media3:media3-ui:1.2.1")

    implementation("io.coil-kt:coil-compose:2.5.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}
