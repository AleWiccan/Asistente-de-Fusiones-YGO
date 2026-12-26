# =====================================================================
#  build-db.ps1  ·  Regenera TODOS los assets de datos de la app:
#    - app/src/main/assets/fusion.db   (base normalizada de fusiones)
#    - app/src/main/assets/img/*.jpg   (arte de carta)
#    - app/src/main/assets/types/*.webp, attribute/*.webp
#
#  Uso:  powershell -ExecutionPolicy Bypass -File android\tools\build-db.ps1
# =====================================================================
param(
    [string]$SiteDir = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path,
    [string]$SdkDir  = 'D:\Programas\AndroidSDK'
)

$ErrorActionPreference = 'Stop'

$sqlite  = Join-Path $SdkDir 'platform-tools\sqlite3.exe'
$srcDb   = Join-Path $SiteDir 'tools\data\YFM.db'
$imgSrc  = Join-Path $SiteDir 'tools\images'
$tools   = $PSScriptRoot
$assets  = Join-Path $SiteDir 'app\src\main\assets'
$outDb   = Join-Path $assets 'fusion.db'
$keysTxt = Join-Path $tools  'imgkeys.txt'

# Asegurar que trabajamos desde la raíz del proyecto para que las rutas relativas en el SQL funcionen
Push-Location $SiteDir

if (-not (Test-Path $sqlite)) { throw "No se encuentra sqlite3.exe en $sqlite" }
if (-not (Test-Path $srcDb))  { throw "No se encuentra la base del sitio en $srcDb" }

Write-Host '==> 1/5  Listando imagenes de carta...'
New-Item -ItemType Directory -Force -Path $assets | Out-Null
$keys = Get-ChildItem $imgSrc -File |
        Where-Object { $_.Extension -in '.png','.jpg','.jpeg','.webp','.gif' } |
        ForEach-Object { $_.BaseName }
Set-Content -Path $keysTxt -Value $keys -Encoding ascii
Write-Host ("     {0} imagenes" -f $keys.Count)

Write-Host '==> 2/5  Generando fusion.db (fusiones normalizadas)...'
if (Test-Path $outDb) { Remove-Item $outDb -Force }
$sqlAssets = (Join-Path $tools 'build-assets.sql').Replace('\','/')
& $sqlite $srcDb ".read '$sqlAssets'"
if ($LASTEXITCODE -ne 0) { throw "Fallo build-assets.sql" }

Write-Host '==> 3/5  Anadiendo claves de imagen a fusion.db...'
$sqlImages = (Join-Path $tools 'build-images.sql').Replace('\','/')
& $sqlite $outDb ".read '$sqlImages'"
if ($LASTEXITCODE -ne 0) { throw "Fallo build-images.sql" }


Write-Host '==> 4/5  Copiando imagenes de carta a assets/img ...'
$imgOut = Join-Path $assets 'img'
if (Test-Path $imgOut) { Remove-Item $imgOut -Recurse -Force }
New-Item -ItemType Directory -Force -Path $imgOut | Out-Null
Copy-Item (Join-Path $imgSrc '*') $imgOut -Include *.png,*.jpg,*.jpeg,*.webp,*.gif -Force

Write-Host '==> 5/5  Copiando iconos de tipo y atributo...'
foreach ($pair in @(@('types','types'), @('attribute','attribute'))) {
    $from = Join-Path $imgSrc $pair[0]
    $to   = Join-Path $assets $pair[1]
    if (Test-Path $from) {
        if (Test-Path $to) { Remove-Item $to -Recurse -Force }
        New-Item -ItemType Directory -Force -Path $to | Out-Null
        Copy-Item (Join-Path $from '*') $to -Include *.webp,*.png -Force
    }
}

Write-Host ''
Write-Host 'Resumen de assets:'
Write-Host ("  fusion.db : {0:N2} MB" -f ((Get-Item $outDb).Length / 1MB))
Write-Host ("  img/      : {0} ficheros, {1:N2} MB" -f (Get-ChildItem $imgOut -File).Count, ((Get-ChildItem $imgOut -File | Measure-Object Length -Sum).Sum / 1MB))
& $sqlite $outDb "SELECT k||' = '||v FROM meta ORDER BY rowid;"
