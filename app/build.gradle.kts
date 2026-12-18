import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val releaseSigningRequired = gradle.startParameter.taskNames.any { task ->
    val lower = task.lowercase()
    lower.contains("assemblerelease") ||
        lower.contains("bundlerelease") ||
        lower.contains("packagerelease") ||
        lower.contains("signrelease")
}

android {
    namespace = "com.primemonir.loader"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.primemonir.loader"
        minSdk = 26
        targetSdk = 35
        versionCode = 103
        versionName = "1.0.3"

        vectorDrawables { useSupportLibrary = true }
        buildConfigField("String", "BUILD_CHANNEL", "\"Universal R8 Audited\"")
        buildConfigField("String", "GITHUB_REPO", "\"primemonir/Prime-Loader\"")
    }

    splits {
        abi { isEnable = false }
        density { isEnable = false }
    }

    signingConfigs {
        create("release") {
            val ksPath = System.getenv("PRIME_KEYSTORE_PATH")?.trim().orEmpty()
            val ksPass = System.getenv("KEYSTORE_PASSWORD")?.trim().orEmpty()
            val kAlias = System.getenv("KEY_ALIAS")?.trim().orEmpty()
            val kPass = System.getenv("KEY_PASSWORD")?.trim().orEmpty()

            if (releaseSigningRequired) {
                if (ksPath.isEmpty() || !File(ksPath).exists() || ksPass.isEmpty() || kAlias.isEmpty() || kPass.isEmpty()) {
                    throw GradleException(
                        "Release build aborted: permanent release signing environment variables " +
                            "(PRIME_KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD) are mandatory. " +
                            "Hard-coded passwords and debug signing fallbacks are disabled."
                    )
                }
            }

            if (ksPath.isNotEmpty() && File(ksPath).exists() && ksPass.isNotEmpty() && kAlias.isNotEmpty() && kPass.isNotEmpty()) {
                storeFile = File(ksPath)
                storePassword = ksPass
                keyAlias = kAlias
                keyPassword = kPass
            }
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
            enableV4Signing = false
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            isJniDebuggable = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.animation.ExperimentalAnimationApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi"
        )
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }

    lint {
        checkReleaseBuilds = true
        abortOnError = false
        warningsAsErrors = false
        xmlReport = true
        htmlReport = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/*.kotlin_module",
                "/META-INF/DEPENDENCIES",
                "/META-INF/NOTICE*",
                "/META-INF/LICENSE*",
                "DebugProbesKt.bin",
                "kotlin-tooling-metadata.json"
            )
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.fragment:fragment-ktx:1.8.4")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.animation:animation")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.github.topjohnwu.libsu:core:6.0.0")

    // Automated Unit & Integration Tests
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("org.json:json:20240303")
}
