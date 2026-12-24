import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "it.pino.barbiere"
    compileSdk = 34

    defaultConfig {
        applicationId = "it.pino.barbiere"
        minSdk = 26
        targetSdk = 34
        versionCode = 10
        versionName = "1.8"
    }
    // Chiave dedicata (firma/barbiere-pino.jks, password in keystore.properties, entrambi fuori da git).
    // Debug e release usano la stessa chiave, così una versione si installa sopra l'altra
    // senza perdere i dati (Android rifiuta aggiornamenti firmati con chiavi diverse).
    val fileFirma = rootProject.file("keystore.properties")
    val firma = if (fileFirma.exists()) {
        val p = Properties().apply { fileFirma.inputStream().use { load(it) } }
        signingConfigs.create("pino") {
            storeFile = rootProject.file(p.getProperty("storeFile"))
            storePassword = p.getProperty("storePassword")
            keyAlias = p.getProperty("keyAlias")
            keyPassword = p.getProperty("keyPassword")
        }
    } else null

    buildTypes {
        debug { if (firma != null) signingConfig = firma }
        // Versione di produzione: codice ottimizzato e ridotto (R8), non debuggabile.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (firma != null) signingConfig = firma
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.5")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    // Admin › Accessi: modifica della lista degli abilitati (Gist) con l'API di GitHub
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
}
