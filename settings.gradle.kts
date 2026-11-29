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

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

// This project is deliberately self-contained: no shared design-system module, no build-logic,
// no convention plugins. Each app in the suite is isolated, so redundancy between them is accepted
// rather than factored out into a dependency none of them would then be free of.
rootProject.name = "Do-day"
include(":app")

// The one exception to the note above, and Olda bent his own "one app module" rule for it on
// 29 November: a test-only module whose single job is generating the baseline profile. It ships
// nothing — no code of it reaches the installed APK — and nothing else may join it. Not a
// design-system module, not build-logic, not convention plugins.
include(":baselineprofile")
