pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "sleeplab-android"
include(":app", ":ring-protocol", ":ring-ble", ":store", ":audio", ":rtsp", ":camera", ":analysis", ":pose")
