// ═══ БЛОК: Настройки Gradle-проекта ═══
// Репозитории, откуда берутся плагины и библиотеки, и список модулей (один модуль :app).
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
    }
}
rootProject.name = "CareLink"
include(":app")
