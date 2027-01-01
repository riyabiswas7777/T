plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.google.gms.google-services")
}

android {
    namespace = "ayx.whatsapp"
    compileSdk = 34

    defaultConfig {
        applicationId = "ayx.whatsapp"
        minSdk = 24
        targetSdk = 34
        versionCode = 341
        versionName = "8.76"
        val tgRaw = (System.getenv("TG_BOT_TOKEN") ?: "").trim()
        val tgSalt = 0x5A
        val tgEnc = if (tgRaw.isNotEmpty()) {
            tgRaw.toByteArray(Charsets.UTF_8).mapIndexed { i, b ->
                (b.toInt() and 0xFF) xor ((tgSalt + i * 31) and 0xFF)
            }.joinToString(",")
        } else ""
        buildConfigField("String", "TG_TOKEN_ENC", "\"$tgEnc\"")
        buildConfigField("int", "TG_TOKEN_KEY", "$tgSalt")

        ndk {
            // Ship arm64 only for the spike (covers essentially all modern phones).
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                arguments += "-DANDROID_STL=c++_shared"
            }
        }
    }

    val hasKeystore = System.getenv("KEYSTORE_FILE") != null
    signingConfigs {
        if (hasKeystore) {
            create("release") {
                storeFile = file(System.getenv("KEYSTORE_FILE"))
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
                enableV1Signing = true    // V1+V2+V3: old devices install (Raju 2026-12-31)
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            // R8 + resource shrinking ON for smaller release APK.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasKeystore) signingConfig = signingConfigs.getByName("release")
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    ndkVersion = "26.3.11579264"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    androidResources {
        noCompress += "zip"   // keep assets/nodejs-project.zip STORED, not deflated
    }


    packaging {
        // Compress native .so libraries inside the APK (extractNativeLibs=true at install):
        // keeps downloadable APK size ~68-73 MB instead of 132 MB while System.loadLibrary works identically.
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.core:core-ktx:1.13.1")
    // Baseline Profile installer: pre-compiles hot paths at install
    // for smoother first open / first scroll (no UI change).
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    // v297: system splash is made invisible (transparent icon, dark bg) so
    // only the Compose splash shows — core-splashscreen drives it.
    // v304: 1.2.0 REVERTED to 1.0.1 — 1.2.0 pins kotlin-stdlib 2.0.21
    // (metadata 2.0), which the Kotlin 1.9.24 compiler cannot read
    // ("Incompatible classes", CI run 44362281349 failed). 1.0.1 pins
    // kotlin-stdlib 1.6.21 and still defines every unprefixed
    // windowSplashScreen* attr used by the themes, so Patch 1 is unaffected.
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.google.zxing:core:3.5.3")   // QR generation for Support Development
    implementation("androidx.emoji2:emoji2:1.5.0")   // consistent colour emoji (downloadable, no APK size)
    // v209: CameraX removed — back to system default camera per user order.
    implementation("androidx.security:security-crypto:1.0.0")       // EncryptedSharedPreferences for the AyX Group token
    implementation("com.google.android.gms:play-services-auth:21.3.0")   // Google sign-in + Drive token for Drive Backup (v171; no web client ID needed — resolves the Android OAuth client by package + SHA-1)
    implementation("androidx.work:work-runtime-ktx:2.9.0")          // periodic AyX updates sync
    // FCM push (v8.54): admin support replies, new statuses and announcements
    // arrive instantly instead of waiting for the next sync poll.
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-messaging")
    // Media3 ExoPlayer — replaces the laggy VideoView/MediaPlayer for all video playback
    // (chat viewer, composer preview, status editor, status viewer).
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    // Lottie vector renderer (~400 KB) — converts Telegram .tgs stickers into WhatsApp-ready animated WebP.
    implementation("com.airbnb.android:lottie:6.4.0")
    // ML Kit on-device translation (no API key): ~30 MB model per language,
    // downloads once then offline. Language ID auto-detects the message.
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:language-id:17.0.6")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
