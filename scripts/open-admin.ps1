<#
  Opens the HomeCinema admin page, starting the server first when it is not running.
  The desktop shortcut made by autostart.ps1 runs this.
#>
param(
    [string]$Java,
    [int]$Port = 8090,
    [switch]$NoBrowser
)
$ErrorActionPreference = 'Stop'
. "$PSScriptRoot\locate.ps1"

function Test-Server {
    try {
        $null = Invoke-WebRequest -UseBasicParsing "http://localhost:$Port/api/v1/health" -TimeoutSec 3
        return $true
    } catch { return $false }
}

try {
    if (-not (Test-Server)) {
        $server = Find-HomeCinema
        Start-Process (Find-Java $Java) -WorkingDirectory $server.Folder `
            -ArgumentList '-jar', "`"$($server.Jar)`"", "--server.port=$Port"
        $deadline = (Get-Date).AddSeconds(90)
        while (-not (Test-Server)) {
            if ((Get-Date) -gt $deadline) { throw 'The server did not start.' }
            Start-Sleep -Seconds 2
        }
    }
    if (-not $NoBrowser) { Start-Process "http://localhost:$Port/admin" }
} catch {
    # The window is hidden, so a failure has to be shown in a box.
    Add-Type -AssemblyName System.Windows.Forms
    $null = [System.Windows.Forms.MessageBox]::Show("$($_.Exception.Message)", 'HomeCinema')
    exit 1
}
