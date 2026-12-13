plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // Reads app/google-services.json (ignored by git) and generates
    // R.string.default_web_client_id for Google sign-in.
    alias(libs.plugins.google.services)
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
        versionCode = 1
        versionName = "0.1.0"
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
