import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// URL API awal: API produksi SMKN 2 Subang di Cloudflare Workers.
// Untuk uji lokal, ubah lewat gradle property, contoh emulator:
//   ./gradlew assembleDebug -PapiBaseUrl=http://10.0.2.2:8787
// atau ubah di layar Pengaturan Server di dalam aplikasi.
val apiBaseUrl = (project.findProperty("apiBaseUrl") as String?)
    ?: "https://absensi-taruna-api.absensi-taruna-smkn2-subang.workers.dev"

android {
    namespace = "id.sch.smkn2subang.absensi"
    compileSdk = 35

    defaultConfig {
        applicationId = "id.sch.smkn2subang.absensi"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "0.4.0"
        buildConfigField("String", "API_BASE_URL", "\"$apiBaseUrl\"")
    }

    // Signing release. Kredensial dibaca dari file lokal release-credentials.txt
    // (tidak ikut VCS maupun zip). Kalau filenya hilang, build release akan
    // gagal dengan pesan jelas, bukan diam-diam menghasilkan APK unsigned.
    signingConfigs {
        create("release") {
            val creds = Properties()
            val credsFile = file("release-credentials.txt")
            if (credsFile.exists()) {
                credsFile.inputStream().use { creds.load(it) }
            }
            storeFile = file("release.keystore")
            storePassword = creds.getProperty("storePassword")
            keyAlias = creds.getProperty("keyAlias", "release")
            keyPassword = creds.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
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
    // Versi dipilih konservatif dan sezaman (akhir 2024) agar saling
    // kompatibel dengan AGP 8.7.3, Kotlin 2.0.21, dan compileSdk 35.
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Siklus hidup + coroutine untuk kerja async (lokasi, kamera, jaringan).
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // GPS asli (Fused Location Provider).
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // Kamera depan asli untuk selfie langsung (tanpa galeri).
    val cameraXVersion = "1.4.1"
    implementation("androidx.camera:camera-core:$cameraXVersion")
    implementation("androidx.camera:camera-camera2:$cameraXVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraXVersion")
    implementation("androidx.camera:camera-view:$cameraXVersion")
    // Membaca orientasi EXIF agar selfie tidak miring setelah dikompres.
    implementation("androidx.exifinterface:exifinterface:1.3.7")

    // Penyimpanan sesi/pengaturan; token dienkripsi Android Keystore.
    implementation("androidx.datastore:datastore-preferences:1.1.1")
}
