plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// The release key is never in this repo.
// On a developer machine: ~/.android/logme-release.jks (alias "logme"), its password in ~/.gradle/gradle.properties
// as logme.release.password. In GitHub Actions: the LOGME_RELEASE_* variables, which .github/workflows/release.yml
// fills from the repository secrets; they win over the files of the machine.
fun releaseSetting(name: String): String? = providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }

val releaseKeystore = file(releaseSetting("LOGME_RELEASE_KEYSTORE") ?: (System.getProperty("user.home") + "/.android/logme-release.jks"))
val releasePassword: String? = releaseSetting("LOGME_RELEASE_STORE_PASSWORD") ?: providers.gradleProperty("logme.release.password").orNull
val releaseKeyAlias: String = releaseSetting("LOGME_RELEASE_KEY_ALIAS") ?: "logme"
val releaseKeyPassword: String? = releaseSetting("LOGME_RELEASE_KEY_PASSWORD") ?: releasePassword

android {
    namespace = "com.nicolastorreio.logme"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.nicolastorreio.logme"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (releasePassword != null && releaseKeystore.exists()) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = releasePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // The build to put on the phone: not debuggable, so screenshots are blocked. No code shrinking
            // (nothing to gain for a personal app, and no keep rules to maintain for SQLCipher and Room).
            isMinifyEnabled = false
            // Android only updates an app signed with the same key: see "Installing" in the README.
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // An emulator Gradle downloads, boots and stops by itself: ./gradlew pixel6Api34DebugAndroidTest
    testOptions {
        managedDevices {
            localDevices {
                create("pixel6Api34") {
                    device = "Pixel 6"
                    apiLevel = 34
                    systemImageSource = "aosp-atd"
                }
            }
        }
    }
}

room3 {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)
    // Declared so the app and its tests run on the same coroutines version.
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.work.testing)
    androidTestImplementation(libs.androidx.room.testing)
}

// Never produce an unsigned or wrongly signed release: stop with what is missing.
tasks.matching { it.name == "packageRelease" }.configureEach {
    doFirst {
        if (!releaseKeystore.exists()) throw GradleException("No release key at $releaseKeystore: see \"Installing\" in the README.")
        if (releasePassword == null) {
            throw GradleException(
                "The release key password is not set (logme.release.password in ~/.gradle/gradle.properties, " +
                    "or LOGME_RELEASE_STORE_PASSWORD): see \"Installing\" in the README.",
            )
        }
    }
}
