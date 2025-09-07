plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    kotlin("kapt") // ⛔️ 여기엔 hilt 플러그인 넣지 말 것
}

// ✅ Hilt 플러그인은 buildscript classpath에서 가져와 apply로 붙임
apply(plugin = "com.google.dagger.hilt.android")

android {
    namespace = "com.example.myapplication"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.myapplication"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // generic task가 애매할 때 bleOnly를 기본으로 선택
        missingDimensionStrategy("mode", "bleOnly")
    }

    androidResources { noCompress += "tflite" }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        buildConfig = true
        compose = true
        viewBinding = true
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

    // BLE-only / Full 분리
    flavorDimensions += "mode"
    productFlavors {
        create("bleOnly") { dimension = "mode" } // 오늘은 이걸로 실행
        create("full")    { dimension = "mode" }
    }
}

dependencies {
    // --- 공통 ---
    implementation("androidx.navigation:navigation-fragment-ktx:2.7.7")
    implementation("androidx.navigation:navigation-ui-ktx:2.7.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.android.material:material:1.12.0")
    // ✅ MJPEG 인앱 뷰용(우리 샘플이 AppCompatActivity + ViewBinding 기반)
    implementation("androidx.appcompat:appcompat:1.7.0") // ⬅️ 추가

    implementation("androidx.preference:preference-ktx:1.2.1")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)

    // RTSP 스트리밍 (AndroidX Media3)
    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-exoplayer-rtsp:1.3.1")
    implementation("androidx.media3:media3-ui:1.3.1")

    // Hilt 라이브러리(플러그인이 아님)
    implementation("com.google.dagger:hilt-android:2.51")
    kapt("com.google.dagger:hilt-compiler:2.51")

    // --- full 전용(네이티브 .so 들어오는 애들) ---
    add("fullImplementation", "org.opencv:opencv:4.9.0")
    add("fullImplementation", "org.tensorflow:tensorflow-lite:2.10.0")
    add("fullImplementation", "com.github.niqdev:ipcam-view:2.4.1")

    // ✅ bleOnly에서 TFLite 심볼만 제공(APK에는 미포함) — RearCamDetector 컴파일 에러 해결
    add("bleOnlyCompileOnly", "org.tensorflow:tensorflow-lite:2.10.0")

    // (앱 클래스패스용) javapoet 버전 고정 — 플러그인 클래스패스는 루트 build.gradle.kts에서 강제
    constraints {
        implementation("com.squareup:javapoet:1.13.0") {
            because("Hilt AggregateDeps가 canonicalName()을 요구함")
        }
    }
}

// ✅ bleOnly 변형에서만 네이티브 .so를 패키징 제외 (16KB 페이지 이슈 우회)
androidComponents {
    onVariants(selector().withFlavor("mode" to "bleOnly")) { v ->
        v.packaging.jniLibs.excludes.add("**/libopencv_java4.so")
        v.packaging.jniLibs.excludes.add("**/libc++_shared.so")
        v.packaging.jniLibs.excludes.add("**/libImageProc.so")
    }
}
