<#
  Publishes a release that installed servers pick up by themselves: the server and the TV app,
  nothing else. It builds them on this computer, where the signing key is, and uploads them with
  the GitHub CLI.
.EXAMPLE
    .\scripts\release.ps1 -Version 1.1.0 -Sdk C:\Android\Sdk -Jdk C:\Java\jdk-21
#>
param(
    [Parameter(Mandatory)][ValidatePattern('^\d+\.\d{1,2}\.\d{1,2}$')][string]$Version,
    [Parameter(Mandatory)][string]$Sdk,
    [Parameter(Mandatory)][string]$Jdk,
    # Build everything but publish nothing.
    [switch]$DryRun
)
$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent

function Invoke-Step([string]$What, [scriptblock]$Command) {
    Write-Host "==> $What"
    & $Command
    if ($LASTEXITCODE -ne 0) { throw "$What failed." }
}

if (-not $DryRun) {
    if (git -C $root status --porcelain) { throw 'Commit and push your changes first.' }
    Invoke-Step 'Checking GitHub' { git -C $root fetch -q }
    if ((git -C $root rev-parse HEAD) -ne (git -C $root rev-parse '@{u}')) { throw 'Push your commits first.' }
}

# 1.2.3 becomes 10203, so that every release is newer for Android too.
$parts = $Version.Split('.') | ForEach-Object { [int]$_ }
$versionCode = $parts[0] * 10000 + $parts[1] * 100 + $parts[2]

Push-Location (Join-Path $root 'web')
try { Invoke-Step 'Building the web app' { npm run build } } finally { Pop-Location }
Write-Host '==> Building the TV app'
& "$root\tv-app\build.ps1" -Sdk $Sdk -Jdk $Jdk -Out "$root\server\data\tv.apk" -VersionCode $versionCode -VersionName $Version
Invoke-Step 'Building and testing the server' { mvn -f "$root\server\pom.xml" clean package }

$out = Join-Path $root 'dist\release'
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
$null = New-Item -ItemType Directory -Force $out
$server = Join-Path $out 'home-cinema.jar'
$tvApp = Join-Path $out 'homecinema-tv.apk'
Copy-Item (Get-ChildItem "$root\server\target\homecinema-server-*.jar" | Select-Object -First 1).FullName $server
Copy-Item "$root\server\data\tv.apk" $tvApp

if ($DryRun) { Write-Host "Built $out; nothing was published."; return }
Invoke-Step 'Publishing the release' {
    gh release create "v$Version" $server $tvApp `
        --title "HomeCinema $Version" --generate-notes --target (git -C $root rev-parse HEAD)
}
