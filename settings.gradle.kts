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

rootProject.name = "city-services"

include(":app")
include(":core:domain")
include(":core:data")
include(":core:designsystem")
include(":feature:auth")
include(":feature:catalog")
include(":feature:requests")
include(":feature:notifications")
