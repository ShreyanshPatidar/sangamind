plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.sangamind.heyassistant"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sangamind.heyassistant"
        minSdk = 29
        targetSdk = 35
        // CI passes its run number, so every published build is newer than the last.
        versionCode = (project.findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = "0.1.$versionCode"
        // Phones are arm64. The emulator check builds an x86_64 copy (-Pemulator) so it runs natively.
        ndk { abiFilters += if (project.hasProperty("emulator")) listOf("x86_64") else listOf("arm64-v8a") }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    // One fixed key (from repo secrets, via env) so new versions install over old ones.
    // Without it the build falls back to a throwaway debug key.
    val keystore = System.getenv("HEY_KEYSTORE_FILE")?.let { file(it) }?.takeIf { it.exists() }
    if (keystore != null) {
        signingConfigs.create("fixed") {
            storeFile = keystore
            val pw = System.getenv("HEY_KEY_PASSWORD")?.takeIf { it.isNotEmpty() } ?: System.getenv("HEY_KEY_PASSWORD_SECRET")
            storePassword = pw
            keyAlias = "heyassistant"
            keyPassword = pw
        }
    }

    buildTypes {
        getByName("debug") {
            if (keystore != null) signingConfig = signingConfigs.getByName("fixed")
            // Strip unused code; keep Vosk and JNA, which are called from native code.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    // Model files stay compressed in the APK; the app unpacks them once on first run.
}

dependencies {
    implementation("com.alphacephei:vosk-android:0.3.47@aar")
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    testImplementation("junit:junit:4.13.2")
}
