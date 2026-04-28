plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("kotlin-kapt")
    id("com.google.dagger.hilt.android")
}

android {
    namespace = "com.example.docalyse"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.docalyse"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a") // remove armeabi-v7a, OpenCL only works on arm64
        }

        externalNativeBuild {           // ← moved INSIDE defaultConfig
            cmake {
                arguments += listOf(
                    "-DGGML_OPENCL=ON",
                    "-DGGML_OPENCL_USE_ADRENO_KERNELS=ON",
                    "-DGGML_OPENMP=OFF"
                )
                abiFilters += "arm64-v8a"
            }
        }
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    buildFeatures {
        compose = true
    }

    externalNativeBuild {               // ← this one stays OUTSIDE, just has the path
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    packaging {
        jniLibs {
            excludes += "**/libOpenCL.so" // correct, keep this - system provides it at runtime
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {

    // ─────────────────────────────
    // Core Android
    // ─────────────────────────────
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.2")

    // ─────────────────────────────
    // Compose (stable BOM)
    // ─────────────────────────────
    implementation(platform("androidx.compose:compose-bom:2024.09.02"))

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    androidTestImplementation(platform("androidx.compose:compose-bom:2024.09.02"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")

    // ─────────────────────────────
    // Testing
    // ─────────────────────────────
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")

    // ─────────────────────────────
    // Room (stable + matching)
    // ─────────────────────────────
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")

    // ─────────────────────────────
    // ViewModel
    // ─────────────────────────────
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // ─────────────────────────────
    // Hilt (LATEST stable combo)
    // ─────────────────────────────
    implementation("com.google.dagger:hilt-android:2.51.1")
    kapt("com.google.dagger:hilt-compiler:2.51.1")
    implementation("androidx.hilt:hilt-navigation-compose:1.2.0")

    // ─────────────────────────────
    // PDF
    // ─────────────────────────────
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")

    // ─────────────────────────────
    // OCR (ML Kit)
    // ─────────────────────────────
    implementation("com.google.mlkit:text-recognition:16.0.1")

    // ─────────────────────────────
    // Excel (WORKING VERSION)
    // ─────────────────────────────
    implementation("org.dhatim:fastexcel-reader:0.15.3")

    // ─────────────────────────────
    // Coroutines (PLAY SERVICES)
    // ─────────────────────────────
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")

    // ─────────────────────────────
    // Web scraping
    // ─────────────────────────────
    implementation("org.jsoup:jsoup:1.18.1")
}

// Kapt configuration
kapt {
    correctErrorTypes = true
}