// Android library: finds a person's body landmarks in a picture, with Google's MediaPipe.
// This is the app's one third-party library; nothing else in the app sees its types.
plugins { id("com.android.library"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "org.hook.sleeplab.pose"
    compileSdk = 35
    defaultConfig { minSdk = 33 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    androidResources { noCompress += "task" }
}
dependencies { implementation("com.google.mediapipe:tasks-vision:1.4.0") }

// The model is not kept in git. `node tools/fetch-models.mjs` in the repo root fetches it into models/.
val model = rootProject.file("../models/pose_landmarker_full.task")
val copyModel = tasks.register<Copy>("copyPoseModel") {
    doFirst { if (!model.exists()) throw GradleException("Missing ${model.path}. Run `node tools/fetch-models.mjs` in the repository root.") }
    from(model); into(layout.projectDirectory.dir("src/main/assets"))
}
tasks.named("preBuild") { dependsOn(copyModel) }
