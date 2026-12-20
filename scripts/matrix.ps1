# Run after device.ps1 on the same isolated AVD.
param([Parameter(Mandatory)][string]$Serial)
$ErrorActionPreference = 'Stop'
if (!$env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android/Sdk' }
$adb = Join-Path $env:ANDROID_HOME 'platform-tools/adb.exe'
$pkg = 'app.voxaglass.debug'
$target = Join-Path $PWD 'out/matrix'
New-Item -ItemType Directory -Force $target | Out-Null
function Invoke-VoxaShell {
    $result = & $adb -s $Serial shell @args
    if ($LASTEXITCODE -ne 0) { throw "adb shell failed ($args)" }
    $result
}
function Get-VoxaOverride([string]$name) {
    $current = (Invoke-VoxaShell wm $name) -join ' '
    if ($current -match 'Override \w+:\s*(\S+)') { return $Matches[1] }
    return 'reset'
}
function Save-VoxaReview([string]$name, [string]$matrix) {
    $dest = Join-Path $target $name
    New-Item -ItemType Directory -Force $dest | Out-Null
    Start-Sleep 2
    $log = Invoke-VoxaShell am instrument -w -e class 'app.voxaglass.StudioTest#reviewScreens' -e matrix $matrix "$pkg.test/androidx.test.runner.AndroidJUnitRunner"
    $log | Set-Content "$dest/tests.txt"
    if (!($log -match 'OK \(1 test\)')) { throw "See $dest/tests.txt" }
    foreach ($variant in ($matrix -split ',')) {
        foreach ($page in 'language','notebooks','cells','selection','text','player','export','catalog','settings','themes','rehearsal','speed','sound','archive','search','edit','voice','filters','batch') {
            $file = "$variant-$page.png"
            & $adb -s $Serial pull "/sdcard/Android/data/$pkg/files/qa/$file" "$dest/$file" | Out-Null
            if ($LASTEXITCODE -ne 0) { throw "Missing $file" }
        }
    }
    Write-Output "Saved $name ($matrix)"
}
if ((Invoke-VoxaShell getprop ro.kernel.qemu) -ne '1') { throw 'This script changes system display settings on an isolated emulator.' }
$scale = Invoke-VoxaShell settings get system font_scale
$width = Get-VoxaOverride size
$density = Get-VoxaOverride density
try {
    Invoke-VoxaShell settings put system font_scale 1.3
    Save-VoxaReview 'large' 'ru0,en1'
    Invoke-VoxaShell settings put system font_scale 1.0
    Invoke-VoxaShell wm size 1200x960
    Invoke-VoxaShell wm density 240
    Save-VoxaReview 'wide' 'ru0,en1'
    Invoke-VoxaShell wm size $width
    Invoke-VoxaShell wm density $density
    Save-VoxaReview 'rtl' 'ar0'
} finally {
    & $adb -s $Serial shell wm size $width
    & $adb -s $Serial shell wm density $density
    if ($scale -eq 'null') {
        & $adb -s $Serial shell settings delete system font_scale
    } else {
        & $adb -s $Serial shell settings put system font_scale $scale
    }
}
