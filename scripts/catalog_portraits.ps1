# Copy the reviewed illustrations into the catalog checkout.
param([Parameter(Mandatory)][string]$Destination)
$ErrorActionPreference = 'Stop'
$dir = Join-Path $Destination 'avatars'
New-Item -ItemType Directory -Force $dir | Out-Null
$bank = Get-Content -Raw -Encoding utf8 catalog/studio/bank.json | ConvertFrom-Json
foreach ($voice in $bank.voices) {
    Copy-Item -LiteralPath ("catalog/studio/portraits/" + $voice.id + ".png") -Destination $dir
}
