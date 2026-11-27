plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.emulajuegos.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.emulajuegos.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"

        // Nombre bajo el icono. La copia de pruebas lo cambia (ver buildTypes.debug).
        manifestPlaceholders["appLabel"] = "EmulaNintendo"

        // Solo arm64-v8a: los nucleos de emulacion (jniLibs) y LibretroDroid se
        // empaquetan unicamente para esta arquitectura (todos los moviles desde 2017).
        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            // Para probar en el movil una copia aparte, con sus propios datos, sin tocar
            // la app real: gradlew assembleDebug -PidSuffix=.pruebas
            val suffix = (project.findProperty("idSuffix") as String?).orEmpty()
            applicationIdSuffix = suffix
            if (suffix.isNotEmpty()) manifestPlaceholders["appLabel"] = "EmulaNintendo PRUEBAS"
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            // Uso personal: se firma con la clave de depuracion para poder
            // instalar el release por cable sin montar un keystore propio.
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

    buildFeatures {
        compose = true
    }

    packaging {
        jniLibs {
            // Los nucleos se cargan por nombre (dlopen de "libmgba_libretro_android.so"):
            // hay que dejarlos extraidos en la carpeta de librerias nativas de la app.
            useLegacyPackaging = true
        }
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // Protocolo para mandar el juego a la tele (compartido con la app de la tele, modulo :tv).
    implementation(project(":tvlink"))

    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    // Motor de emulacion: frontend libretro para Android (GPL-3.0). Carga los
    // nucleos (mGBA, etc.), pinta el video con OpenGL, reproduce el audio y
    // permite serializar el estado de la partida.
    implementation("com.github.Swordfish90:LibretroDroid:0.14.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
