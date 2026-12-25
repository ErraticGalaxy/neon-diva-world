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
        versionCode = 20
        versionName = "0.8.0-prealpha"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Public GitHub repository used for in-app GitHub Releases auto-updates
        buildConfigField("String", "DEFAULT_GITHUB_OWNER", "\"ErraticGalaxy\"")
        buildConfigField("String", "DEFAULT_GITHUB_REPO", "\"super-miku-bros\"")
    }

    signingConfigs {
        // Consistent dev/pre-alpha signing key so GitHub Actions builds can auto-update over each other seamlessly
        getByName("debug") {
            storeFile = file("dev-alpha.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
            it.systemProperty("robolectric.dependency.repo.id", "gcs")
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("com.google.android.gms:play-services-ads:23.5.0")
    implementation("com.android.billingclient:billing-ktx:7.1.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    testImplementation("org.robolectric:robolectric:4.13")
}
