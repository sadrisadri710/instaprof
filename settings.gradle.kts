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
    }
}

rootProject.name = "Profins"

include(":app")
include(":core:designsystem")
include(":core:domain")
include(":core:network")
include(":core:database")
include(":core:data")
include(":core:download")
include(":feature:onboarding")
include(":feature:home")
include(":feature:search")
include(":feature:profile")
include(":feature:favorites")
include(":feature:downloads")
include(":feature:settings")
