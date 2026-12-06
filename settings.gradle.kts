pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)

    repositories {
        google()
        mavenCentral()
        // TorrentStream-Android از jitpack سرو میشه
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "Cinema"

include(":app")
