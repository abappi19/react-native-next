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
    repositories {
        google()
        mavenCentral()
    }
    versionCatalogs {
        create("libs") { from(files("../gradle/libs.versions.toml")) }
    }
}

rootProject.name = "inlayer-example"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
include(":shared", ":androidApp")

// Use the library from this repository, the way an app would use the published artifact.
includeBuild("..") {
    dependencySubstitution {
        substitute(module("dev.axonpack:inlayer")).using(project(":inlayer"))
    }
}
