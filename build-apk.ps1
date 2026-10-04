<#
  Builds a signed release APK for the Fragments Android app on this machine.

  Usage:
      pwsh -File .\build-apk.ps1              # build a release APK
      pwsh -File .\build-apk.ps1 -Debug       # build a debug APK instead
      pwsh -File .\build-apk.ps1 -Install     # build, then adb install to a connected phone

  The Android toolchain (JDK, SDK, Gradle) lives outside this repository in
  D:\AndroidToolchain so that nothing machine-specific leaks into git.
  Override the location with $env:ANDROID_TOOLCHAIN if you move it.
#>
[CmdletBinding()]
param(
  [switch]$Debug,
  [switch]$Install,
  [switch]$Clean
)

# Gradle and keytool write ordinary progress to stderr; PowerShell would treat
# that as fatal under a Stop preference, so failures are judged by exit code.
$ErrorActionPreference = 'Continue'
$repoRoot = $PSScriptRoot
$toolchain = if ($env:ANDROID_TOOLCHAIN) { $env:ANDROID_TOOLCHAIN } else { 'D:\AndroidToolchain' }

function Fail($message) { Write-Host "ERROR: $message" -ForegroundColor Red; exit 1 }

$jdkHome = Join-Path $toolchain 'jdk21'
$sdkRoot = Join-Path $toolchain 'sdk'
$credsFile = Join-Path $toolchain 'keys\keystore-credentials.txt'

if (-not (Test-Path (Join-Path $jdkHome 'bin\java.exe'))) { Fail "JDK not found at $jdkHome" }
if (-not (Test-Path (Join-Path $sdkRoot 'platform-tools'))) { Fail "Android SDK not found at $sdkRoot" }
if (-not (Test-Path (Join-Path $repoRoot 'gradlew.bat'))) { Fail "gradlew.bat is missing — the Gradle wrapper was not generated." }

$env:JAVA_HOME = $jdkHome
$env:ANDROID_HOME = $sdkRoot
$env:ANDROID_SDK_ROOT = $sdkRoot
$env:PATH = "$jdkHome\bin;$sdkRoot\platform-tools;$env:PATH"

# A release build is signed with the upload key. Credentials live outside the
# repository so they can never be committed by accident.
if (-not $Debug) {
  if (-not (Test-Path $credsFile)) { Fail "Signing credentials not found at $credsFile" }
  $creds = @{}
  foreach ($line in Get-Content $credsFile) {
    if ($line -match '^\s*([A-Za-z_]+)\s*=\s*(.+?)\s*$') { $creds[$Matches[1]] = $Matches[2] }
  }
  $env:KEYSTORE_PATH = $creds['KEYSTORE_PATH']
  $env:STORE_PASSWORD = $creds['STORE_PASSWORD']
  $env:KEY_PASSWORD = $creds['KEY_PASSWORD']
  if (-not $env:KEYSTORE_PATH -or -not (Test-Path $env:KEYSTORE_PATH)) {
    Fail "KEYSTORE_PATH in $credsFile does not point at an existing keystore."
  }
}

$task = if ($Debug) { 'assembleDebug' } else { 'assembleRelease' }
$tasks = @()
if ($Clean) { $tasks += 'clean' }
$tasks += $task

Write-Host "Building: $($tasks -join ', ')" -ForegroundColor Cyan
Push-Location $repoRoot
try {
  & (Join-Path $repoRoot 'gradlew.bat') @tasks
  if ($LASTEXITCODE -ne 0) { Fail "Gradle failed with exit code $LASTEXITCODE" }
} finally {
  Pop-Location
}

$variant = if ($Debug) { 'debug' } else { 'release' }
$apkDir = Join-Path $repoRoot "app\build\outputs\apk\$variant"
$apks = @(Get-ChildItem -Path $apkDir -Filter '*.apk' -ErrorAction SilentlyContinue)
if ($apks.Count -eq 0) { Fail "No APK was produced in $apkDir" }

$dist = Join-Path $repoRoot 'dist'
New-Item -ItemType Directory -Force -Path $dist | Out-Null
foreach ($apk in $apks) {
  $target = Join-Path $dist $apk.Name
  Copy-Item $apk.FullName $target -Force
  Write-Host "APK: $target  ($([math]::Round($apk.Length / 1MB, 2)) MB)" -ForegroundColor Green
}

if ($Install) {
  $adb = Join-Path $sdkRoot 'platform-tools\adb.exe'
  $devices = & $adb devices | Select-Object -Skip 1 | Where-Object { $_ -match '\tdevice$' }
  if (-not $devices) { Fail 'No phone detected. Enable USB debugging and authorise this computer.' }
  $newest = $apks | Sort-Object LastWriteTime -Descending | Select-Object -First 1
  & $adb install -r $newest.FullName
  if ($LASTEXITCODE -ne 0) { Fail 'adb install failed.' }
  Write-Host 'Installed on the connected phone.' -ForegroundColor Green
}
