import java.io.File
import java.util.Properties

val packageCredentials = Properties().apply {
    listOf(
        File(rootDir, "github.properties"),
        File(System.getProperty("user.home"), ".config/oneui-design/github.properties"),
        File(System.getProperty("user.home"), ".config/kairo/github.properties"),
        File(System.getProperty("user.home"), ".config/twidget/github.properties"),
    ).firstOrNull { it.isFile }?.inputStream()?.use { load(it) }
}

val ghPackagesUser: String =
    System.getenv("GH_PACKAGES_USER")
        ?: System.getenv("GH_USERNAME")
        ?: packageCredentials.getProperty("ghUsername", "")

val ghPackagesToken: String =
    System.getenv("GH_PACKAGES_TOKEN")
        ?: System.getenv("GH_ACCESS_TOKEN")
        ?: packageCredentials.getProperty("ghAccessToken", "")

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
        mavenLocal()
        mavenCentral()
        maven("https://jitpack.io")
        maven("https://maven.pkg.github.com/tribalfs/*") {
            credentials {
                username = ghPackagesUser
                password = ghPackagesToken
            }
        }
    }
}

rootProject.name = "Payload"
include(":app")

includeBuild("/home/mikey/Downloads/personal-repos/OneUIDesignUpdated") {
    dependencySubstitution {
        substitute(module("oneui-design-9.5:oneui-compose")).using(project(":oneui-compose"))
        substitute(module("oneui-design-9.5:oneui-design")).using(project(":oneui-design"))
    }
}
