plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.projectcomvis"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.projectcomvis"
        minSdk = 24 // Minimal Android 7.0 (Wajib untuk CameraX)
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    // --- PENTING: Agar file model .tflite tidak dikompres saat di-build ---
    aaptOptions {
        noCompress("tflite")
    }
}

dependencies {
    // --- Library Bawaan (Tetap Pertahankan) ---
    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.activity)
    implementation(libs.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.ext.junit)
    androidTestImplementation(libs.espresso.core)

    // --- TAMBAHAN UNTUK PROJECT COMVIS (CameraX + YOLO) ---

    // 1. CameraX Dependencies (Untuk fitur Kamera)
    val cameraxVersion = "1.3.0"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    // 2. TensorFlow Lite Dependencies (Untuk Otak AI/YOLO)
    implementation("org.tensorflow:tensorflow-lite:2.13.0")
    implementation("org.tensorflow:tensorflow-lite-support:0.4.4") // Sangat penting untuk proses gambar
    implementation("org.tensorflow:tensorflow-lite-gpu:2.13.0")   // Opsional: untuk performa lebih cepat
    // Tambah ini buat tracking wajah sementara:
    implementation("com.google.mlkit:face-detection:16.1.5")
}