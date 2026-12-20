param([Parameter(Mandatory)][string]$Serial, [switch]$Online)
$ErrorActionPreference = 'Stop'
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
$pkg = 'app.voxaglass.debug'
$target = Join-Path $PWD 'out/device'
New-Item -ItemType Directory -Force $target | Out-Null
& $adb -s $Serial install -r -t androidApp/build/outputs/apk/debug/androidApp-debug.apk
if ($LASTEXITCODE -ne 0) { throw 'Could not install debug APK' }
& $adb -s $Serial install -r -t androidApp/build/outputs/apk/androidTest/debug/androidApp-debug-androidTest.apk
if ($LASTEXITCODE -ne 0) { throw 'Could not install test APK' }
$results = & $adb -s $Serial shell am instrument -w -e notClass app.voxaglass.RoundTripTest -e online ($Online.IsPresent.ToString().ToLowerInvariant()) "$pkg.test/androidx.test.runner.AndroidJUnitRunner"
$results | Set-Content "$target/tests.txt"
$results
& $adb -s $Serial pull "/sdcard/Android/data/$pkg/files/qa" $target
if ($LASTEXITCODE -ne 0 -or !($results -match 'OK \(11 tests\)')) { throw 'Device suite did not pass' }
