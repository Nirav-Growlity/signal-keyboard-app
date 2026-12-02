# Signal Keyboard: release a new version. The app's "Check for updates" screen installs the newest
# GitHub release.
#
# Builds run on GitHub Actions (.github/workflows/signal-release.yml), not on this PC:
#   git push                                   # every push builds a PRE-release build-<n> (for testing)
#   .\signal-release.ps1 -Promote <n>          # make build-<n> the live update
#   .\signal-release.ps1 -Publish -Notes "..." # push, then build + publish straight to the app
#
# Local build (only if GitHub is unavailable; needs keystore.properties next to build.gradle):
#   .\signal-release.ps1 -Local                # -> D:\keyboard-src\releases\
param(
    [switch]$Publish,
    [int]$Promote = 0,
    [switch]$Local,
    [string]$Notes = "",
    [string]$Repo = "Nirav-Growlity/signal-keyboard-app",
    [int]$VersionCode = 0
)
# Not "Stop": Windows PowerShell 5.1 would treat stderr warnings as fatal. Exit codes are checked instead.
$ErrorActionPreference = "Continue"
Set-Location $PSScriptRoot

if ($Promote -gt 0) {
    gh release edit "build-$Promote" --repo $Repo --prerelease=false --latest
    if ($LASTEXITCODE -ne 0) { throw "gh release edit failed" }
    Write-Host "build-$Promote is now the update offered in the app."
    return
}

if ($Publish) {
    if (git status --porcelain --untracked-files=no) { throw "Commit your changes before publishing" }
    git push origin HEAD
    gh workflow run signal-release.yml --repo $Repo --ref signal-keyboard -f "notes=$Notes" -f test_first=false
    if ($LASTEXITCODE -ne 0) { throw "gh workflow run failed" }
    Write-Host "Build started: https://github.com/$Repo/actions (about 20-40 minutes)"
    return
}

if (-not $Local) {
    Write-Host "Nothing to do. Use -Publish, -Promote <n> or -Local (see the top of this script)."
    return
}

if (-not (Test-Path keystore.properties)) { throw "keystore.properties is missing (see SIGNAL_KEYBOARD.md)" }
$env:JAVA_HOME = "D:\android\jdk17"; $env:ANDROID_HOME = "D:\android\sdk"
$env:GRADLE_USER_HOME = "D:\android\gradle-home"; $env:ANDROID_USER_HOME = "D:\android\user-home"
$env:PYTHONUTF8 = "1"   # FUTO's build scripts read UTF-8 files; Windows Python defaults to cp1252

# Build number = number of commits on this branch; it only grows, so updates always count as newer.
if ($VersionCode -le 0) { $VersionCode = [int](git rev-list --count HEAD) }
$base = (git describe --tags --abbrev=0 --exclude "build-*").Trim()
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
