plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // Sin este plugin @Serializable compila pero falla en ejecución ("Serializer not found")
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "dam2.mmo.ollamachat"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "dam2.mmo.ollamachat"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    // El idioma se cambia DENTRO de la app (ProveedorIdioma). Si Play dividiera el AAB por idioma,
    // el móvil solo descargaría los textos de SU idioma y al elegir otro faltarían.
    // Con enableSplit = false los tres idiomas van siempre en la app.
    bundle {
        language {
            enableSplit = false
        }
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    // MVVM: ViewModel + viewModel() + collectAsStateWithLifecycle()
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // Ktor Client para hablar con Ollama
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.cio)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    // Guardar preferencias (idioma, paleta, modo) entre arranques
    implementation(libs.androidx.datastore.preferences)
    testImplementation(libs.junit)
    // Tests: servidor falso de Ktor + control de corrutinas (setMain, runTest)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// ═══════════════════════════════════════════════════════════════════════════════
// OLLAMA EN localhost
// Dentro del emulador (o de un móvil por USB) "localhost" es el PROPIO dispositivo, no el PC.
// `adb reverse tcp:11434 tcp:11434` crea un túnel: lo que la app envíe a localhost:11434
// del dispositivo sale por el localhost:11434 del PC, donde escucha Ollama.
// Ventaja: Ollama no tiene que abrirse a la red (no hace falta OLLAMA_HOST=0.0.0.0).
//
// Esta tarea lo ejecuta antes de cada compilación (también al pulsar Run en Android Studio).
// isIgnoreExitValue: si no hay dispositivo (o hay varios) adb falla, pero el build sigue
// (los tests de JVM no necesitan dispositivo). Con varios dispositivos: adb -s <serie> reverse ...
// El túnel se pierde al reiniciar el emulador o desconectar el móvil → el siguiente build lo rehace.
// ═══════════════════════════════════════════════════════════════════════════════
val adbReverseOllama = tasks.register<Exec>("adbReverseOllama") {
    group = "ollama"
    description = "Redirige localhost:11434 del dispositivo al Ollama del PC (adb reverse)"
    // Ruta de adb del SDK configurado en local.properties (no depende del PATH)
    executable = androidComponents.sdkComponents.adb.get().asFile.absolutePath
    args("reverse", "tcp:11434", "tcp:11434")
    isIgnoreExitValue = true
}

tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(adbReverseOllama)
}