import java.util.Properties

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

    // Keystore rilis di luar repo: ~/.ubykasir/keystore.properties (atau -Pubykasir.signing=<berkas>) berisi
    // storeFile, storePassword, keyAlias, keyPassword. Tanpa berkas itu rilis dibuat tanpa tanda tangan.
    val signingFile = file(
        providers.gradleProperty("ubykasir.signing")
            .orElse("${System.getProperty("user.home")}/.ubykasir/keystore.properties").get(),
    )
    val signing = Properties().apply { if (signingFile.exists()) signingFile.inputStream().use(::load) }
    if (!signing.isEmpty) {
        signingConfigs {
            create("release") {
                storeFile = file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures {
        compose = true
    }

    // Keputusan pemilik: lint vital tidak dijalankan pada build rilis karena crash di alat lint
    // (NoClassDefFoundError AWT saat analisis AndroidManifest.xml di macOS), bukan karena temuan di kode.
    // shortcut: aktifkan lagi (hapus blok ini) setelah AGP/lint versi baru tidak crash.
    lint {
        checkReleaseBuilds = false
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
