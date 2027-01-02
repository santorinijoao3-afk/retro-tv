plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    // não vai para a Play Store: o aviso de versão antiga não se aplica
    lint { disable += "ExpiredTargetSdkVersion" }
    namespace = "com.retrotv.app"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "com.retrotv.app"
        minSdk = 24
        // 29 = pede acesso às pastas pela janelinha simples (Permitir/Negar): funciona no Fire TV Stick,
        // que não tem a tela "acesso a todos os arquivos"
        targetSdk = 29
        versionCode = 10
        versionName = "1.1.6"
        // endereço do arquivinho da atualização (GitHub Releases); vazio = atualização desligada
        // versão pública (GitHub): sem controle ligado, o guia mostra um controle Xbox
        buildConfigField("boolean", "PUBLICA", "${project.findProperty("publica") ?: "false"}")
        buildConfigField("String", "ATUALIZACAO", "\"${project.findProperty("atualizacao") ?: ""}\"")
    }
    // um APK por tipo de aparelho: armeabi-v7a = TV TCL (só 32 bits), x86 = simulador.
    // Os emuladores (o de arcade tem 58 MB) ficam sem compactar dentro do APK: a TV não precisa extrair cópia.
    splits { abi { isEnable = true; reset(); include("armeabi-v7a", "x86"); isUniversalApk = false } }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "regras.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
}

dependencies {
    // jogos compactados em .7z
    implementation("org.apache.commons:commons-compress:1.27.1")
    implementation("org.tukaani:xz:1.10")
    // código QR do "Controle virtual"
    implementation("com.google.zxing:core:3.5.3")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.profileinstaller:profileinstaller:1.4.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("io.coil-kt.coil3:coil-compose:3.7.0")
    // motor que roda os núcleos do RetroArch dentro do app (GPL-3.0)
    implementation("com.github.Swordfish90:LibretroDroid:0.14.0")
}
