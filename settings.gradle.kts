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

rootProject.name = "XiaoxiongBrowser"
include(":app")
include(":core:dsl")
include(":core:selector")
include(":core:recording")
include(":core:runtime")
include(":core:storage")
include(":data:model")
include(":data:http")
include(":data:parse")
