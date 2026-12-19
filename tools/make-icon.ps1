# =====================================================================
#  make-icon.ps1  ·  Genera el icono del lanzador (PNG + adaptive icon)
#  Uso: powershell -ExecutionPolicy Bypass -File android\tools\make-icon.ps1
# =====================================================================
param(
    [string]$Res = (Join-Path $PSScriptRoot '..\app\src\main\res')
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

function New-RoundedPath([single]$x, [single]$y, [single]$w, [single]$h, [single]$r) {
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $p.AddArc($x, $y, $d, $d, 180, 90)
    $p.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $p.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $p.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $p.CloseFigure()
    return $p
}

function Draw-Icon([System.Drawing.Graphics]$g, [int]$s, [bool]$round) {
    $g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.Clear([System.Drawing.Color]::Transparent)

    # Fondo
    $bgRect = New-Object System.Drawing.Rectangle(0, 0, $s, $s)
    $bgBrush = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
        $bgRect,
        [System.Drawing.Color]::FromArgb(255, 26, 35, 126),
        [System.Drawing.Color]::FromArgb(255, 92, 107, 220),
        45.0)
    if ($round) {
        $g.FillEllipse($bgBrush, 0, 0, $s, $s)
    } else {
        $bgPath = New-RoundedPath 0 0 $s $s ([single]($s * 0.22))
        $g.FillPath($bgBrush, $bgPath)
        $bgPath.Dispose()
    }
    $bgBrush.Dispose()

    # Carta trasera (dorada)
    $w = [single]($s * 0.34)
    $h = [single]($s * 0.50)
    $g.TranslateTransform([single]($s * 0.42), [single]($s * 0.52))
    $g.RotateTransform(-13)
    $gold = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 255, 193, 7))
    $goldEdge = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(255, 255, 235, 160), [single]([Math]::Max(1, $s * 0.012)))
    $gp = New-RoundedPath (-$w / 2) (-$h / 2) $w $h ([single]($s * 0.035))
    $g.FillPath($gold, $gp)
    $g.DrawPath($goldEdge, $gp)
    $gp.Dispose(); $gold.Dispose(); $goldEdge.Dispose()
    $g.ResetTransform()

    # Carta delantera (blanca)
    $g.TranslateTransform([single]($s * 0.58), [single]($s * 0.48))
    $g.RotateTransform(11)
    $white = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 250, 250, 255))
    $edge = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(255, 26, 35, 126), [single]([Math]::Max(1, $s * 0.014)))
    $gp2 = New-RoundedPath (-$w / 2) (-$h / 2) $w $h ([single]($s * 0.035))
    $g.FillPath($white, $gp2)
    $g.DrawPath($edge, $gp2)

    # "Arte" de la carta: rayo dorado
    $iw = [single]($w * 0.62)
    $ih = [single]($h * 0.44)
    $art = New-RoundedPath (-$iw / 2) (-$h * 0.30) $iw $ih ([single]($s * 0.02))
    $artBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 40, 55, 160))
    $g.FillPath($artBrush, $art)

    $bolt = New-Object System.Drawing.Drawing2D.GraphicsPath
    $cx = 0.0
    $cy = [single](-$h * 0.08)
    $u = [single]($s * 0.055)
    $pts = @(
        (New-Object System.Drawing.PointF(($cx + 0.35 * $u), ($cy - 1.25 * $u))),
        (New-Object System.Drawing.PointF(($cx - 0.75 * $u), ($cy + 0.15 * $u))),
        (New-Object System.Drawing.PointF(($cx - 0.10 * $u), ($cy + 0.15 * $u))),
        (New-Object System.Drawing.PointF(($cx - 0.35 * $u), ($cy + 1.25 * $u))),
        (New-Object System.Drawing.PointF(($cx + 0.75 * $u), ($cy - 0.15 * $u))),
        (New-Object System.Drawing.PointF(($cx + 0.10 * $u), ($cy - 0.15 * $u)))
    )
    $bolt.AddPolygon($pts)
    $boltBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 255, 193, 7))
    $g.FillPath($boltBrush, $bolt)

    $art.Dispose(); $artBrush.Dispose(); $bolt.Dispose(); $boltBrush.Dispose()
    $gp2.Dispose(); $white.Dispose(); $edge.Dispose()
    $g.ResetTransform()
}

$sizes = @{ 'mdpi' = 48; 'hdpi' = 72; 'xhdpi' = 96; 'xxhdpi' = 144; 'xxxhdpi' = 192 }

foreach ($dens in $sizes.Keys) {
    $s = $sizes[$dens]
    $dir = Join-Path $Res "mipmap-$dens"
    New-Item -ItemType Directory -Force -Path $dir | Out-Null

    foreach ($round in @($false, $true)) {
        $bmp = New-Object System.Drawing.Bitmap($s, $s, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
        $g = [System.Drawing.Graphics]::FromImage($bmp)
        Draw-Icon $g $s $round
        $name = if ($round) { 'ic_launcher_round.png' } else { 'ic_launcher.png' }
        $bmp.Save((Join-Path $dir $name), [System.Drawing.Imaging.ImageFormat]::Png)
        $g.Dispose(); $bmp.Dispose()
    }
    Write-Host "  mipmap-$dens ok"
}

# Adaptive icon (API 26+)
$any = Join-Path $Res 'mipmap-anydpi-v26'
New-Item -ItemType Directory -Force -Path $any | Out-Null

$adaptive = @'
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/icon_bg" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
'@
Set-Content -Path (Join-Path $any 'ic_launcher.xml') -Value $adaptive -Encoding UTF8
Set-Content -Path (Join-Path $any 'ic_launcher_round.xml') -Value $adaptive -Encoding UTF8

# Color de fondo del adaptive icon
$colorsFile = Join-Path $Res 'values\colors_icon.xml'
Set-Content -Path $colorsFile -Encoding UTF8 -Value @'
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="icon_bg">#1A237E</color>
</resources>
'@

# Primer plano del adaptive icon (dos cartas dentro de la zona segura)
$fg = @'
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:pivotX="54"
        android:pivotY="54"
        android:rotation="-13">
        <path
            android:fillColor="#FFC107"
            android:pathData="M33,32 h20 a3,3 0 0 1 3,3 v38 a3,3 0 0 1 -3,3 h-20 a3,3 0 0 1 -3,-3 v-38 a3,3 0 0 1 3,-3 z" />
    </group>
    <group
        android:pivotX="54"
        android:pivotY="54"
        android:rotation="11">
        <path
            android:fillColor="#FAFAFF"
            android:pathData="M45,29 h20 a3,3 0 0 1 3,3 v38 a3,3 0 0 1 -3,3 h-20 a3,3 0 0 1 -3,-3 v-38 a3,3 0 0 1 3,-3 z" />
        <path
            android:fillColor="#2837A0"
            android:pathData="M46,36 h18 v10 h-18 z" />
        <path
            android:fillColor="#FFC107"
            android:pathData="M57,34 l-8,11 h5 l-3,10 9,-12 h-5 z" />
    </group>
</vector>
'@
Set-Content -Path (Join-Path $Res 'drawable\ic_launcher_foreground.xml') -Value $fg -Encoding UTF8

Write-Host ''
Write-Host 'Iconos generados:'
Get-ChildItem (Join-Path $Res 'mipmap-*') -File | Select-Object FullName, Length
