import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.reapr.kotlin.android)
    alias(libs.plugins.reapr.compose.compiler)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.fearmikey.rf_reapr"
    compileSdk = 35
    // Pinned so F-Droid builds the native iperf3 library with the exact same NDK (reproducible builds).
    ndkVersion = "27.0.12077973"

    defaultConfig {
        applicationId = "com.fearmikey.rf_reapr"
        minSdk = 26
        targetSdk = 35
        versionCode = 26
        versionName = "1.7.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
        externalNativeBuild {
            cmake {
                cppFlags += "-std=c++17"
                arguments += "-DANDROID_STL=c++_shared"
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-DEBUG"
        }
        release {
            vcsInfo {
                include = false
            }

            val keystoreProperties = Properties()
            val keystorePropertiesFile = rootProject.file("local.properties")
            if (keystorePropertiesFile.exists()) {
                keystorePropertiesFile.inputStream().use { stream ->
                    keystoreProperties.load(stream)
                }
            }

            if (keystoreProperties.containsKey("KEYSTORE_PATH")) {
                signingConfig = signingConfigs.create("release") {
                    storeFile = file(keystoreProperties["KEYSTORE_PATH"] as String)
                    storePassword = keystoreProperties["KEYSTORE_PASSWORD"] as String
                    keyAlias = keystoreProperties["KEY_ALIAS"] as String
                    keyPassword = keystoreProperties["KEY_PASSWORD"] as String
                }
            }

            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    dependenciesInfo {
        // F-Droid: don't embed the Google-encrypted dependency metadata blob in the APK/AAB signing block.
        includeInApk = false
        includeInBundle = false
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    externalNativeBuild {
        cmake {
            path("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
    }
    sourceSets {
        // Exported Room schemas are packaged into instrumented tests so MigrationTestHelper
        // can build each historical database version.
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }
}

ksp {
    // Every database version's schema is checked into app/schemas/ so migrations can be
    // written against (and tested from) the exact shape users have on their devices.
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    jvmToolchain(17)
}

// Reproducible builds (F-Droid): R8's rewriting of the library ART/baseline profile depends on
// the build machine's CPU count (2-core and 20-core builds produced different
// assets/dexopt/baseline.prof from identical dex), so F-Droid could not verify the release APK.
// AGP 8.7 has no switch for just that step, so ART profile generation is disabled entirely.
tasks.whenTaskAdded {
    if (name.contains("ArtProfile")) {
        enabled = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.navigation.compose)
    implementation("androidx.compose.material:material-icons-extended")
    
    // Coroutines
    implementation(libs.kotlinx.coroutines.android)
    
    // Networking
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    // Optional database encryption (Settings). SQLCipher Community Edition, BSD-style license,
    // resolved from Maven Central; its native library is only loaded when encryption is on.
    implementation(libs.sqlcipher.android)

    // Storage Access Framework helpers (used by the HID Injector's USB drive support)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.exifinterface)

    // WorkManager
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.lifecycle.process)

    // Baseline Profile support (consumes a generated baseline profile if/when one is added)
    implementation(libs.androidx.profileinstaller)

    // CameraX
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.extensions)

    // UI Utilities
    implementation(libs.coil.compose)
    implementation(libs.accompanist.permissions)
    implementation(libs.poi.ooxml)
    implementation(libs.jtransforms)
    implementation(libs.snmp4j)

    constraints {
        // Instrumented tests must run with the app's own library versions, and Room's
        // MigrationTestHelper (room-testing 2.8) needs kotlinx-serialization 1.8+. Lifecycle
        // alone resolves 1.7.3, which made every migration test fail with AbstractMethodError.
        implementation("org.jetbrains.kotlinx:kotlinx-serialization-core:1.8.1") {
            because("room-testing 2.8.4 is compiled against kotlinx-serialization 1.8.1")
        }
    }

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
}