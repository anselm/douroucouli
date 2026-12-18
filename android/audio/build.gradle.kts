// Android library: records the phone's microphone into a chain of files.
plugins { id("com.android.library"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "org.hook.sleeplab.audio"
    compileSdk = 35
    defaultConfig { minSdk = 33 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
