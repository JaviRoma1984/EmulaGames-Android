// App para la tele (Android TV / Google TV, p. ej. una Xiaomi Mi Box): recibe el juego que manda el
// movil por la red wifi y lo ensena a pantalla completa. Sin Compose: es solo una pantalla.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.emulajuegos.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.emulajuegos.tv"
        // Android 8.0: lo que lleva una Mi Box S de fabrica. Hace falta para pintar con
        // lockHardwareCanvas (rapido) en vez de por software.
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Uso personal: se firma con la clave de depuracion para poder instalarla por red sin montar un keystore.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }
}

dependencies {
    implementation(project(":tvlink"))
}
