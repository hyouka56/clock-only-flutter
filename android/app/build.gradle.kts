plugins {
    id("com.android.application")
}

android {
    namespace = "com.hyouka.clock"
    compileSdk = 36
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    defaultConfig {
        applicationId = "com.hyouka.clock"
        minSdk = 23
        targetSdk = 36
        versionCode = 2
        versionName = "2.0.0"
    }
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = false
        }
    }
}
