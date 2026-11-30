pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "blackjack-counter-android"
include(":app")
include(":shared")

// The desktop app (Windows/macOS) is opt-in: set countingEdge.desktop=true in
// ~/.gradle/gradle.properties or pass -PcountingEdge.desktop=true. Off by default so an
// Android build (and F-Droid's, which builds from subdir app) never resolves Compose
// Desktop or skiko dependencies.
if (providers.gradleProperty("countingEdge.desktop").orNull.toBoolean()) {
    include(":desktop")
}
