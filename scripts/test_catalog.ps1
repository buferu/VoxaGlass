# Run against an isolated device after scripts/device.ps1 and publication of its QA fixture.
param([Parameter(Mandatory)][string]$Serial)
$ErrorActionPreference = 'Stop'
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
$package = 'app.voxaglass.debug'
$hash = (Get-FileHash -LiteralPath 'out/device/qa/rehearsal.asuf' -Algorithm SHA256).Hash.ToLowerInvariant()
$results = & $adb -s $Serial shell am instrument -w -e class app.voxaglass.RoundTripTest -e roundTrip $hash "$package.test/androidx.test.runner.AndroidJUnitRunner"
$results | Set-Content 'out/device/catalog-test.txt'
$results
if ($LASTEXITCODE -ne 0 -or !($results -match 'OK \(1 test\)')) { throw 'Catalog round trip did not pass' }
