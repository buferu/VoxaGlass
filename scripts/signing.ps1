# Dot-source in PowerShell 7 under the Windows account that owns the key.
$ErrorActionPreference = 'Stop'
$root = Join-Path $HOME '.android/VoxaGlass'
$env:VOXA_STORE = Join-Path $root 'release.p12'
$protected = Join-Path $root 'passphrase.clixml'
if (!(Test-Path -LiteralPath $env:VOXA_STORE)) {
    if (Test-Path -LiteralPath $protected) { throw 'Restore release.p12 from backup before signing.' }
    New-Item -ItemType Directory -Force -Path $root | Out-Null
    $env:VOXA_PASSWORD = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(36))
    $secure = ConvertTo-SecureString -String $env:VOXA_PASSWORD -AsPlainText -Force
    $secure | Export-Clixml -LiteralPath $protected
    keytool -genkeypair -alias voxaglass -storetype PKCS12 -keyalg RSA -keysize 3072 -validity 10000 -dname 'CN=VoxaGlass' -keystore $env:VOXA_STORE -storepass:env VOXA_PASSWORD -keypass:env VOXA_PASSWORD
    if ($LASTEXITCODE -ne 0) { throw 'Unable to generate signing key.' }
} else {
    $secret = Import-Clixml -LiteralPath $protected
    $env:VOXA_PASSWORD = [System.Net.NetworkCredential]::new('', $secret).Password
}
