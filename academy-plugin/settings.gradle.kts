@file:Suppress("UnstableApiUsage")

pluginManagement {
    repositories {
        mavenLocal()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention").version("1.0.0")
    id("com.gradleup.nmcp.settings").version("1.5.0")
    // CNV-20.6 / CNV-21-4 — channel, repositories, workspace catalogue `ws` and
    // JitPack shim are supplied by the shared settings plugin (data below).
    id("education.cccp.build.workspace") version "0.0.57"
}

val globalProps =
    java.util.Properties().also {
        val globalFile = file(System.getProperty("user.home") + "/.gradle/gradle.properties")
        if (globalFile.exists()) it.load(globalFile.inputStream())
    }

// Publishing credentials are required only to publish (ACADEMY-12-0, D-ACADEMY-12-7):
// a bare host (fresh Windows environment, CI) must be able to configure and test
// the build without ~/.gradle/gradle.properties. When absent, nmcp is left
// unconfigured - publishing fails later with a clear message, never at configuration.
val ossrhUsername = globalProps.getProperty("ossrhUsername")
val ossrhPassword = globalProps.getProperty("ossrhPassword")

if (ossrhUsername != null && ossrhPassword != null) {
    nmcpSettings {
        centralPortal {
            username = ossrhUsername
            password = ossrhPassword
            publishingType = "AUTOMATIC"
        }
    }
}

workspaceConventions {
    catalogVersion = "0.0.268"
    jitpackCatalogVersion = "0.0.136"
    jitpackConventionsVersion = "0.0.19"
    projectName = "academy-plugin"
}
