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
    val props = java.util.Properties()
    val propsFile = java.io.File(System.getProperty("user.home"), ".gradle/gradle.properties")
    if (propsFile.exists()) {
      propsFile.inputStream().use { props.load(it) }
    }
    username = props.getProperty("mavenCentralUsername") ?: System.getenv("MAVEN_CENTRAL_USERNAME") ?: ""
    password = props.getProperty("mavenCentralPassword") ?: System.getenv("MAVEN_CENTRAL_PASSWORD") ?: ""
  }
}

rootProject.name = "optik"
include("core")
include("processor")
