import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    // KSP generates the Room code (the labs used kapt; KSP does the same job, faster).
    alias(libs.plugins.ksp)
}

// local.properties is never committed (see .gitignore), so the Gemini API key stays off GitHub.
// Add a line to it: GEMINI_API_KEY=your-key-from-Google-AI-Studio
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { stream -> load(stream) }
}

android {
    namespace = "com.example.contacts_phase1"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.contacts_phase1"
        // 26 = Android 8.0; needed for java.time.LocalDate (birthdays) and adaptive icons.
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "2.0"

        // Runs the tests in src/androidTest on a phone or emulator (Lab 6).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // The key and model name become constants in the generated BuildConfig class.
        buildConfigField("String", "GEMINI_API_KEY", "\"${localProperties.getProperty("GEMINI_API_KEY", "")}\"")
        buildConfigField(
            "String",
            "GEMINI_MODEL",
            "\"${localProperties.getProperty("GEMINI_MODEL", "gemini-3.5-flash-lite")}\"",
        )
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
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Jetpack Compose (versions come from the BOM)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.core)
    debugImplementation(libs.androidx.ui.tooling)

    // Room database (Lab 4)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // DataStore keeps the sort order and recent searches
    implementation(libs.androidx.datastore.preferences)

    // Coil shows contact photos
    implementation(libs.coil.compose)

    // Phase 2: JSON messages to and from the Gemini API
    implementation(libs.kotlinx.serialization.json)

    // Phase 2: unit tests in src/test, run on the computer (Lab 6: JUnit 4, Hamcrest, Mockito)
    testImplementation(libs.junit)
    testImplementation(libs.hamcrest)
    testImplementation(libs.mockito.core)
    // Kotlin helpers for Mockito: any() and argumentCaptor() that work with non-null Kotlin types
    testImplementation(libs.mockito.kotlin)

    // Phase 2: instrumented tests in src/androidTest, run on a phone or emulator
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.test.manifest)
}
