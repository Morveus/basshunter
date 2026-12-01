plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Signature de la variante release : keystore donné par BASSHUNTER_KEYSTORE,
// sinon la clé debug standard d'Android si elle existe.
val keystorePath = System.getenv("BASSHUNTER_KEYSTORE")
    ?: "${System.getProperty("user.home")}/.android/debug.keystore"

android {
    namespace = "io.github.morveus.basshunter"
    compileSdk = 36
    defaultConfig {
        applicationId = "io.github.morveus.basshunter"
        minSdk = 26
        targetSdk = 36
        // versionCode = a*10000 + b*100 + c
        versionCode = 10000
        versionName = "1.0.0"
    }
    signingConfigs {
        create("local") {
            storeFile = file(keystorePath)
            storePassword = System.getenv("BASSHUNTER_STORE_PASSWORD") ?: "android"
            keyAlias = System.getenv("BASSHUNTER_KEY_ALIAS") ?: "androiddebugkey"
            keyPassword = System.getenv("BASSHUNTER_KEY_PASSWORD") ?: "android"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (file(keystorePath).exists()) signingConfig = signingConfigs.getByName("local")
        }
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        abortOnError = true
        // Télécommande Android TV 11 : Retour est une touche, gérée exprès
        // (coupe d'abord le son, puis quitte).
        disable += "GestureBackNavigation"
        // Versions des dépendances figées volontairement.
        disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2025.05.01")
    implementation(bom)
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material3:material3")

    testImplementation("junit:junit:4.13.2")
}
