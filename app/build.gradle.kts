plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    id("org.jetbrains.kotlin.kapt")
}

android {
    namespace = "com.example.intra"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.intra"
        minSdk = 21
        targetSdk = 35
        versionCode = 6
        versionName = "3.8.6"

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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }
    
    // Lint settings to prevent fatal errors during release build
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    
    // Fix for: InvalidFragmentVersionForActivityResult
    implementation("androidx.fragment:fragment-ktx:1.5.0")

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)

}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.11.0")

    // ... (पहले से मौजूद dependencies)
    //Sabse pehle image load karne ke liye Coil library add karni hogi. Ye wahi library hai jo automatic caching karegi
    implementation("io.coil-kt:coil-compose:2.4.0")
    // 🔥 YE ADD KARO: Video Thumbnails ke liye (Version same hona chahiye)
    implementation("io.coil-kt:coil-video:2.4.0")



    // Networking (Retrofit for POST /upload, OkHttp for WebSocket)
    implementation("com.squareup.okhttp3:okhttp:4.11.0") // तुमने यह जोड़ दिया है, इसे रहने दें।
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")

    // Kotlin Coroutines (Async operations के लिए)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Compose: Lifecycle ViewModel
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2")

    // Compose: Material Icons
    implementation("androidx.compose.material:material-icons-extended")
    // 🌐 QR Code Generator (for WebDrop QR & Pairing)
    implementation("com.google.zxing:core:3.5.3")
    // 🌐 SMB Network Sharing Client Library
    implementation("eu.agno3.jcifs:jcifs-ng:2.1.10")
    // 📞 WebRTC Library (16 KB page-size aligned for Android 15/16)
    // Deprecated: com.mesibo.api:webrtc:1.0.5 (4 KB alignment only, fails 16 KB Play Store check)
    // implementation("com.mesibo.api:webrtc:1.0.5")
    implementation("io.getstream:stream-webrtc-android:1.3.10")

    // Video Player (Media3 ExoPlayer)
    implementation("androidx.media3:media3-exoplayer:1.2.0")
    implementation("androidx.media3:media3-exoplayer-hls:1.2.0")
    implementation("androidx.media3:media3-exoplayer-dash:1.2.0")
    implementation("androidx.media3:media3-ui:1.2.0")
    implementation("androidx.media3:media3-common:1.2.0")

    //gps
    implementation("com.google.android.gms:play-services-location:21.2.0")

    // ... (बाकी libs.androidx.core.ktx, etc.)
    val room_version = "2.6.1"
    // Room Libraries
    implementation("androidx.room:room-runtime:$room_version")
    kapt("androidx.room:room-compiler:$room_version") // Note: kapt use karna
    implementation("androidx.room:room-ktx:$room_version") // Coroutines support

}
