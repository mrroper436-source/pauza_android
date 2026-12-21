plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.pauza.app"
    compileSdk = 35
    defaultConfig { applicationId = "com.pauza.app"; minSdk = 26; targetSdk = 35; versionCode = 11; versionName = "2.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
