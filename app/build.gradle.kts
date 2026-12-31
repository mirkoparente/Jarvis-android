import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// la firma sta fuori dal progetto e non va mai su GitHub: senza quella chiave gli amici non possono aggiornare l'app
val firma = Properties().apply { rootProject.file("../jarvis-firma/firma.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }

android {
    namespace = "it.jarvis.telefono"
    compileSdk = 36
    defaultConfig {
        applicationId = "it.jarvis.telefono"
        minSdk = 31
        targetSdk = 36
        versionCode = 7
        versionName = "1.6"
        manifestPlaceholders["nome"] = "Jarvis"
        ndk { abiFilters += "arm64-v8a" }
    }
    signingConfigs { if (firma.isNotEmpty()) create("amici") { storeFile = rootProject.file("../jarvis-firma/" + firma.getProperty("file")); storePassword = firma.getProperty("password")
        keyAlias = firma.getProperty("alias"); keyPassword = firma.getProperty("password") } }
    buildTypes {
        release { isMinifyEnabled = false; signingConfig = signingConfigs.findByName("amici") }
        // uguale a quella degli amici, ma si installa accanto a quella vera: per provare il primo avvio
        create("prova") { initWith(getByName("release")); applicationIdSuffix = ".prova"; manifestPlaceholders["nome"] = "Jarvis prova"; matchingFallbacks += "release" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    packaging { jniLibs { useLegacyPackaging = true; pickFirsts += "**/libc++_shared.so" } }
    androidResources { noCompress += listOf("mdl", "fst", "int", "ie", "dubm", "mat") }
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(files("libs/sherpa-onnx.aar"))                              // da voce a testo (Parakeet)
    implementation("com.alphacephei:vosk-android:0.3.75@aar")                  // parola di risveglio
    implementation("net.java.dev.jna:jna:5.18.1@aar")
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")      // Gemma sul telefono
    testImplementation("junit:junit:4.13.2")
}
