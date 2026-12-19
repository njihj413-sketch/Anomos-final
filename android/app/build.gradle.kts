plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "mn.anomos.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "mn.anomos.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 6
        versionName = "1.0.5"
        // Вэб хувилбарыг байршуулсан хаяг. Үүнийг заавал өөрийн хаягаар соль.
        buildConfigField("String", "APP_URL", "\"https://YOUR_DOMAIN/anomos/index.html\"")
    }
    // Тогтмол түлхүүрээр гарын үсэг зурна. Ингэснээр шинэ APK-г хуучин дээр нь шинэчилж суулгана.
    signingConfigs {
        create("release") {
            val path = System.getenv("KEYSTORE_PATH")
            if (path != null) {
                storeFile = file(path)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            if (System.getenv("KEYSTORE_PATH") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
}
