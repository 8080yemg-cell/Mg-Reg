android {
    namespace = "com.mg.reg"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mg.reg"
        minSdk = 21
        targetSdk = 35
        versionCode = 130
        versionName = "0.13.0"
    }

    signingConfigs {
        create("release") {
            val storeFilePath = System.getenv("KEYSTORE_PATH") ?: "release-keystore.jks"
            storeFile = file(storeFilePath)
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
            keyAlias = System.getenv("KEY_ALIAS") ?: ""
            keyPassword = System.getenv("KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            // Optional: remove this line if you prefer Gradle's default debug keystore
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
