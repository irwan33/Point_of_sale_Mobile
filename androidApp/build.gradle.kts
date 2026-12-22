plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "com.ubykasir.pos"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.ubykasir.pos"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 1
        versionName = "0.1.0"
    }

    // Signing rilis belum ada (keputusan pemilik no. 5): debug memakai debug keystore bawaan,
    // keystore rilis disimpan di luar repo dan ditambahkan saat rilis pertama.
    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.core)
}

// Nama berkas APK selalu "ubykasir.apk" (debug di apk/debug/, rilis di apk/release/).
// Variant API publik belum punya setter nama berkas; VariantOutputImpl adalah cara yang dipakai AGP sendiri.
androidComponents {
    onVariants { variant ->
        variant.outputs.forEach { output ->
            (output as? com.android.build.api.variant.impl.VariantOutputImpl)?.outputFileName?.set("ubykasir.apk")
        }
    }
}
