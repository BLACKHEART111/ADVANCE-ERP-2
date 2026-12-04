import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.room)
}

android {
    namespace = "com.pocketdev.advance_erp"
    compileSdk = 37

    val isCommunicationQa = providers.gradleProperty("communicationQa").orNull == "true"
    val isV2Qa = providers.gradleProperty("v2Qa").orNull == "true"

    defaultConfig {
        applicationId = "com.pocketdev.advance_erp2"
        minSdk = 28
        targetSdk = 37
        versionCode = providers.gradleProperty("overrideVersionCode").map { it.toInt() }.orElse(1).get()
        versionName = "1.0"

        // Keep instrumentation installs isolated from stale test APKs on the development phone.
        testApplicationId = if (isCommunicationQa) {
            "com.pocketdev.advance_erp2.communicationqa.test"
        } else {
            "com.pocketdev.advance_erp2.premiumpoqa.test"
        }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val persistentDebugKeystore = file("/data/user/0/ai.antigem/files/home/.signing/advance-erp-debug.keystore")
    signingConfigs {
        getByName("debug") {
            if (persistentDebugKeystore.exists()) {
                storeFile = persistentDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        create("v2") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".v2"
            versionNameSuffix = "-v2"
            matchingFallbacks += listOf("debug")
        }
        create("communicationqa") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".communicationqa"
            matchingFallbacks += listOf("debug")
        }
    }
    testBuildType = when {
        isCommunicationQa -> "communicationqa"
        isV2Qa -> "v2"
        else -> "debug"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures {
        compose = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
        checkTestSources = false
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "kotlinx.coroutines.ExperimentalCoroutinesApi"
        )
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // Core Android & Lifecycle
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Compose BOM & UI
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)

    // Navigation & Hilt Integration
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    // Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Hilt Dependency Injection
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // DataStore Preferences
    implementation(libs.androidx.datastore.preferences)

    // Biometric Authentication (Fingerprint & Face)
    implementation(libs.androidx.biometric)

    // WorkManager
    implementation(libs.androidx.work.runtime.ktx)

    // Coil Image Loading
    implementation(libs.coil.compose)

    // Camera & Barcode Scanning
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    "communicationqaImplementation"(libs.androidx.compose.ui.tooling)
    "communicationqaImplementation"(libs.androidx.compose.ui.test.manifest)
    "v2Implementation"(libs.androidx.compose.ui.tooling)
    "v2Implementation"(libs.androidx.compose.ui.test.manifest)
}
