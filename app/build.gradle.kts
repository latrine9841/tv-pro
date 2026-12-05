import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.tvhelper.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.tvhelper.app"
        minSdk = 26
        targetSdk = 34
        versionCode = (project.findProperty("TVPRO_VERSION_CODE") as String?)?.toIntOrNull() ?: 31
        versionName = (project.findProperty("TVPRO_VERSION_NAME") as String?) ?: "2.6.1"
    }

    flavorDimensions += "device"
    productFlavors {
        create("tv") {
            dimension = "device"
            buildConfigField("boolean", "IS_MOBILE", "false")
        }
        create("mobile") {
            dimension = "device"
            buildConfigField("boolean", "IS_MOBILE", "true")
        }
    }

    signingConfigs {
        create("release") {
            val keystoreFile = rootProject.file("keystore/tvpro-release.jks")
            if (keystoreFile.exists()) {
                storeFile = keystoreFile
                storePassword = System.getenv("TVPRO_KEYSTORE_PASSWORD") ?: "tvpro2026"
                keyAlias = System.getenv("TVPRO_KEY_ALIAS") ?: "tvpro"
                keyPassword = System.getenv("TVPRO_KEY_PASSWORD") ?: "tvpro2026"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseSign = signingConfigs.findByName("release")
            signingConfig = if (releaseSign?.storeFile?.exists() == true) {
                releaseSign
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")

    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Media3 ExoPlayer (HLS / DASH / MP4)
    val media3Version = "1.4.1"
    implementation("androidx.media3:media3-exoplayer:$media3Version")
    implementation("androidx.media3:media3-exoplayer-hls:$media3Version")
    implementation("androidx.media3:media3-exoplayer-dash:$media3Version")
    implementation("androidx.media3:media3-datasource-okhttp:$media3Version")
    implementation("androidx.media3:media3-effect:$media3Version")
    implementation("androidx.media3:media3-ui:$media3Version")

    // Image loading (Channel logos & App icons)
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Networking & Serialization
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Embedded Wi-Fi Web Server & QR Code
    implementation("org.nanohttpd:nanohttpd:2.3.1")
    implementation("com.google.zxing:core:3.5.3")

    // Open-source YouTube stream extractor (direct native ExoPlayer HLS, zero ads)
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation("com.github.TeamNewPipe:NewPipeExtractor:v0.27.0")
}
