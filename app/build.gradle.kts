plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.meriawaaz.tts"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.meriawaaz.tts"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        // Sirf arm64 (99% phones). Chhota APK. Purane phone ke liye
        // "armeabi-v7a" bhi add kar sakte ho.
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Debug key se sign — phone me seedha install ho jayega.
            // Play Store ke liye apna keystore lagana (README dekho).
            signingConfig = signingConfigs.getByName("debug")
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
    // sherpa-onnx AAR (TTS engine + JNI libs). CI isko app/libs me download karta hai.
    implementation(files("libs/sherpa-onnx.aar"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
}
