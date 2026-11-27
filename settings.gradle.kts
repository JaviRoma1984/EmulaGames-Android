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
// Protocolo compartido entre el movil (emisor) y la app de la tele (receptor).
include(":tvlink")
// App para la tele (Android TV / Google TV): recibe el juego por wifi y lo ensena a pantalla completa.
include(":tv")
