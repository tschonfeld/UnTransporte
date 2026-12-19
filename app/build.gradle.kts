import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Clave de firma para Google Play: la pone GitHub Actions desde los "secrets" del repositorio.
val claveFirma = rootProject.file("subida.jks")

android {
    namespace = "ar.untransporte"
    compileSdk = 36
    defaultConfig {
        applicationId = "ar.untransporte"
        minSdk = 24
        targetSdk = 36
        // Cada compilación en GitHub sube el número de versión (Play lo exige distinto en cada subida).
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
        versionName = "0.2." + (System.getenv("GITHUB_RUN_NUMBER") ?: "0")
        // Solo procesadores de celular (ARM): saca las versiones para emuladores (x86) y achica el APK a la mitad.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }
    signingConfigs {
        if (claveFirma.exists()) create("play") {
            storeFile = claveFirma
            storePassword = System.getenv("CLAVE_PASS")
            keyAlias = "subida"
            keyPassword = System.getenv("CLAVE_PASS")
        }
    }
    buildTypes {
        release {
            // Quita el código y los recursos que la app no usa.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("play") ?: signingConfigs.getByName("debug")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.09.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")  // ubicación (LocationManagerCompat)
    implementation("org.maplibre.gl:android-sdk:13.8.0")
}
