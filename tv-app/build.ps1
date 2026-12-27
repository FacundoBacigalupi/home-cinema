<#
.SYNOPSIS
    Builds the Android TV app with the SDK tools alone (no Gradle).
.EXAMPLE
    .\build.ps1 -Sdk C:\Android\Sdk -Jdk C:\Java\jdk-21 -Out ..\server\data\tv.apk
#>
param(
    [string]$Sdk = $env:ANDROID_HOME,
    [string]$Jdk = $env:JAVA_HOME,
    [string]$Out = "$PSScriptRoot\build\homecinema-tv.apk",
    # Updates only install over an app signed with the same key, so keep this file.
    [string]$Keystore = "$HOME\homecinema-tv.keystore",
    # The TV offers an update when the server's number is higher. release.ps1 sets both.
    [int]$VersionCode = 10201,
    [string]$VersionName = '1.2.1'
)
$ErrorActionPreference = 'Stop'

function Invoke-Tool([string]$Tool) {
    & $Tool @args
    if ($LASTEXITCODE -ne 0) { throw "$Tool failed with exit code $LASTEXITCODE" }
}

$tools = Get-ChildItem "$Sdk\build-tools" | Sort-Object Name | Select-Object -Last 1 -ExpandProperty FullName
$platform = Get-ChildItem "$Sdk\platforms" | Sort-Object Name | Select-Object -Last 1 -ExpandProperty FullName
$android = "$platform\android.jar"
$env:JAVA_HOME = $Jdk

$build = "$PSScriptRoot\build"
if (Test-Path $build) { Remove-Item $build -Recurse -Force }
New-Item -ItemType Directory -Force "$build\classes", "$build\dex" | Out-Null

# The web app travels inside the APK, to be shown while the server does not answer.
$web = "$PSScriptRoot\..\web\dist"
if (-not (Test-Path "$web\index.html")) { throw "Build the web app first: cd web; npm run build" }
New-Item -ItemType Directory -Force "$build\assets" | Out-Null
Copy-Item $web "$build\assets\web" -Recurse

Invoke-Tool "$tools\aapt2.exe" compile --dir "$PSScriptRoot\res" -o "$build\res.zip"
Invoke-Tool "$tools\aapt2.exe" link -I $android --manifest "$PSScriptRoot\AndroidManifest.xml" `
    --min-sdk-version 23 --target-sdk-version 34 --version-code $versionCode --version-name $versionName `
    -o "$build\unsigned.apk" "$build\res.zip"

$sources = Get-ChildItem "$PSScriptRoot\src" -Recurse -Filter *.java | Select-Object -ExpandProperty FullName
Invoke-Tool "$Jdk\bin\javac.exe" -nowarn -source 8 -target 8 -encoding UTF-8 -classpath $android -d "$build\classes" $sources
$classes = Get-ChildItem "$build\classes" -Recurse -Filter *.class | Select-Object -ExpandProperty FullName
Invoke-Tool "$tools\d8.bat" --min-api 23 --lib $android --output "$build\dex" $classes

Invoke-Tool "$Jdk\bin\jar.exe" -uf "$build\unsigned.apk" -C "$build\dex" classes.dex
# Added with jar because aapt2 on Windows writes nested asset paths with backslashes, which Android cannot open.
Invoke-Tool "$Jdk\bin\jar.exe" -uf "$build\unsigned.apk" -C "$build" assets
Invoke-Tool "$tools\zipalign.exe" -f 4 "$build\unsigned.apk" "$build\aligned.apk"

if (-not (Test-Path $Keystore)) {
    Invoke-Tool "$Jdk\bin\keytool.exe" -genkeypair -keystore $Keystore -storepass homecinema -keypass homecinema `
        -alias homecinema -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=HomeCinema"
}
New-Item -ItemType Directory -Force (Split-Path $Out) | Out-Null
Invoke-Tool "$tools\apksigner.bat" sign --ks $Keystore --ks-pass pass:homecinema --out $Out "$build\aligned.apk"
Invoke-Tool "$tools\apksigner.bat" verify $Out
Set-Content -Path "$Out.version" -Value $versionCode -Encoding ascii
Write-Host "Built $Out (version $versionName)"
