pluginManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/") // Espejo oficial de Maven Central.
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/") // Espejo oficial de Maven Central.
        mavenCentral()
    }
}
rootProject.name = "Criba"
include(":app")
