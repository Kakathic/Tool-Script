plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.tool.script"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.tool.script"
        minSdk = 24
        targetSdk = 28
        versionCode = providers.gradleProperty("versionCode").map(String::toInt).getOrElse(1)
        // Tên phiên bản tự theo versionCode (số lần chạy workflow), bỏ chữ số cuối rồi tách 3 số: 596 -> 0.5.9, 604 -> 0.6.0, 1000 -> 1.0.0, 1234 -> 1.2.3.
        // Truyền -PversionName=... thì dùng giá trị đó.
        versionName = providers.gradleProperty("versionName").getOrElse(
            providers.gradleProperty("versionCode").map(String::toInt).map { "${it / 1000}.${it / 100 % 10}.${it / 10 % 10}" }.getOrElse("0.0.0"),
        )
        // Thư viện native PTY của Terminal (src/main/cpp/pty.c).
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
        }
    }

    // Giữ bootstrap.7z không nén lại trong APK: đã nén sẵn, và bộ giải 7z cần tua trong tệp.
    androidResources {
        noCompress += "7z"
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
        }
    }

    signingConfigs {
        create("beta") {
            storeFile = file("beta.jks")
            storePassword = "android"
            keyAlias = "beta"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("beta")
        }
        release {
            signingConfig = signingConfigs.getByName("beta")
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    lint {
        disable += setOf("ExpiredTargetSdkVersion", "OldTargetApi")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }

}

// Tắt các dòng "w: ..." (cảnh báo trình biên dịch Kotlin) khi build. Lỗi (e:) vẫn hiện.
kotlin {
    compilerOptions {
        suppressWarnings.set(true)
    }
}

dependencies {
    // AndroidX
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigationevent.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.browser)
    implementation(libs.kotlinx.coroutines.android)

    // Compose + Miuix
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.miuix.ui)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.glass)

    // TOML
    implementation(libs.tomlkt)
    implementation(libs.kotlinx.serialization.core)

    // Backend su
    implementation(libs.libsu.core)

    // Icon tab từ đường dẫn
    implementation(libs.coil.compose)
    implementation(libs.coil.svg)
}
