# Finds the server and Java, both in the repository and in the portable package.

function Find-HomeCinema {
    $root = Split-Path $PSScriptRoot -Parent
    $portable = Join-Path $root 'home-cinema.jar'
    if (Test-Path $portable) { return @{ Folder = $root; Jar = $portable } }
    $server = Join-Path $root 'server'
    $jar = Get-ChildItem (Join-Path $server 'target\homecinema-server-*.jar') -ErrorAction SilentlyContinue | Select-Object -First 1
    if (-not $jar) { throw "No JAR in $server\target. Build it first: cd server; mvn package" }
    return @{ Folder = $server; Jar = $jar.FullName }
}

function Find-Java([string]$Java) {
    # The portable package brings its own.
    $bundled = Join-Path (Split-Path $PSScriptRoot -Parent) 'jre\bin\javaw.exe'
    if (-not $Java -and (Test-Path $bundled)) { $Java = $bundled }
    if (-not $Java) {
        if ($env:JAVA_HOME) { $Java = Join-Path $env:JAVA_HOME 'bin\javaw.exe' }
        else { $Java = (Get-Command javaw -ErrorAction SilentlyContinue).Source }
    }
    if (-not $Java -or -not (Test-Path $Java)) { throw 'Java was not found. Pass -Java <path to javaw.exe>.' }
    return $Java
}
