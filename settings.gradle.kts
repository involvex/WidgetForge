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

// NOTE: The Foojay toolchain auto-provisioning plugin was removed on purpose.
// Nothing in this project declares a Java toolchain (no `jvmToolchain {}`),
// so the resolver only added a network failure surface: CI failed resolving
// `org.gradle.toolchains.foojay-resolver-convention:1.0.0` from the plugin portal.
// JDK 21 is provided by `actions/setup-java` (Temurin) instead.

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

rootProject.name = "WidgetForge"

include(":app")
