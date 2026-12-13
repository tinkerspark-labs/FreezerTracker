plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release signing: from the environment only (the Release workflow sets these), never from a file in the repository.
// Without them the release build still runs, unsigned.
val releaseKeystore: String? = System.getenv("FREEZERTRACKER_KEYSTORE_FILE")

android {
    namespace = "app.tinkerspark.freezertracker"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "app.tinkerspark.freezertracker"
        minSdk = 26
        targetSdk = 37
        versionCode = 4
        versionName = "1.2.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = file(releaseKeystore)
                storePassword = System.getenv("FREEZERTRACKER_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("FREEZERTRACKER_KEY_ALIAS")
                keyPassword = System.getenv("FREEZERTRACKER_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            optimization {
                enable = false
            }
        }
    }
    // A build for an app store: ./gradlew :app:bundleRelease -Pstore
    if (providers.gradleProperty("store").isPresent) {
        sourceSets.named("debug") { manifest.srcFile("src/store/AndroidManifest.xml") }
        sourceSets.named("release") { manifest.srcFile("src/store/AndroidManifest.xml") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.activity.compose)

    // Room dependencies
    implementation(libs.androidx.room.runtime)

    // Not used directly, but it brings in the test runner: without it the device tests run 0 tests and still "pass".
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}