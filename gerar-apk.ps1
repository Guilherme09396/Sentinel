$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (-not (Get-Command gradle -ErrorAction SilentlyContinue)) { throw 'Gradle 8.9 não encontrado. Use Android Studio ou instale Gradle 8.9 e configure o PATH.' }
if (-not (Get-Command java -ErrorAction SilentlyContinue)) { throw 'JDK 17 não encontrado.' }
$model = 'android/app/src/main/assets/vigia-person.tflite'
if (-not (Test-Path $model)) {
    New-Item -ItemType Directory -Force (Split-Path $model) | Out-Null
    Invoke-WebRequest -Uri 'https://storage.googleapis.com/mediapipe-models/object_detector/efficientdet_lite0/float32/1/efficientdet_lite0.tflite' -OutFile "$model.tmp"
    Move-Item "$model.tmp" $model -Force
}
gradle -p android :app:assembleDebug --no-daemon
if ($LASTEXITCODE -ne 0) { throw 'Falha na compilação. Confira a mensagem do Gradle.' }
$apk = 'android/app/build/outputs/apk/debug/app-debug.apk'
if (-not (Test-Path $apk)) { throw 'APK não encontrado.' }
Copy-Item $apk 'Sentinel-Camera-v0.8.0-debug.apk' -Force
Write-Host 'APK debug criado: Sentinel-Camera-v0.8.0-debug.apk'
