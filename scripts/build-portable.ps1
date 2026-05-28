#Requires -Version 5.1
<#
.SYNOPSIS
    Builds the HomeCinema portable Windows distribution.

.DESCRIPTION
    Builds the Spring Boot fat-JAR (which includes the compiled React app),
    then assembles a portable ZIP containing the JAR, FFmpeg binaries,
    a launcher script, and default config.

.PARAMETER SkipFrontend
    Skip the Maven frontend build (useful when web/dist is already up to date).

.PARAMETER FfmpegDir
    Path to a directory containing ffmpeg.exe and ffprobe.exe.
    Defaults to .\tools\ffmpeg  (you must supply these binaries yourself).

.PARAMETER OutputDir
    Where to write the distribution ZIP. Defaults to .\dist.

.EXAMPLE
    .\scripts\build-portable.ps1 -FfmpegDir C:\tools\ffmpeg
#>
param(
    [switch]$SkipFrontend,
    [string]$FfmpegDir  = "$PSScriptRoot\..\server\tools\ffmpeg\bin",
    [string]$OutputDir  = "$PSScriptRoot\..\dist"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$root       = Resolve-Path "$PSScriptRoot\.."
$serverDir  = Join-Path $root "server"
$version    = "1.0.0"
$pkgName    = "HomeCinema-$version"
$staging    = Join-Path $OutputDir "staging\$pkgName"

function Step([string]$msg) { Write-Host "`n==> $msg" -ForegroundColor Cyan }
function Ok  ([string]$msg) { Write-Host "    $msg" -ForegroundColor Green }
function Err ([string]$msg) { Write-Host "    ERROR: $msg" -ForegroundColor Red; exit 1 }

# ── 1. Verify prerequisites ──────────────────────────────────────────────────
Step "Checking prerequisites"

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    Err "Maven (mvn) not found on PATH. Install JDK 25 + Maven 3.9+."
}
$javaOutput = (cmd /c "java -version 2>&1") -join ' '
$javaVer = [int]([regex]::Match($javaOutput, '"(\d+)').Groups[1].Value)
if ($javaVer -lt 25) { Err "Java 25+ required (found $javaVer)." }

$ffmpeg  = Join-Path $FfmpegDir "ffmpeg.exe"
$ffprobe = Join-Path $FfmpegDir "ffprobe.exe"
if (-not (Test-Path $ffmpeg))  { Err "ffmpeg.exe not found at $ffmpeg" }
if (-not (Test-Path $ffprobe)) { Err "ffprobe.exe not found at $ffprobe" }
Ok "Java $javaVer, Maven, FFmpeg all present."

# ── 2. Maven build ───────────────────────────────────────────────────────────
Step "Building Spring Boot fat-JAR (Maven)"
Push-Location $serverDir
try {
    $mvnArgs = @("package", "-DskipTests")
    if ($SkipFrontend) { $mvnArgs += "-P", "skip-frontend" }
    & mvn @mvnArgs
    if ($LASTEXITCODE -ne 0) { Err "Maven build failed." }
} finally {
    Pop-Location
}

$jar = Get-ChildItem "$serverDir\target\*.jar" -ErrorAction SilentlyContinue |
       Where-Object { $_.Name -notmatch 'sources|javadoc' } |
       Select-Object -First 1
if (-not $jar) { Err "Fat-JAR not found in $serverDir\target\" }
Ok "Built: $($jar.Name)"

# ── 3. Assemble staging directory ────────────────────────────────────────────
Step "Assembling portable package"
if (Test-Path $staging) { Remove-Item $staging -Recurse -Force }
New-Item -ItemType Directory -Force $staging | Out-Null

# JAR
Copy-Item $jar.FullName (Join-Path $staging "home-cinema.jar")

# FFmpeg binaries
$binDir = Join-Path $staging "bin"
New-Item -ItemType Directory -Force $binDir | Out-Null
Copy-Item $ffmpeg  (Join-Path $binDir "ffmpeg.exe")
Copy-Item $ffprobe (Join-Path $binDir "ffprobe.exe")

# Default application.yaml (points ffmpeg paths to .\bin\)
$configDir = Join-Path $staging "config"
New-Item -ItemType Directory -Force $configDir | Out-Null
@"
homecinema:
  media:
    moviesPath: ./media/movies
    seriesPath: ./media/series
    musicPath:  ./media/music
  database:
    path: ./data/homecinema.db
  ffmpeg:
    ffmpegPath:  ./bin/ffmpeg.exe
    ffprobePath: ./bin/ffprobe.exe
  streaming:
    hlsCachePath: ./cache/hls
  poster:
    cachePath: ./cache/posters
  security:
    jwtSecret: CHANGE_ME_IN_PRODUCTION_USE_A_LONG_RANDOM_STRING
    jwtExpirationMs: 604800000
"@ | Out-File -Encoding utf8 (Join-Path $configDir "application.yaml")

# Media/data/cache placeholders
foreach ($d in @('media\movies','media\series','media\music','data','cache\hls','cache\posters')) {
    $dir = Join-Path $staging $d
    New-Item -ItemType Directory -Force $dir | Out-Null
    New-Item -ItemType File -Force (Join-Path $dir ".gitkeep") | Out-Null
}

# Launcher script
@"
@echo off
title HomeCinema
echo Starting HomeCinema...
java -jar home-cinema.jar --spring.config.additional-location=file:./config/
if errorlevel 1 pause
"@ | Out-File -Encoding ascii (Join-Path $staging "HomeCinema.bat")

# PowerShell launcher (nicer output)
@"
#Requires -Version 5.1
`$host.UI.RawUI.WindowTitle = 'HomeCinema'
Write-Host 'Starting HomeCinema...' -ForegroundColor Cyan
& java -jar "`$PSScriptRoot\home-cinema.jar" --spring.config.additional-location="file:`$PSScriptRoot/config/"
if (`$LASTEXITCODE -ne 0) { Read-Host 'Press Enter to exit' }
"@ | Out-File -Encoding utf8 (Join-Path $staging "HomeCinema.ps1")

Ok "Staging complete: $staging"

# ── 4. Create ZIP ────────────────────────────────────────────────────────────
Step "Creating distribution ZIP"
New-Item -ItemType Directory -Force $OutputDir | Out-Null
$zipPath = Join-Path $OutputDir "$pkgName.zip"
if (Test-Path $zipPath) { Remove-Item $zipPath -Force }
Compress-Archive -Path $staging -DestinationPath $zipPath -CompressionLevel Optimal
$sizeMb = [math]::Round((Get-Item $zipPath).Length / 1MB, 1)
Ok "Created: $zipPath  ($sizeMb MB)"

# ── 5. Summary ───────────────────────────────────────────────────────────────
Step "Done"
Write-Host @"

  Distribution : $zipPath
  Size         : $sizeMb MB

  To run: extract the ZIP, then double-click HomeCinema.bat
          (or run HomeCinema.ps1 from PowerShell)

"@ -ForegroundColor Green
