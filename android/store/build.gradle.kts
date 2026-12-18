// Pure Kotlin: the only module that writes night folders. Plain files, readable for decades.
plugins { id("org.jetbrains.kotlin.jvm") }
kotlin { jvmToolchain(17) }
dependencies { api(project(":ring-protocol")); testImplementation(kotlin("test")) }
tasks.test { useJUnitPlatform() }
