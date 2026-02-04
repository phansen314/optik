pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
  id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
  id("com.gradleup.nmcp.settings") version "1.4.4"
}

nmcpSettings {
  centralPortal {
    username = System.getenv("MAVEN_CENTRAL_USERNAME") ?: ""
    password = System.getenv("MAVEN_CENTRAL_PASSWORD") ?: ""
  }
}

rootProject.name = "optik"
include("core")
include("processor")
