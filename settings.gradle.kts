pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google(); mavenCentral()
        // só o motor de emulação vem daqui
        maven("https://jitpack.io") { content { includeGroup("com.github.Swordfish90") } }
    }
}
rootProject.name = "RetroTV"
include(":app")
