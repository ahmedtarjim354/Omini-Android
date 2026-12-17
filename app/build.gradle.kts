plugins {
    id("com.android.application")
}

android {
    namespace = "com.omini.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.omini.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "5.0.0"
    }

    // Same signing key for every build, so updates install over the old app.
    val keystore = file("omini.p12")
    if (keystore.exists()) {
        signingConfigs.getByName("debug") {
            storeFile = keystore
            storeType = "PKCS12"
            storePassword = "android"
            keyAlias = "omini"
            keyPassword = "android"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
