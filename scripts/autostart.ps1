<#
  Installs HomeCinema for this Windows user: it starts when you sign in, without a window,
  and a desktop shortcut opens its admin page. Run again with -Remove to undo.
  In the repository, build the JAR first (cd server; mvn package).
#>
param(
    [string]$Java,
    [switch]$Remove,
    [switch]$Start
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\locate.ps1"

$startup = Join-Path ([Environment]::GetFolderPath('Startup')) 'HomeCinema.lnk'
$desktop = Join-Path ([Environment]::GetFolderPath('Desktop')) 'HomeCinema Admin.lnk'
$updater = Join-Path ([Environment]::GetFolderPath('Startup')) 'HomeCinema Updater.lnk'
if ($Remove) {
    foreach ($shortcut in $startup, $desktop, $updater) { if (Test-Path $shortcut) { Remove-Item $shortcut } }
    Write-Host 'HomeCinema will no longer start with Windows.'
    return
}

$server = Find-HomeCinema
$Java = Find-Java $Java
$shell = New-Object -ComObject WScript.Shell

$link = $shell.CreateShortcut($startup)
$link.TargetPath = $Java
$link.Arguments = "-jar `"$($server.Jar)`""
$link.WorkingDirectory = $server.Folder
$link.Description = 'HomeCinema server'
$link.Save()

# A shortcut needs an .ico file; one that holds the PNG inside is enough.
$icon = $null
$png = @("$PSScriptRoot\icon.png", "$PSScriptRoot\..\web\public\icon.png") | Where-Object { Test-Path $_ } | Select-Object -First 1
if ($png) {
    Add-Type -AssemblyName System.Drawing
    $source = [System.Drawing.Image]::FromFile((Resolve-Path $png))
    $small = New-Object System.Drawing.Bitmap $source, 256, 256
    $data = New-Object System.IO.MemoryStream
    $small.Save($data, [System.Drawing.Imaging.ImageFormat]::Png)
    $source.Dispose(); $small.Dispose()
    $icon = Join-Path $env:LOCALAPPDATA 'HomeCinema\homecinema.ico'
    $null = New-Item -ItemType Directory -Force (Split-Path $icon)
    $file = New-Object System.IO.BinaryWriter ([System.IO.File]::Create($icon))
    # Header and one directory entry: 256x256 (written as 0), 32 bits, then the PNG.
    $file.Write([byte[]](0, 0, 1, 0, 1, 0, 0, 0, 0, 0, 1, 0, 32, 0))
    $file.Write([uint32]$data.Length)
    $file.Write([uint32]22)
    $file.Write($data.ToArray())
    $file.Close()
}

$link = $shell.CreateShortcut($desktop)
$link.TargetPath = "$env:SystemRoot\System32\WindowsPowerShell\v1.0\powershell.exe"
$link.Arguments = "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$PSScriptRoot\open-admin.ps1`" -Java `"$Java`""
$link.WindowStyle = 7
$link.Description = 'HomeCinema admin'
if ($icon) { $link.IconLocation = "$icon,0" }
$link.Save()

# Installed packages keep themselves up to date; a copy of the repository is updated with git.
if (Test-Path (Join-Path $server.Folder 'version.txt')) {
    $link = $shell.CreateShortcut($updater)
    $link.TargetPath = "$env:SystemRoot\System32\WindowsPowerShell\v1.0\powershell.exe"
    $link.Arguments = "-NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File `"$PSScriptRoot\update.ps1`" -Watch"
    $link.WindowStyle = 7
    $link.Description = 'HomeCinema updates'
    $link.Save()
    if ($Start) { Invoke-Item $updater }
}

Write-Host "HomeCinema will start when you sign in, and '$([IO.Path]::GetFileNameWithoutExtension($desktop))' is on the desktop."
if ($Start) { Invoke-Item $startup }
