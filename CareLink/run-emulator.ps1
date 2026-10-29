param([switch]$SkipBuild)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$sdk = Join-Path $env:LOCALAPPDATA 'Android/Sdk'
$sdk = (New-Object -ComObject Scripting.FileSystemObject).GetFolder($sdk).ShortPath
$env:ANDROID_HOME = $sdk
$env:ANDROID_AVD_HOME = Join-Path $env:PUBLIC 'CareLink-avd'
$adb = Join-Path $sdk 'platform-tools/adb.exe'
$emulator = Join-Path $sdk 'emulator/emulator.exe'
$avd = 'CareLink_API_35'
$serial = 'emulator-5554'
if (-not (Test-Path $emulator)) { throw 'Android Emulator не установлен в Android SDK.' }
if (-not ((& $emulator -list-avds) -contains $avd)) { throw "Не найден виртуальный телефон $avd. Создайте его через Device Manager Android Studio (Android 15, API 35)." }
& $adb start-server
if (-not ((& $adb devices) -match "$serial\s+device")) {
    Start-Process -FilePath $emulator -ArgumentList @('-avd', $avd, '-port', '5554', '-sysdir', (Join-Path $sdk 'system-images/android-35/default/x86_64'), '-gpu', 'swiftshader_indirect', '-feature', '-Vulkan,-BluetoothEmulation', '-no-snapshot', '-no-metrics') -WindowStyle Normal
}
$deadline = (Get-Date).AddMinutes(5)
do {
    Start-Sleep -Seconds 3
    $boot = ''
    if ((& $adb devices) -match "$serial\s+device") {
        $boot = & $adb -s $serial shell getprop sys.boot_completed
    }
    if ((Get-Date) -gt $deadline) { throw 'Эмулятор не загрузился за 5 минут. Проверьте его окно и поддержку виртуализации.' }
} until ($boot -match '^1')
if (-not $SkipBuild) {
    & "$PSScriptRoot/build-phone.ps1"
}
$apk = Join-Path $PSScriptRoot 'app/build/outputs/apk/debug/app-debug.apk'
if (-not (Test-Path $apk)) { throw 'APK не найден. Запустите скрипт без -SkipBuild.' }
& $adb -s $serial install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'Не удалось установить приложение в эмулятор.' }
& $adb -s $serial shell am start -n com.carelink.app/.ui.MainActivity
if ($LASTEXITCODE -ne 0) { throw 'Не удалось открыть приложение.' }
Write-Host 'Приложение «Рядом» открыто в эмуляторе.'
