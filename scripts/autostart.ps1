<#
  Starts HomeCinema when you sign in to Windows, without a window.
  Build the JAR first (cd server; mvn package). Run again with -Remove to undo.
#>
param(
    [string]$Java,
    [switch]$Remove,
    [switch]$Start
)
$ErrorActionPreference = 'Stop'

$shortcut = Join-Path ([Environment]::GetFolderPath('Startup')) 'HomeCinema.lnk'
if ($Remove) {
    if (Test-Path $shortcut) { Remove-Item $shortcut }
    Write-Host 'HomeCinema will no longer start with Windows.'
    return
}

$server = Join-Path (Split-Path $PSScriptRoot -Parent) 'server'
$jar = Get-ChildItem (Join-Path $server 'target\homecinema-server-*.jar') -ErrorAction SilentlyContinue | Select-Object -First 1
if (-not $jar) { throw "No JAR in $server\target. Build it first: cd server; mvn package" }

if (-not $Java) {
    if ($env:JAVA_HOME) { $Java = Join-Path $env:JAVA_HOME 'bin\javaw.exe' }
    else { $Java = (Get-Command javaw -ErrorAction SilentlyContinue).Source }
}
if (-not $Java -or -not (Test-Path $Java)) { throw 'Java was not found. Pass -Java <path to javaw.exe>.' }

$link = (New-Object -ComObject WScript.Shell).CreateShortcut($shortcut)
$link.TargetPath = $Java
$link.Arguments = "-jar `"$($jar.FullName)`""
$link.WorkingDirectory = $server
$link.Description = 'HomeCinema server'
$link.Save()
Write-Host "HomeCinema will start when you sign in ($shortcut)."
if ($Start) { Invoke-Item $shortcut }
