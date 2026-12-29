<#
.SYNOPSIS
    Builds the ChillTimer Rust core (JNI .so libraries) and Android APK.
.DESCRIPTION
    1. Verifies cargo, cargo-ndk, Rust Android targets, and Android SDK/NDK.
    2. Runs Rust unit tests in rust-core/ (unless -SkipTests is specified).
    3. Builds libchilltimer_core.so for arm64-v8a and armeabi-v7a via cargo-ndk.
    4. Runs Gradle to assemble the Android APK and prints the output path.
#>
[CmdletBinding()]
param(
    [switch]$SkipTests,
    [switch]$Release
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

$RepoRoot = Split-Path -Parent $PSScriptRoot
$RustCoreDir = Join-Path $RepoRoot "rust-core"
$AndroidDir = Join-Path $RepoRoot "android"
$JniLibsDir = Join-Path $AndroidDir "app\src\main\jniLibs"

function Fail([string]$Message) {
    Write-Error $Message
    exit 1
}

Write-Host "==> Checking prerequisites..." -ForegroundColor Cyan

if (-not (Get-Command cargo -ErrorAction SilentlyContinue)) {
    Fail "cargo not found on PATH. Install Rust via https://rustup.rs/."
}

$hasCargoNdk = (Get-Command cargo-ndk -ErrorAction SilentlyContinue) -ne $null
if (-not $hasCargoNdk) {
    & cargo ndk --version *> $null
    if ($LASTEXITCODE -ne 0) {
        Fail "cargo-ndk not found. Install it with: cargo install cargo-ndk"
    }
}

# Check Rust Android targets if rustup is available
if (Get-Command rustup -ErrorAction SilentlyContinue) {
    $installedTargets = (& rustup target list --installed) -join "`n"
    foreach ($target in @("aarch64-linux-android", "armv7-linux-androideabi")) {
        if ($installedTargets -notmatch [regex]::Escape($target)) {
            Fail "Missing Rust target '$target'. Install with: rustup target add aarch64-linux-android armv7-linux-androideabi"
        }
    }
}

# Locate Android SDK
$SdkRoot = $env:ANDROID_SDK_ROOT
if ([string]::IsNullOrWhiteSpace($SdkRoot)) { $SdkRoot = $env:ANDROID_HOME }
if ([string]::IsNullOrWhiteSpace($SdkRoot) -and $env:LOCALAPPDATA) {
    $defaultSdk = Join-Path $env:LOCALAPPDATA "Android\Sdk"
    if (Test-Path $defaultSdk) { $SdkRoot = $defaultSdk }
}
if ([string]::IsNullOrWhiteSpace($SdkRoot) -or -not (Test-Path $SdkRoot)) {
    Fail "Android SDK not found. Set ANDROID_SDK_ROOT or ANDROID_HOME to your Android SDK directory."
}
$env:ANDROID_SDK_ROOT = $SdkRoot
$env:ANDROID_HOME = $SdkRoot

# Locate Android NDK
$NdkHome = $env:ANDROID_NDK_HOME
if ([string]::IsNullOrWhiteSpace($NdkHome)) { $NdkHome = $env:ANDROID_NDK_ROOT }
if ([string]::IsNullOrWhiteSpace($NdkHome)) { $NdkHome = $env:NDK_HOME }
if ([string]::IsNullOrWhiteSpace($NdkHome)) {
    $ndkParent = Join-Path $SdkRoot "ndk"
    if (Test-Path $ndkParent) {
        $latestNdk = Get-ChildItem -Path $ndkParent -Directory | Sort-Object Name -Descending | Select-Object -First 1
        if ($latestNdk) { $NdkHome = $latestNdk.FullName }
    }
}
if ([string]::IsNullOrWhiteSpace($NdkHome) -or -not (Test-Path $NdkHome)) {
    Fail "Android NDK not found. Install NDK via Android Studio SDK Manager or set ANDROID_NDK_HOME."
}
$env:ANDROID_NDK_HOME = $NdkHome

Write-Host "    Android SDK: $SdkRoot"
Write-Host "    Android NDK: $NdkHome"

# Step 1: Rust unit tests
if (-not $SkipTests) {
    Write-Host "==> Running Rust core unit tests..." -ForegroundColor Cyan
    Push-Location $RustCoreDir
    try {
        & cargo test
        if ($LASTEXITCODE -ne 0) {
            Fail "cargo test failed with exit code $LASTEXITCODE."
        }
    } finally {
        Pop-Location
    }
} else {
    Write-Host "==> Skipping Rust core unit tests (-SkipTests)." -ForegroundColor Yellow
}

# Step 2: Build native JNI libraries
Write-Host "==> Building libchilltimer_core.so (arm64-v8a, armeabi-v7a)..." -ForegroundColor Cyan
New-Item -ItemType Directory -Force -Path $JniLibsDir | Out-Null
Push-Location $RustCoreDir
try {
    & cargo ndk -t arm64-v8a -t armeabi-v7a -o ../android/app/src/main/jniLibs build --release --features android-jni
    if ($LASTEXITCODE -ne 0) {
        Fail "cargo ndk build failed with exit code $LASTEXITCODE."
    }
} finally {
    Pop-Location
}

# Step 3: Build Android APK via Gradle
$GradleTask = if ($Release) { "assembleRelease" } else { "assembleDebug" }
Write-Host "==> Building Android APK ($GradleTask)..." -ForegroundColor Cyan

$GradlewBat = Join-Path $AndroidDir "gradlew.bat"
$WrapperJar = Join-Path $AndroidDir "gradle\wrapper\gradle-wrapper.jar"

Push-Location $AndroidDir
try {
    if ((Test-Path $GradlewBat) -and (Test-Path $WrapperJar)) {
        Write-Host "    Using Gradle wrapper (.\gradlew.bat)"
        & .\gradlew.bat $GradleTask
    } elseif (Get-Command gradle -ErrorAction SilentlyContinue) {
        Write-Host "    gradle-wrapper.jar not found; falling back to system 'gradle'"
        & gradle $GradleTask
    } else {
        Fail "Neither gradle-wrapper.jar nor a system 'gradle' binary was found. Install Gradle 8.x or generate the wrapper jar."
    }
    if ($LASTEXITCODE -ne 0) {
        Fail "Gradle build failed with exit code $LASTEXITCODE."
    }
} finally {
    Pop-Location
}

# Step 4: Report APK path
$ApkRelPath = if ($Release) {
    "app\build\outputs\apk\release\app-release-unsigned.apk"
} else {
    "app\build\outputs\apk\debug\app-debug.apk"
}
$ApkPath = Join-Path $AndroidDir $ApkRelPath

if (Test-Path $ApkPath) {
    Write-Host "==> Build succeeded! APK output:" -ForegroundColor Green
    Write-Host "    $ApkPath"
} else {
    $ApkDir = Split-Path -Parent $ApkPath
    Write-Host "==> Build succeeded! Check APK output directory:" -ForegroundColor Green
    Write-Host "    $ApkDir"
}
