plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

kotlin {
    android {
        namespace = "app.tinkerspark.freezertracker.shared"
        compileSdk {
            version = release(37) {
                minorApiLevel = 1
            }
        }
        minSdk = 26

        // Unit tests that run on the computer, no emulator needed.
        withHostTest {}
    }

    // The iOS app links this module as a static framework called "Shared".
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            implementation(libs.androidx.activity.compose)
        }
        // commonMain is plain Kotlin only: no Android or Java imports, so it can run on iOS too.
        commonMain.dependencies {
            // api: the app needs the Room types too (it builds the Android database).
            api(libs.androidx.room.runtime)
            api(libs.androidx.lifecycle.viewmodel)
            api(compose.runtime)
            api(compose.foundation)
            api(compose.material3)
            api(compose.ui)
        }
        iosMain.dependencies {
            // SQLite built into the app, so the database behaves the same on every iOS version.
            implementation(libs.androidx.sqlite.bundled)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit)
        }
    }
}

// Room writes each database version's layout here; commit these files, later migrations are checked against them.
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Room generates its code once for each target.
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}

// Lint reads the code that Room's compiler (KSP) generates, so it has to wait for it. Gradle does not
// work this out by itself for this plugin combination, and lint fails with "implicit dependency" without it.
tasks.configureEach {
    if (name.startsWith("lintAnalyze") || name.endsWith("LintModel")) {
        dependsOn(tasks.matching { it.name.startsWith("ksp") && it.name.contains("Android") })
    }
}
