import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // Reads app/google-services.json (ignored by git) and generates
    // R.string.default_web_client_id for Google sign-in.
    alias(libs.plugins.google.services)
}

// Release signing lives outside the repo, next to the keystore: keystore.properties
// holds storeFile, storePassword, keyAlias and keyPassword. RELEASE_KEYSTORE_PROPERTIES
// points to another copy. Without the file, assembleRelease leaves an unsigned APK
// that no phone installs.
val releaseSigning: Properties? =
    (System.getenv("RELEASE_KEYSTORE_PROPERTIES")
        ?: "${System.getProperty("user.home")}/.android/keys/calendario-sorpresas/keystore.properties")
        .let(::file)
        .takeIf { it.isFile }
        ?.let { source -> Properties().apply { source.inputStream().use(::load) } }
        // A file without storeFile signs nothing, rather than breaking every build.
        ?.takeIf { it.getProperty("storeFile") != null }

// Emulator mode, for screen checks on the Android emulator without the cloud
// project (it holds the couple's real data): -PfirebaseEmulators=true makes the
// debug build also compile src/debug/emulators, which starts Firebase with the
// demo-calendario-sorpresas project and sends Auth, Firestore, Storage and
// Functions to the Local Emulator Suite on the host (10.0.2.2). Only the debug
// source set reads it, so no release build can hold it. See the README.
val firebaseEmulators: Boolean =
    when (val flag = providers.gradleProperty("firebaseEmulators").orNull) {
        null, "false" -> false
        "true" -> true
        else -> error("firebaseEmulators must be true or false, not \"$flag\"")
    }

android {
    namespace = "com.calendariosorpresas.app"
    // The current AndroidX and Compose releases require compiling against API 37.1
    // or later. targetSdk stays at 36: compiling against newer APIs does not opt
    // the app in to their runtime behavior.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.calendariosorpresas.app"
        minSdk {
            version = release(26)
        }
        targetSdk {
            version = release(36)
        }
        // versionCode is major * 10000 + minor * 100 + patch, so every release
        // installs over the one before it.
        versionCode = 10001
        versionName = "1.0.1"
    }

    signingConfigs {
        if (releaseSigning != null) {
            create("release") {
                storeFile = file(releaseSigning.getProperty("storeFile"))
                storePassword = releaseSigning.getProperty("storePassword")
                keyAlias = releaseSigning.getProperty("keyAlias")
                keyPassword = releaseSigning.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 stays off: the app was tested unshrunk, and shrinking needs its
            // own keep rules and its own phone pass.
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    sourceSets {
        getByName("debug") {
            if (firebaseEmulators) {
                // Built-in Kotlin compiles the kotlin directories: src/<set>/java
                // is one by default, but a java directory added here is not.
                kotlin.directories.add("src/debug/emulators/java")
                res.directories.add("src/debug/emulators/res")
                // The debug build has no manifest of its own: this one adds the
                // provider that sets up the emulators and lets 10.0.2.2 take HTTP.
                manifest.srcFile("src/debug/emulators/AndroidManifest.xml")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    // Push notices from the Cloud Functions ("seen" and reactions, front C).
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.storage)
    // The AI callables (prepareIdeas, otherIdeas, quickReplies in functions/ai.js).
    implementation(libs.firebase.functions)
    // Playback of a surprise's video or audio, and video compression before upload.
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.effect)
    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    // The invitation's QR (U3.7): encode-only, no scanner (the partner uses the phone's camera).
    implementation(libs.zxing.core)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}
