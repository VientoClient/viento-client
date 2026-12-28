# Builds Viento HUD for Minecraft 1.20 - 1.21.11, one jar per version group (output: versions\<mc>\build\libs). Usage: .\build.ps1 [gradle tasks]
# Keeps Gradle caches and temp files inside this folder (the Windows user path is not ASCII).
$root = $PSScriptRoot
if ($root -match '[^\x00-\x7F]') { throw "Project path must be ASCII: $root" }

$jdk = Get-ChildItem 'C:\Program Files\Eclipse Adoptium' -Directory -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -match '^jdk-?25' } | Sort-Object Name -Descending | Select-Object -First 1
if (-not $jdk) { throw 'Temurin JDK 25 not found (C:\Program Files\Eclipse Adoptium).' }

$tmp = Join-Path $root '.tmp'
New-Item -ItemType Directory -Force $tmp | Out-Null
$env:JAVA_HOME = $jdk.FullName
# The self-test runs older versions with Java 21.
$env:VIENTO_JDK21 = (Get-ChildItem 'C:\Program Files\Eclipse Adoptium' -Directory | Where-Object { $_.Name -match '^jdk-?21' } | Select-Object -Last 1).FullName
$env:GRADLE_USER_HOME = Join-Path $root '.gradle-home'
$env:TMP = $tmp
$env:TEMP = $tmp
$env:JAVA_TOOL_OPTIONS = "-Djava.io.tmpdir=$tmp -Djdk.net.unixdomain.tmpdir=$tmp -Duser.language=en -Duser.country=US -Dfile.encoding=UTF-8"

Push-Location $root
$tasks = @(if ($args.Count -eq 0) { "build" } else { $args })
$ErrorActionPreference = 'Continue'
try {
    & .\gradlew.bat @tasks --console=plain '-Porg.gradle.java.installations.fromEnv=VIENTO_JDK21'
    $code = $LASTEXITCODE
} finally {
    Pop-Location
}
if ($code -ne 0) { throw "Gradle failed (exit $code)" }
Get-ChildItem (Join-Path $root 'versions') -Recurse -Filter 'viento-hud-*.jar' | Where-Object { $_.Name -notmatch 'sources' }
