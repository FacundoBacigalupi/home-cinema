<#
  Keeps a portable installation up to date with the releases published on GitHub.
  A release is applied when nothing is being watched or uploaded; if the new server
  does not start, the previous one is put back. Run by autostart.ps1 with -Watch.
#>
param(
    [switch]$Watch,
    [int]$Port = 8090,
    [string]$Source = 'https://api.github.com/repos/FacundoBacigalupi/home-cinema/releases/latest',
    [int]$EveryMinutes = 30
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12

$root = Split-Path $PSScriptRoot -Parent
$work = Join-Path $root 'update'
$versionFile = Join-Path $root 'version.txt'
$failedFile = Join-Path $root 'update-failed.txt'
$files = 'home-cinema.jar', 'version.txt', 'data\tv.apk', 'data\tv.apk.version'

function Write-Log([string]$Message) {
    $logs = Join-Path $root 'logs'
    $null = New-Item -ItemType Directory -Force $logs
    Add-Content (Join-Path $logs 'update.log') "$(Get-Date -Format 's') $Message"
}

function Get-Server {
    Get-CimInstance Win32_Process -Filter "Name='javaw.exe' OR Name='java.exe'" |
        Where-Object { $_.ExecutablePath -and $_.ExecutablePath.StartsWith((Join-Path $root 'jre'), 'OrdinalIgnoreCase') }
}

function Test-Health {
    try { $null = Invoke-WebRequest -UseBasicParsing "http://localhost:$Port/api/v1/health" -TimeoutSec 3; return $true }
    catch { return $false }
}

# True when the server is off or says that nobody is using it.
function Test-Idle {
    if (-not (Get-Server)) { return $true }
    try { return -not (Invoke-RestMethod "http://localhost:$Port/api/v1/server/busy" -TimeoutSec 5).busy }
    catch { return $false }
}

function Start-Server {
    $process = Start-Process (Join-Path $root 'jre\bin\javaw.exe') -WorkingDirectory $root -PassThru `
        -ArgumentList '-jar', "`"$(Join-Path $root 'home-cinema.jar')`"", "--server.port=$Port"
    $deadline = (Get-Date).AddSeconds(120)
    while ((Get-Date) -lt $deadline) {
        Start-Sleep -Seconds 2
        if (Test-Health) { return $true }
        if ($process.HasExited) { return $false }
    }
    return $false
}

function Stop-Server {
    foreach ($process in Get-Server) {
        Stop-Process -Id $process.ProcessId
        Wait-Process -Id $process.ProcessId -Timeout 30 -ErrorAction SilentlyContinue
    }
}

function Copy-Tree([string]$From, [string]$To, [string[]]$Names) {
    foreach ($name in $Names) {
        $source = Join-Path $From $name
        if (-not (Test-Path $source)) { continue }
        $target = Join-Path $To $name
        $null = New-Item -ItemType Directory -Force (Split-Path $target)
        Copy-Item $source $target -Force
    }
}

function Update-Once {
    $release = Invoke-RestMethod $Source -Headers @{ 'User-Agent' = 'HomeCinema-updater' } -TimeoutSec 30
    $version = "$($release.tag_name)" -replace '^v', ''
    if ($version -notmatch '^\d+\.\d+\.\d+$') { return }
    $current = if (Test-Path $versionFile) { (Get-Content $versionFile -TotalCount 1).Trim() } else { '0.0.0' }
    if ([version]$version -le [version]$current) { return }
    # A version that did not start is not tried again; the next one is.
    if ((Test-Path $failedFile) -and (Get-Content $failedFile -TotalCount 1) -eq $version) { return }
    if (-not (Test-Idle)) { return }

    $server = $release.assets | Where-Object name -eq 'home-cinema.jar'
    $tvApp = $release.assets | Where-Object name -eq 'homecinema-tv.apk'
    if (-not $server -or -not $tvApp) { return }

    if (Test-Path $work) { Remove-Item $work -Recurse -Force }
    $new = Join-Path $work 'new'
    $old = Join-Path $work 'previous'
    $null = New-Item -ItemType Directory -Force (Join-Path $new 'data'), $old
    foreach ($download in @(@($server, 'home-cinema.jar'), @($tvApp, 'data\tv.apk'))) {
        $asset, $name = $download
        $target = Join-Path $new $name
        Invoke-WebRequest -UseBasicParsing $asset.browser_download_url -OutFile $target -TimeoutSec 900
        # GitHub publishes the SHA-256 of every file of a release.
        if ("sha256:$((Get-FileHash $target -Algorithm SHA256).Hash)" -ne $asset.digest) {
            throw "The download of $version is damaged."
        }
    }
    Set-Content (Join-Path $new 'version.txt') $version -Encoding ascii
    # The same number release.ps1 puts inside the APK.
    $parts = $version.Split('.') | ForEach-Object { [int]$_ }
    Set-Content (Join-Path $new 'data\tv.apk.version') ($parts[0] * 10000 + $parts[1] * 100 + $parts[2]) -Encoding ascii

    # Someone may have started watching during the download.
    if (-not (Test-Idle)) { return }
    Write-Log "Updating $current to $version"
    $wasRunning = [bool](Get-Server)
    Stop-Server
    Copy-Tree $root $old $files
    # A new version may change the database, so keep a copy of it too.
    Get-ChildItem (Join-Path $root 'data\homecinema.db*') -ErrorAction SilentlyContinue |
        ForEach-Object { Copy-Item $_.FullName $old }

    Copy-Tree $new $root $files
    if (Start-Server) {
        if (-not $wasRunning) { Stop-Server }
        Write-Log "Updated to $version"
    } else {
        Write-Log "Version $version did not start; going back to $current"
        Stop-Server
        Copy-Tree $old $root $files
        Remove-Item (Join-Path $root 'data\homecinema.db*') -ErrorAction SilentlyContinue
        Get-ChildItem (Join-Path $old 'homecinema.db*') -ErrorAction SilentlyContinue |
            ForEach-Object { Copy-Item $_.FullName (Join-Path $root 'data') }
        Set-Content $failedFile $version -Encoding ascii
        if ($wasRunning) { $null = Start-Server }
    }
}

do {
    try { Update-Once } catch { Write-Log "Update check failed: $($_.Exception.Message)" }
    if ($Watch) { Start-Sleep -Seconds ($EveryMinutes * 60) }
} while ($Watch)
