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

rootProject.name = "Pastaboard"
include(":app")
include(":module-api")
include(":modules:share-pastaboard")
include(":modules:styler")
include(":modules:styler-advanced")
