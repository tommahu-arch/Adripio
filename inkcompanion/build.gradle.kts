// SPDX-License-Identifier: GPL-3.0-only
// Adripio Ink: companion app that recognizes handwriting for the Adripio keyboard.
// It is a separate app (same signing key) so the keyboard itself never needs the INTERNET permission:
// only this app needs it, to download / update the ML Kit handwriting models.
import java.util.Properties

plugins {
    id("com.android.application")
}

val keystoreProperties = Properties().apply {
    listOf("local/keystore.properties", "keystore.properties")
        .map(rootProject::file)
        .firstOrNull { it.exists() }
        ?.inputStream()?.use(::load)
}

// always the same version as the keyboard, so update checkers like Obtainium see matching versions
val keyboardBuildFile = rootProject.file("app/build.gradle.kts").readText()
fun keyboardVersion(key: String) =
    Regex("""\b$key\s*=\s*"?([^"\s]+)""").find(keyboardBuildFile)!!.groupValues[1]

android {
    namespace = "io.adrip.keyboard.ink"
    compileSdk = 37

    defaultConfig {
        applicationId = "io.adrip.keyboard.ink"
        minSdk = 23
        targetSdk = 37
        versionCode = keyboardVersion("versionCode").toInt()
        versionName = keyboardVersion("versionName")
    }

    signingConfigs {
        if (!keystoreProperties.isEmpty) {
            create("adripio") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
        // spike only: same app without the INTERNET permission, to see whether model downloads work without it
        create("nonet") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".nonet"
            matchingFallbacks += "debug"
        }
        signingConfigs.findByName("adripio")?.let { key -> all { signingConfig = key } }
    }
}

dependencies {
    implementation("com.google.mlkit:digital-ink-recognition:19.0.0")
    implementation("androidx.core:core-ktx:1.17.0")
}
