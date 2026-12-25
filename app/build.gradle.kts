plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.erraticgalaxy.supermikubros"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.erraticgalaxy.supermikubros"
        minSdk = 24
        targetSdk = 35
        versionCode = 2
        versionName = "0.1.1-prealpha"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Default GitHub repository used for in-app GitHub Releases auto-updates
        buildConfigField("String", "DEFAULT_GITHUB_OWNER", "\"ErraticGalaxy\"")
        buildConfigField("String", "DEFAULT_GITHUB_REPO", "\"super-miku-bros\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Fallback to debug keystore if no release keystore is configured locally
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        buildConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
