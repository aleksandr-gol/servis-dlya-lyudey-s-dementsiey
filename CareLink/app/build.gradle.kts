// ═══ БЛОК: Сборка модуля приложения ═══
// minSdk 26 (Android 8.0) — покрывает почти все телефоны пожилых людей.
// Jetpack Compose — интерфейс, Firebase — аккаунты, синхронизация и push,
// WorkManager — фоновая синхронизация напоминаний.
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Плагин Google Services подключается, только если положен app/google-services.json.
// Без файла проект собирается и работает локально без регистрации.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
} else {
    logger.warn("⚠ app/google-services.json не найден — включён локальный режим без Firebase")
}

android {
    namespace = "com.carelink.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.carelink.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "1.5"
        if (providers.gradleProperty("localQa").isPresent) applicationIdSuffix = ".qa"
        testInstrumentationRunner = "com.carelink.app.LocalChecks"
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}

dependencies {
    // Compose
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")

    // Фоновая синхронизация
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Firebase: аккаунты, база, облачные функции, push
    implementation(platform("com.google.firebase:firebase-bom:33.5.1"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-functions")
    implementation("com.google.firebase:firebase-messaging")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
}
