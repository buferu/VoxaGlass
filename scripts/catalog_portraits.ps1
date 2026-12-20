# Render high-DPI typographic marks for the catalog-data branch, using the project's Manrope.
param([Parameter(Mandatory)][string]$Destination)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$fontCollection = [Drawing.Text.PrivateFontCollection]::new()
$fontCollection.AddFontFile((Resolve-Path 'androidApp/src/main/res/font/manrope.ttf').Path)
$dir = Join-Path $Destination 'avatars'
New-Item -ItemType Directory -Force $dir | Out-Null
$bank = Get-Content -Raw -Encoding utf8 catalog/studio/bank.json | ConvertFrom-Json
$tones = '104C69','75374C','27486B','6C4229','22544D','573E70','29407F','804128','3D4853','583D4B','25575F'
$font = [Drawing.Font]::new($fontCollection.Families[0],76,[Drawing.FontStyle]::Bold,[Drawing.GraphicsUnit]::Pixel)
$format = [Drawing.StringFormat]::new()
$format.Alignment = $format.LineAlignment = 'Center'
$index = 0
foreach ($voice in $bank.voices) {
    $bmp = [Drawing.Bitmap]::new(240,240)
    $canvas = [Drawing.Graphics]::FromImage($bmp)
    $canvas.SmoothingMode = 'AntiAlias'
    $canvas.TextRenderingHint = 'AntiAliasGridFit'
    $canvas.Clear([Drawing.ColorTranslator]::FromHtml('#'+$tones[$index % $tones.Length]))
    $ring = [Drawing.Pen]::new([Drawing.Color]::FromArgb(160,239,250,255),3)
    $ring.StartCap = $ring.EndCap = 'Round'
    $canvas.TranslateTransform(120,120)
    $clip = [IO.File]::ReadAllBytes((Resolve-Path $voice.preview))
    $bits = [Security.Cryptography.SHA256]::HashData($clip)
    for ($i=0; $i -lt 64; $i++) {
        $length = 4 + (($bits[$i % 32] -shr (4 * [int]($i -ge 32))) -band 15)
        $canvas.DrawLine($ring,0,-108,0,(-108+$length))
        $canvas.RotateTransform(5.625)
    }
    $canvas.ResetTransform()
    $name = if ($voice.id.StartsWith('ru')) {$voice.name.ru} else {$voice.name.en}
    $monogram = $name.Substring(0,[Math]::Min(2,$name.Length)).ToUpperInvariant()
    $canvas.DrawString($monogram,$font,[Drawing.Brushes]::White,[Drawing.PointF]::new(120,118),$format)
    $bmp.Save((Join-Path $dir ($voice.id+'.png')),[Drawing.Imaging.ImageFormat]::Png)
    $ring.Dispose()
    $canvas.Dispose()
    $bmp.Dispose()
    $index++
}
$format.Dispose()
$font.Dispose()
$fontCollection.Dispose()
