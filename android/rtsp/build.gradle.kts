// Pure Kotlin: reads H.264 video from an RTSP camera over one TCP connection. No Android.
plugins { id("org.jetbrains.kotlin.jvm") }
kotlin { jvmToolchain(17) }
dependencies { testImplementation(kotlin("test")) }
tasks.test {
    useJUnitPlatform()
    // The live test runs only when a camera address is given: RTSP_URL=rtsp://… ./gradlew :rtsp:test
    environment("RTSP_URL", System.getenv("RTSP_URL") ?: "")
    outputs.upToDateWhen { false }
    testLogging { showStandardStreams = true }
}
