// Android library: records an RTSP camera's H.264 video into MP4 files, without re-encoding.
plugins { id("com.android.library"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "org.hook.sleeplab.camera"
    compileSdk = 35
    defaultConfig { minSdk = 33 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { api(project(":rtsp")) }
