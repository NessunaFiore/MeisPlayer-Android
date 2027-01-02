import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.chaquo.python")
}

// Valores que no se publican: local.properties está fuera de Git.
val local = Properties().apply { rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }

android {
    testOptions { unitTests.isReturnDefaultValues = true }
    namespace = "com.nessunafiore.meisplayer"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.nessunafiore.meisplayer"
        minSdk = 24
        targetSdk = 37
        versionCode = 28
        versionName = "3.0.0"
        manifestPlaceholders["appLabel"] = "@string/app_name"
        manifestPlaceholders["appScheme"] = "meisplayer"
        buildConfigField("boolean", "BETA", "false")
        buildConfigField("int", "PORT_SHIFT", "0")
        buildConfigField("String", "APP_SCHEME", "\"meisplayer\"")
        // meis.syncServer in local.properties points a development build at `wrangler dev`.
        buildConfigField("String", "SYNC_SERVER", "\"${local.getProperty("meis.syncServer", "https://meisplayer-party.raiversawada.workers.dev")}\"")
        buildConfigField("String", "YOUTUBE_WEB_KEY", "\"${local.getProperty("meis.youtubeWebKey", "")}\"")

        // Solo ARM de 64 bits y x86_64 (emulador): Python embebido pesa por cada arquitectura.
        ndk { abiFilters.addAll(listOf("arm64-v8a", "x86_64")) }
    }

    buildTypes {
        // La APK que se instala: Compose en modo depurable va varias veces más lento (se nota mucho en BlueStacks).
        debug { isDebuggable = false }
        create("beta") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".beta"
            versionNameSuffix = "-beta"
            manifestPlaceholders["appLabel"] = "MeisPlayer Beta"
            // Propio: con las dos instaladas, Spotify debe volver a la que inició la conexión.
            manifestPlaceholders["appScheme"] = "meisplayerbeta"
            buildConfigField("boolean", "BETA", "true")
            // Los mismos puertos que la beta de PC (`channel.rs`).
            buildConfigField("int", "PORT_SHIFT", "10")
            buildConfigField("String", "APP_SCHEME", "\"meisplayerbeta\"")
            matchingFallbacks += listOf("debug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    lint { checkReleaseBuilds = false }
    buildFeatures { compose = true; buildConfig = true }
    androidResources { localeFilters += listOf("es", "en", "pt", "it") }
}

chaquopy {
    defaultConfig {
        version = "3.11"
        // Without it, Chaquopy looks for Python 3.11 on this machine.
        local.getProperty("meis.python")?.let { buildPython(it) }
        pip {
            install("yt-dlp")
            install("mutagen")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.02.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.documentfile:documentfile:1.0.0")

    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.squareup.okhttp3:okhttp:5.5.1")

    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-session:1.3.1")
    implementation("androidx.media3:media3-datasource:1.3.1")
    implementation("androidx.media3:media3-database:1.3.1")

    implementation("androidx.palette:palette-ktx:1.0.0")
    // Lector de QR de Google: no pide permiso de cámara.
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
    // Solo para dibujar el QR de la party.
    implementation("com.google.zxing:core:3.5.3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20160810")
    debugImplementation("androidx.compose.ui:ui-tooling")
}

tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompile> {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_11) }
}
