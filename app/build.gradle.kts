plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.compose.compiler)
}

android {
    namespace = "io.github.boulea7.tracespace"
    compileSdk = 35

    defaultConfig {
        applicationId = "io.github.boulea7.tracespace"
        // Vibe Lab cloud rule: minSdk <= 35. 32 is the team-verified floor for
        // PICO Spatial SDK 6.3.x (same BOM used by the cloud-proven sibling apps).
        minSdk = 32
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"

        ndk { abiFilters.add("arm64-v8a") }
        androidResources { noCompress += listOf(".bundle", ".glb", ".ktx", ".usdz") }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            // Vibe Lab signs every release APK with the platform key in the cloud.
            // By default (CI / cloud / plain `./gradlew assembleRelease`) NO signing
            // config is attached, so AGP emits app-release-unsigned.apk and the build
            // never needs a keystore or any secret.
            //
            // Local headset testing only:
            //   ./gradlew assembleRelease -Pvibelab.localDebugSigning=true
            // This signs the release variant with the auto-generated Android debug
            // keystore (signingConfigs.debug), producing app-release.apk that can be
            // `adb install`-ed on a headset. The flag defaults OFF and is never set
            // by .github/workflows/ci.yml or the Vibe Lab cloud build.
            if ((project.findProperty("vibelab.localDebugSigning") as? String)?.toBoolean() == true) {
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }

    // Keep native arm64-v8a .so libraries uncompressed and 16 KB ELF page-aligned
    // (Android 16 / PICO Space Pro / Vibe Lab starter checker enforces p_align >= 0x4000).
    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    compileOptions {
        // Cloud builds run JDK 17; bytecode targets must stay <= 17. 11 is the
        // team-verified safe baseline for the PICO Spatial Compose stack.
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    testOptions {
        unitTests {
            // Core domain tests run on the JVM; the real org.json artifact is added
            // as testImplementation so Android's stub org.json does not throw.
            isReturnDefaultValues = true
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.annotation)
    implementation(libs.androidx.appcompat)
    implementation(platform(libs.spatial.bom))
    implementation(libs.spatial.core)
    implementation(libs.spatial.foundation)
    implementation(libs.spatial.ui.platform)
    implementation(libs.spatial.ui.foundation)
    implementation(libs.spatial.ui.design)
    implementation(libs.spatial.ui.sense)
    implementation(libs.spatial.ui.tracking)

    // Pure-Kotlin domain core unit tests (state machine, geometry, codec, store,
    // practice stats). JUnit4 + real org.json are cached for offline builds.
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}

// Required by PICO Spatial BOM so upstream Compose UI artifacts do not collide with Spatial UI.
configurations.all {
    resolutionStrategy {
        exclude("androidx.compose.ui", "ui")
        exclude("androidx.compose.ui", "ui-graphics")
        exclude("androidx.compose.ui", "ui-text")
        exclude("androidx.compose.foundation", "foundation")
    }
}
