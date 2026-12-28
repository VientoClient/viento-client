# Puts every HUD jar into the client (src-tauri\resources\hud), see src-tauri\src\hud.rs for the names:
#   <mc>.jar        Fabric and Quilt; from 26.1 all loaders
#   <mc>-forge.jar  Forge up to 1.20.4 (and the old Forge versions of client-mod-legacy)
#   <mc>-moj.jar    NeoForge, and Forge from 1.20.6
# Usage: .\release.ps1            builds everything first
#        .\release.ps1 -NoBuild   only copies
param([switch]$NoBuild)
$root = $PSScriptRoot
$legacy = Join-Path $root '..\client-mod-legacy'
if (-not $NoBuild) {
    & (Join-Path $root 'build.ps1') build | Out-Null
    & (Join-Path $legacy 'build.ps1') | Out-Null
}
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem

# Keeps only the metadata of the loaders the jar is for (bridges like Kilt and Connector would read the other one too).
# Folder entries stay: Forge 1.17.1 finds no texts and pictures without them.
# Stored without compression: the installer packs the many similar jars far better that way.
function Copy-Jar($from, $to, $drop) {
    if (-not (Test-Path $from)) { throw "missing: $from" }
    if (Test-Path $to) { Remove-Item $to }
    $in = [IO.Compression.ZipFile]::OpenRead($from)
    $out = [IO.Compression.ZipFile]::Open($to, 'Create')
    try {
        foreach ($e in $in.Entries | Where-Object { $drop -notcontains $_.FullName }) {
            $new = $out.CreateEntry($e.FullName, 'NoCompression')
            $new.LastWriteTime = [DateTimeOffset]'2026-01-01'
            $a = $e.Open(); $b = $new.Open()
            try { $a.CopyTo($b) } finally { $b.Dispose(); $a.Dispose() }
        }
    } finally { $out.Dispose(); $in.Dispose() }
}

$forgeMeta = 'META-INF/mods.toml', 'META-INF/neoforge.mods.toml', 'pack.mcmeta'
$out = Join-Path $root '..\src-tauri\resources\hud'
New-Item -ItemType Directory -Force $out | Out-Null
$version = ((Get-Content (Join-Path $root 'gradle.properties')) -match '^mod_version=')[0].Split('=')[1]
$made = @()
$versions = [regex]::Matches((Get-Content (Join-Path $root 'settings.gradle.kts') -Raw), '"(\d+\.\d+(\.\d+)?)"[,\s]') | ForEach-Object { $_.Groups[1].Value } | Where-Object { $_ -ne '0.10.1' } | Select-Object -Unique
foreach ($mc in $versions) {
    $dir = Join-Path $root "versions\$mc\build"
    $jar = "$dir\libs\viento-hud-$mc-$version"
    $dev = "$dir\devlibs\viento-hud-$mc-$version-dev.jar"
    if ($mc -like '2*') { Copy-Jar "$jar.jar" "$out\$mc.jar" @(); $made += "$mc.jar"; continue }
    Copy-Jar "$jar.jar" "$out\$mc.jar" $forgeMeta
    $made += "$mc.jar"
    if (Test-Path "$jar-forge.jar") { Copy-Jar "$jar-forge.jar" "$out\$mc-forge.jar" @('fabric.mod.json', 'META-INF/neoforge.mods.toml'); $made += "$mc-forge.jar" }
    if ([version]$mc -ge [version]'1.20.2') { Copy-Jar $dev "$out\$mc-moj.jar" @('fabric.mod.json'); $made += "$mc-moj.jar" }
}
foreach ($mc in '1.8.9', '1.12.2') {
    Copy-Jar "$legacy\versions\$mc\build\libs\viento-hud-$mc-$version.jar" "$out\$mc-forge.jar" @()
    $made += "$mc-forge.jar"
}
Get-ChildItem $out -Filter *.jar | Where-Object { $made -notcontains $_.Name } | Remove-Item
"$($made.Count) jars, $([math]::Round((Get-ChildItem $out | Measure-Object Length -Sum).Sum / 1MB, 1)) MB"
