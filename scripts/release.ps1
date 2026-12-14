# Run in PowerShell 7 from the project root after scripts/prepare.py.
$ErrorActionPreference = 'Stop'
if (!(Test-Path -LiteralPath 'androidApp/libs/sherpa.aar')) { throw 'Run python scripts/prepare.py first.' }
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
$tools = Join-Path $env:ANDROID_HOME 'build-tools/35.0.0'
if (!(Test-Path -LiteralPath "$tools/apksigner.bat")) { throw 'Android build tools 35.0.0 are required.' }
$version = [regex]::Match((Get-Content -Raw androidApp/build.gradle.kts), 'versionName = "([^"]+)"').Groups[1].Value
if (!$version) { throw 'Missing version' }
$dest = Join-Path $PWD "out/release/v$version"
$base = "VoxaGlass-v$version"
New-Item -ItemType Directory -Force $dest | Out-Null
. "$PSScriptRoot/signing.ps1"
function Copy-SignedApk([string]$name) {
    $file = "$dest/$base-$name.apk"
    Copy-Item -LiteralPath androidApp/build/outputs/apk/release/androidApp-release.apk -Destination $file
    & "$tools/apksigner.bat" verify --verbose --print-certs $file
    if ($LASTEXITCODE -ne 0) { throw "Invalid signature for $name" }
}
try {
    .\gradlew.bat --console=plain :androidApp:assembleRelease :androidApp:bundleRelease
    if ($LASTEXITCODE -ne 0) { throw 'Universal release build failed' }
    Copy-SignedApk 'universal'
    Copy-Item -LiteralPath androidApp/build/outputs/bundle/release/androidApp-release.aab -Destination "$dest/$base.aab"
    jarsigner -verify "$dest/$base.aab"
    if ($LASTEXITCODE -ne 0) { throw 'Invalid bundle signature' }
    .\gradlew.bat --console=plain :androidApp:assembleRelease -PonlyAbi=arm64-v8a
    if ($LASTEXITCODE -ne 0) { throw 'ARM64 release build failed' }
    Copy-SignedApk 'arm64-v8a'
    $checksums = foreach ($name in "$base-universal.apk","$base-arm64-v8a.apk","$base.aab") {
        $hash = (Get-FileHash -LiteralPath "$dest/$name" -Algorithm SHA256).Hash.ToLowerInvariant()
        "$hash  $name"
    }
    [IO.File]::WriteAllText("$dest/SHA256SUMS.txt", ($checksums -join [char]10) + [char]10)
    Write-Output $checksums
} finally {
    $env:VOXA_PASSWORD = $null
    $env:VOXA_STORE = $null
}
