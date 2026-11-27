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
        // LibretroDroid (el "frontend" libretro para Android que carga los
        // nucleos de emulacion) solo se publica en JitPack. El filtro hace que
        // JitPack se use unicamente para ese grupo y para nada mas.
        maven {
            url = uri("https://jitpack.io")
            content { includeGroup("com.github.Swordfish90") }
        }
    }
}
rootProject.name = "EmulaNintendo-Android"
include(":app")
