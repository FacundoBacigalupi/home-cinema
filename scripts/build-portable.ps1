#Requires -Version 5.1
<#
.SYNOPSIS
    Builds the HomeCinema portable Windows distribution.

.DESCRIPTION
    Builds the Spring Boot fat-JAR (which includes the compiled React app),
    then assembles a portable ZIP containing the JAR, FFmpeg binaries,
    a Java runtime, launcher scripts, default config and the TV app if it was built.
    The computer that runs it needs nothing installed.

.PARAMETER SkipFrontend
    Skip the Maven frontend build (useful when web/dist is already up to date).

.PARAMETER FfmpegDir
    Path to a directory containing ffmpeg.exe and ffprobe.exe.
    Defaults to .\tools\ffmpeg  (you must supply these binaries yourself).

.PARAMETER JreDir
    Java 21+ runtime to put inside the package, such as an Eclipse Temurin JRE.
    Defaults to JAVA_HOME.

.PARAMETER OutputDir
    Where to write the distribution ZIP. Defaults to .\dist.

.EXAMPLE
    .\scripts\build-portable.ps1 -FfmpegDir C:\tools\ffmpeg
#>
param(
    [switch]$SkipFrontend,
    [string]$FfmpegDir  = "$PSScriptRoot\..\server\tools\ffmpeg\bin",
    [string]$JreDir     = $env:JAVA_HOME,
    [ValidatePattern('^\d+\.\d+\.\d+$')][string]$Version = '1.0.0',
    [string]$OutputDir  = "$PSScriptRoot\..\dist"
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$root       = Resolve-Path "$PSScriptRoot\.."
$serverDir  = Join-Path $root "server"
$pkgName    = "HomeCinema-$version"
$staging    = Join-Path $OutputDir "staging\$pkgName"

function Step([string]$msg) { Write-Host "`n==> $msg" -ForegroundColor Cyan }
function Ok  ([string]$msg) { Write-Host "    $msg" -ForegroundColor Green }
function Err ([string]$msg) { Write-Host "    ERROR: $msg" -ForegroundColor Red; exit 1 }

# ── 1. Verify prerequisites ──────────────────────────────────────────────────
Step "Checking prerequisites"

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    Err "Maven (mvn) not found on PATH. Install JDK 21 + Maven 3.9+."
}
$javaOutput = (cmd /c "java -version 2>&1") -join ' '
$javaVer = [int]([regex]::Match($javaOutput, '"(\d+)').Groups[1].Value)
if ($javaVer -lt 21) { Err "Java 21+ required (found $javaVer)." }

$ffmpeg  = Join-Path $FfmpegDir "ffmpeg.exe"
$ffprobe = Join-Path $FfmpegDir "ffprobe.exe"
if (-not (Test-Path $ffmpeg))  { Err "ffmpeg.exe not found at $ffmpeg" }
if (-not (Test-Path $ffprobe)) { Err "ffprobe.exe not found at $ffprobe" }
if (-not $JreDir -or -not (Test-Path (Join-Path $JreDir "bin\javaw.exe"))) {
    Err "No Java runtime with bin\javaw.exe to package. Pass -JreDir <folder>."
}
Ok "Java $javaVer, Maven, FFmpeg and the runtime to package are present."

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

# What update.ps1 compares with the published releases
$Version | Out-File -Encoding ascii (Join-Path $staging "version.txt")

# Java runtime, with its licence files
Copy-Item $JreDir (Join-Path $staging "jre") -Recurse

# TV app, offered by the server at /tv.apk
$apk = Join-Path $serverDir "data\tv.apk"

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
    cachePath: ./cache/hls
  poster:
    cachePath: ./cache/posters
"@ | Out-File -Encoding utf8 (Join-Path $configDir "application.yaml")

# Media/data/cache placeholders
foreach ($d in @('media\movies','media\series','media\music','data','cache\hls','cache\posters')) {
    $dir = Join-Path $staging $d
    New-Item -ItemType Directory -Force $dir | Out-Null
    New-Item -ItemType File -Force (Join-Path $dir ".gitkeep") | Out-Null
}

if (Test-Path $apk) { Copy-Item $apk (Join-Path $staging "data\tv.apk") }
if (Test-Path "$apk.version") { Copy-Item "$apk.version" (Join-Path $staging "data\tv.apk.version") }

# Launcher script
@"
@echo off
title HomeCinema
echo Starting HomeCinema...
cd /d "%~dp0"
jre\bin\java.exe -jar home-cinema.jar --spring.config.additional-location=file:./config/
if errorlevel 1 pause
"@ | Out-File -Encoding ascii (Join-Path $staging "HomeCinema.bat")

# PowerShell launcher (nicer output)
@"
#Requires -Version 5.1
`$host.UI.RawUI.WindowTitle = 'HomeCinema'
Write-Host 'Starting HomeCinema...' -ForegroundColor Cyan
Set-Location `$PSScriptRoot
& "`$PSScriptRoot\jre\bin\java.exe" -jar "`$PSScriptRoot\home-cinema.jar" --spring.config.additional-location="file:`$PSScriptRoot/config/"
if (`$LASTEXITCODE -ne 0) { Read-Host 'Press Enter to exit' }
"@ | Out-File -Encoding utf8 (Join-Path $staging "HomeCinema.ps1")

# Install.bat: start with Windows and put the admin shortcut on the desktop
$scriptDir = Join-Path $staging "scripts"
New-Item -ItemType Directory -Force $scriptDir | Out-Null
foreach ($name in 'autostart.ps1', 'open-admin.ps1', 'locate.ps1', 'update.ps1') { Copy-Item "$PSScriptRoot\$name" $scriptDir }
Copy-Item (Join-Path $root "web\public\icon.png") $scriptDir
@"
@echo off
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\autostart.ps1" -Start
pause
"@ | Out-File -Encoding ascii (Join-Path $staging "Install.bat")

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

  To install: extract the ZIP, then double-click Install.bat
          (or HomeCinema.bat to run it just once)

"@ -ForegroundColor Green
