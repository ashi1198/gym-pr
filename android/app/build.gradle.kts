import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val endpoint = providers.gradleProperty("GYMPR_API_URL")
    .orElse(providers.environmentVariable("GYMPR_API_URL")).orElse("").get()
if (endpoint.isNotEmpty()) {
    val uri = URI(endpoint)
    require(uri.scheme == "https" && uri.host != null && uri.rawAuthority == uri.host &&
        uri.rawPath == "/" && uri.rawQuery == null && uri.rawFragment == null) {
        "GYMPR_API_URL must be an HTTPS origin ending in /"
    }
}

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    doFirst {
        require(endpoint.isNotBlank()) { "A release build requires GYMPR_API_URL" }
    }
}

android {
    namespace = "com.gympr.app"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        buildConfigField("String", "API_URL", "\"$endpoint\"")
        applicationId = "com.gympr.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    // REQUIRED: the app uses icons that aren't in the small default set
    // (FitnessCenter, EmojiEvents, WaterDrop, Leaderboard, ...)
    implementation(libs.androidx.compose.material.icons.extended)

    // Navigation & lifecycle (runtime.compose gives LifecycleEventEffect)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Core & DataStore (login token, workout log, diet log, reminders)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.datastore.preferences)

    // Networking
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-kotlinx-serialization:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // Bundled scanner works without a Play services module download.
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    // QR check-in: draws a gym's QR code for the owner to show/print
    implementation("com.google.zxing:core:3.5.3")

    // Unit testing (local JVM tests under app/src/test/)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.kotlin.test)

    // Instrumentation testing
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}