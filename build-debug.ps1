# Compila el APK debug de MUNDI FOOD en este equipo.
$env:JAVA_HOME = 'C:\Users\joanb\AppData\Local\MundiFoodBuild\jdk-21.0.13.1+2'
$env:ANDROID_HOME = 'C:\Users\joanb\AppData\Local\Android\Sdk'
$env:ANDROID_SDK_ROOT = $env:ANDROID_HOME

Push-Location $PSScriptRoot
try {
    .\gradlew.bat :app:assembleDebug --no-daemon
    if ($LASTEXITCODE -eq 0) {
        Write-Host "APK generado: $(Join-Path $PSScriptRoot 'app\build\outputs\apk\debug\app-debug.apk')" -ForegroundColor Green
    }
} finally {
    Pop-Location
}
