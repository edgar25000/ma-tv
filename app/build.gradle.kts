plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Numéro de version = numéro de fabrication GitHub (augmente à chaque envoi)
val buildNumber = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "fr.colombain.matv"
    compileSdk = 35

    defaultConfig {
        applicationId = "fr.colombain.matv"
        minSdk = 24
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.9.$buildNumber"
    }

    // Clé de signature fixe : indispensable pour installer les mises à jour par-dessus
    signingConfigs {
        create("release") {
            storeFile = file("matv.jks")
            storePassword = "matv-perso"
            keyAlias = "matv"
            keyPassword = "matv-perso"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // Lecteur vidéo de Google (Media3) : uniquement les morceaux utiles
    val media3 = "1.5.1"
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-exoplayer-rtsp:$media3")   // chaînes Freebox (Multiposte)
    implementation("androidx.media3:media3-ui:$media3")
}
