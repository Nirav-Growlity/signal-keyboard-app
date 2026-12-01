# Signal Keyboard: build a signed release APK and (optionally) publish it as a GitHub release.
# The app's "Check for updates" screen installs the newest release from GitHub.
#
#   .\signal-release.ps1                      # build only -> D:\keyboard-src\releases\
#   .\signal-release.ps1 -Publish -Notes "What changed"
#
# Needs keystore.properties (git-ignored) pointing at the release key. Always sign with the SAME key,
# otherwise Android refuses to install the update over the old version.
param(
    [switch]$Publish,
    [string]$Notes = "",
    [string]$Repo = "Nirav-Growlity/signal-keyboard-app",
    [int]$VersionCode = 0
)
# Not "Stop": Windows PowerShell 5.1 would treat Gradle's stderr warnings as fatal. Exit codes are checked instead.
$ErrorActionPreference = "Continue"
Set-Location $PSScriptRoot

if (-not (Test-Path keystore.properties)) { throw "keystore.properties is missing (see SIGNAL_KEYBOARD.md)" }

$env:JAVA_HOME = "D:\android\jdk17"; $env:ANDROID_HOME = "D:\android\sdk"
$env:GRADLE_USER_HOME = "D:\android\gradle-home"; $env:ANDROID_USER_HOME = "D:\android\user-home"
$env:PYTHONUTF8 = "1"   # FUTO's build scripts read UTF-8 files; Windows Python defaults to cp1252

# Build number = number of commits on this branch; it only grows, so updates always count as newer.
if ($VersionCode -le 0) { $VersionCode = [int](git rev-list --count HEAD) }
$base = (git describe --tags --abbrev=0).Trim()
$env:VERSION_CODE = "$VersionCode"
$env:VERSION_NAME = "$base-sk$VersionCode"
Write-Host "Building $env:VERSION_NAME (build $VersionCode)"

.\gradlew.bat assembleSignalRelease --no-daemon
if ($LASTEXITCODE -ne 0) { throw "Build failed" }

$apk = Get-ChildItem build\outputs\apk\signal\release\*.apk | Sort-Object LastWriteTime -Descending | Select-Object -First 1
$outDir = "D:\keyboard-src\releases"
New-Item -ItemType Directory -Force $outDir | Out-Null
$out = Join-Path $outDir "signal-keyboard-$VersionCode.apk"
Copy-Item $apk.FullName $out -Force
Write-Host "APK: $out"

if ($Publish) {
    if (git status --porcelain --untracked-files=no) { throw "Commit your changes before publishing" }
    git push origin HEAD
    $sha = (git rev-parse HEAD).Trim()
    if (-not $Notes) { $Notes = "Build $VersionCode ($sha)" }
    gh release create "build-$VersionCode" $out --repo $Repo --target $sha `
        --title "Signal Keyboard $env:VERSION_NAME" --notes $Notes --latest
    if ($LASTEXITCODE -ne 0) { throw "gh release create failed" }
    Write-Host "Published: https://github.com/$Repo/releases/tag/build-$VersionCode"
}
