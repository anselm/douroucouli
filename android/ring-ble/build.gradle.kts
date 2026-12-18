// Android library: holds the Bluetooth connection to the ring and emits readings.
plugins { id("com.android.library"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "org.hook.sleeplab.ringble"
    compileSdk = 35
    defaultConfig { minSdk = 33 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { api(project(":ring-protocol")) }
