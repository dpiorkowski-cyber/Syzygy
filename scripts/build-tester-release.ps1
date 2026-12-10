# Buduje podpisaną wersję release i składa paczkę dla testera w dist\Syzygy-<wersja>\:
#   Syzygy-<wersja>.apk, LISTA_TESTOW.md, syzygy-dane-testowe.json
#
# Wymaga klucza z scripts\create-release-key.ps1 (%USERPROFILE%\.syzygy\keystore.properties).
# Uruchomienie (PowerShell, w katalogu projektu):
#   .\scripts\build-tester-release.ps1

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root

$signing = Join-Path $env:USERPROFILE '.syzygy\keystore.properties'
if (-not (Test-Path $signing)) {
    throw "Brak $signing. Najpierw uruchom .\scripts\create-release-key.ps1"
}

if (-not $env:JAVA_HOME) { $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr' }
if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }

.\gradlew.bat testDebugUnitTest assembleRelease --console=plain
if ($LASTEXITCODE -ne 0) { throw 'Testy albo budowa nie przeszły.' }

$version = (Select-String -Path app\build.gradle.kts -Pattern 'versionName = "(.+)"').Matches[0].Groups[1].Value
$apk = 'app\build\outputs\apk\release\app-release.apk'

# Upewnij się, że APK jest podpisany (bez podpisu Android go nie zainstaluje).
$buildTools = Get-ChildItem (Join-Path $env:ANDROID_HOME 'build-tools') | Sort-Object Name | Select-Object -Last 1
& (Join-Path $buildTools.FullName 'apksigner.bat') verify --print-certs $apk
if ($LASTEXITCODE -ne 0) { throw 'APK nie jest podpisany.' }

$out = Join-Path $root "dist\Syzygy-$version"
New-Item -ItemType Directory -Force $out | Out-Null
Copy-Item $apk (Join-Path $out "Syzygy-$version.apk") -Force
Copy-Item docs\tester\LISTA_TESTOW.md, docs\tester\syzygy-dane-testowe.json $out -Force

Write-Host ''
Write-Host "Paczka dla testera: $out" -ForegroundColor Green
Get-ChildItem $out | Select-Object Name, Length | Format-Table -AutoSize
