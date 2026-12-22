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
include(":modules:text-expander")
include(":modules:date-time")
include(":modules:case-converter")
include(":modules:calculator")
include(":modules:word-counter")
include(":modules:kaomoji")
include(":modules:fancy-text")
include(":modules:define")
include(":modules:spammer")
include(":modules:hi-there")
