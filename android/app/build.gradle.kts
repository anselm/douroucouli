plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "org.hook.sleeplab"
    compileSdk = 35
    defaultConfig { applicationId = "org.hook.sleeplab"; minSdk = 33; targetSdk = 35; ndk { abiFilters += "arm64-v8a" }; versionCode = 9; versionName = "0.9.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    androidResources { noCompress += "task" }
}
dependencies { implementation(project(":ring-ble")); implementation(project(":store")); implementation(project(":audio")); implementation(project(":camera")); implementation(project(":analysis")); implementation(project(":pose")) }
