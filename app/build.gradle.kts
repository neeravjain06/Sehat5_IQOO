import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Release signing comes from the git-ignored keystore.properties (storeFile, storePassword, keyAlias, keyPassword).
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// Grip step in the check: on unless -Psehat5.grip=false.
val grip = providers.gradleProperty("sehat5.grip").orNull != "false"

android {
    namespace = "com.team1032.sehat5"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }  // Compose BOM 2026.12 needs 37.1+
    }

    defaultConfig {
        applicationId = "com.team1032.sehat5"
        minSdk = 28  // MediaPipe tasks-vision 1.4 needs 28 (Android 9)
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        ndk { abiFilters += listOf("arm64-v8a") }
        // Grip is in the check as an experimental, unscored step (its rows stay below the scoring quality until
        // GripTest.VALIDATED, PRD §5.6). -Psehat5.grip=false builds without it.
        buildConfigField("boolean", "GRIP", "$grip")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // Rule 11: R8 can strip classes MediaPipe, Vosk/JNA and SQLCipher reach through JNI, so shrinking
            // is OFF by default. `-Psehat5.shrink=true` turns it on with keep rules for all of them
            // (app/proguard-rules.pro) to measure the APK size option; full-test on a phone before using it.
            val shrink = providers.gradleProperty("sehat5.shrink").orNull == "true"
            isMinifyEnabled = shrink
            isShrinkResources = shrink
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    // HIGH_SAMPLING_RATE_SENSORS is only for grip: release builds get it from src/grip/ when grip is in the check
    // (the default); a -Psehat5.grip=false release doesn't ask for it. Debug builds always have it (src/debug).
    if (grip) {
        sourceSets.getByName("release").manifest.srcFile("src/grip/AndroidManifest.xml")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures { compose = true; buildConfig = true }

    // Old database versions, for the migration test only.
    sourceSets.getByName("androidTest").assets.directories.add("$projectDir/schemas")

    // Models (pose, Vosk) are large and already compressed; keep them stored as-is.
    androidResources { noCompress += listOf("task", "tflite") }

    packaging {
        jniLibs { useLegacyPackaging = false }  // 16 KB page alignment (TECH_STACK §9)
    }
}


ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)  // per-app language (Hindi default) on Android 8 to 12
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.camerax.core)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.mediapipe.tasks.vision)
    // Medicine strip / prescription text, bundled model (works offline; not the play-services variant)
    implementation(libs.mlkit.text)

    // Vosk pulls the desktop JNA jar; Android needs the JNA aar (it carries the .so files).
    implementation(libs.vosk.android) { exclude(group = "net.java.dev.jna") }
    implementation("net.java.dev.jna:jna:${libs.versions.jna.get()}@aar")

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.sqlite)
    implementation(libs.datastore.preferences)
    // WorkManager (P1 reminder) is left out until the reminder is built: it adds ~1 MB and 3 background permissions.

    implementation(libs.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
}
