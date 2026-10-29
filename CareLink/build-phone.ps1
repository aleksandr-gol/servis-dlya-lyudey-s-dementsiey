param([switch]$Install)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot

# Java из Android Studio 2026 новее, чем поддерживает Gradle этого проекта.
# Используем уже установленную Java 21, не меняя системные настройки.
$jdk = Join-Path $env:USERPROFILE '.jdks/jbr-21.0.11'
if (Test-Path "$jdk/bin/java.exe") {
    $env:JAVA_HOME = $jdk
} elseif (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME/bin/java.exe")) {
    throw 'Установите JDK 17 или 21 и задайте JAVA_HOME.'
}
if (-not $env:ANDROID_HOME) {
    $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android/Sdk'
}
$env:GRADLE_USER_HOME = Join-Path (Split-Path $PSScriptRoot -Parent) '.gradle-user'
$tempPath = Join-Path $PSScriptRoot '.build-tmp'
New-Item -ItemType Directory -Force $tempPath | Out-Null
$env:TEMP = $tempPath
$env:TMP = $tempPath
& "$PSScriptRoot/gradlew.bat" :app:assembleDebug --console=plain
if ($LASTEXITCODE -ne 0) { throw 'Сборка завершилась ошибкой. Смотрите сообщение Gradle выше.' }
$apk = Join-Path $PSScriptRoot 'app/build/outputs/apk/debug/app-debug.apk'
Write-Host "APK: $apk"
if ($Install) {
    $adb = Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
    & $adb install -r $apk
    if ($LASTEXITCODE -ne 0) { throw 'Не удалось установить APK. Подключите один телефон и разрешите отладку по USB.' }
    & $adb shell am start -n com.carelink.app/.ui.MainActivity
    if ($LASTEXITCODE -ne 0) { throw 'Не удалось открыть приложение.' }
}
