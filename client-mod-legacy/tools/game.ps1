# Downloads a production Forge client into .game (Mojang and Forge servers, SHA-1 checked) and returns
# what is needed to start it: classpath, main class, game arguments, natives folder. Dot-sourced by selftest.ps1.
# Sounds are skipped: the self-test runs muted.
Add-Type -AssemblyName System.IO.Compression.FileSystem
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$ForgeMaven = 'https://maven.minecraftforge.net/'
$ForgeBuilds = @{ '1.8.9' = '1.8.9-11.15.1.2318-1.8.9'; '1.12.2' = '1.12.2-14.23.5.2860' }

function Test-Sha1($path, $sha1) {
    # $sha1 may list several accepted values (old Forge profiles do).
    (Test-Path $path) -and ((-not $sha1) -or @($sha1) -contains (Get-FileHash $path -Algorithm SHA1).Hash)
}

# Downloads many files at once. Items: @{ url; path; sha1 }
function Save-Files($items) {
    $missing = @($items | Where-Object { -not (Test-Sha1 $_.path $_.sha1) })
    if (-not $missing.Count) { return }
    $config = Join-Path $tmp 'curl.txt'
    $lines = foreach ($f in $missing) {
        'url = "' + $f.url + '"'
        'output = "' + $f.path.Replace('\', '/') + '"'
    }
    [IO.File]::WriteAllLines($config, [string[]]$lines)
    & curl.exe -sSfL --retry 3 --parallel --parallel-max 24 --create-dirs -K $config
    if ($LASTEXITCODE -ne 0) { throw "Download failed (curl $LASTEXITCODE)" }
    foreach ($f in $missing) { if (-not (Test-Sha1 $f.path $f.sha1)) { throw "Bad checksum: $($f.url)" } }
}

function Read-Json($path) { Get-Content $path -Raw -Encoding UTF8 | ConvertFrom-Json }

function Test-Rules($lib) {
    if (-not $lib.rules) { return $true }
    $allow = $false
    foreach ($r in $lib.rules) {
        if ((-not $r.os) -or $r.os.name -eq 'windows') { $allow = $r.action -eq 'allow' }
    }
    $allow
}

function ConvertTo-MavenPath($name) {
    $p = $name.Split(':')
    $file = $p[1] + '-' + $p[2]
    if ($p.Count -gt 3) { $file += '-' + $p[3] }
    $p[0].Replace('.', '/') + '/' + $p[1] + '/' + $p[2] + '/' + $file + '.jar'
}

function Expand-Entry($zip, $entry, $path) {
    New-Item -ItemType Directory -Force (Split-Path $path) | Out-Null
    [IO.Compression.ZipFileExtensions]::ExtractToFile($zip.GetEntry($entry), $path, $true)
}

function Get-Game($mc) {
    $libs = Join-Path $game 'libraries'
    $verDir = Join-Path $game "versions\$mc"
    $assets = Join-Path $game 'assets'
    $natives = Join-Path $verDir 'natives'
    New-Item -ItemType Directory -Force $verDir, $natives | Out-Null

    $json = Join-Path $verDir "$mc.json"
    if (-not (Test-Path $json)) {
        $all = Invoke-RestMethod 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json'
        $entry = $all.versions | Where-Object { $_.id -eq $mc }
        Save-Files @(@{ url = $entry.url; path = $json; sha1 = $entry.sha1 })
    }
    $vanilla = Read-Json $json
    $client = Join-Path $verDir "$mc.jar"

    $files = @(@{ url = $vanilla.downloads.client.url; path = $client; sha1 = $vanilla.downloads.client.sha1 })
    $classpath = [ordered]@{}
    $nativeJars = @()
    foreach ($lib in $vanilla.libraries) {
        if (-not (Test-Rules $lib)) { continue }
        $a = $lib.downloads.artifact
        if ($a) {
            $path = Join-Path $libs $a.path
            $files += @{ url = $a.url; path = $path; sha1 = $a.sha1 }
            $p = $lib.name.Split(':')
            $classpath["$($p[0]):$($p[1])"] = $path
        }
        if ($lib.natives.windows) {
            $key = $lib.natives.windows.Replace('${arch}', '64')
            $n = $lib.downloads.classifiers.$key
            $path = Join-Path $libs $n.path
            $files += @{ url = $n.url; path = $path; sha1 = $n.sha1 }
            $nativeJars += $path
        }
    }

    $index = Join-Path $assets "indexes\$($vanilla.assetIndex.id).json"
    Save-Files @(@{ url = $vanilla.assetIndex.url; path = $index; sha1 = $vanilla.assetIndex.sha1 })
    $seen = @{}
    foreach ($o in (Read-Json $index).objects.PSObject.Properties) {
        if ($o.Name -like 'minecraft/sounds/*') { continue }
        $h = $o.Value.hash
        if ($seen[$h]) { continue }
        $seen[$h] = $true
        $path = Join-Path $assets "objects\$($h.Substring(0, 2))\$h"
        if (-not (Test-Path $path)) {
            $files += @{ url = "https://resources.download.minecraft.net/$($h.Substring(0, 2))/$h"; path = $path; sha1 = $h }
        }
    }

    # Forge: what the official installer would put in place.
    $build = $ForgeBuilds[$mc]
    $installer = Join-Path $verDir "forge-$build-installer.jar"
    if (-not (Test-Path $installer)) {
        $url = "${ForgeMaven}net/minecraftforge/forge/$build/forge-$build-installer.jar"
        $sha = (& curl.exe -sSfL "$url.sha1")
        Save-Files @(@{ url = $url; path = $installer; sha1 = $sha })
    }
    $zip = [IO.Compression.ZipFile]::OpenRead($installer)
    try {
        $profileJson = Join-Path $verDir 'forge.json'
        if ($zip.GetEntry('version.json')) {
            Expand-Entry $zip 'version.json' $profileJson
            $forge = Read-Json $profileJson
        } else {
            Expand-Entry $zip 'install_profile.json' $profileJson
            $old = Read-Json $profileJson
            $forge = $old.versionInfo
            $universal = Join-Path $libs (ConvertTo-MavenPath $old.install.path)
            Expand-Entry $zip $old.install.filePath $universal
        }
        $forgeCp = [ordered]@{}
        foreach ($lib in $forge.libraries) {
            $p = $lib.name.Split(':')
            $key = "$($p[0]):$($p[1])"
            $rel = ConvertTo-MavenPath $lib.name
            $path = Join-Path $libs $rel
            if ($old -and $lib.name -eq $old.install.path) {
                # extracted above
            } elseif ($lib.downloads.artifact) {
                $a = $lib.downloads.artifact
                if ($a.url) { $files += @{ url = $a.url; path = $path; sha1 = $a.sha1 } }
                else { Expand-Entry $zip "maven/$rel" $path }
            } else {
                if ($lib.clientreq -eq $false) { continue }
                if ($classpath.Contains($key) -and $classpath[$key] -eq $path) { continue }
                $base = 'https://libraries.minecraft.net/'
                if ($lib.url) { $base = $ForgeMaven }
                $sha = $lib.checksums
                if ((-not $sha) -and (-not (Test-Path $path))) {
                    $sha = "$(& curl.exe -sSfL "$base$rel.sha1")".Trim().Substring(0, 40)
                    if ($LASTEXITCODE -ne 0) { throw "No checksum for $($lib.name)" }
                }
                $files += @{ url = "$base$rel"; path = $path; sha1 = $sha }
            }
            $forgeCp[$key] = $path
        }
    } finally {
        $zip.Dispose()
    }
    Save-Files $files

    foreach ($jar in $nativeJars) {
        $z = [IO.Compression.ZipFile]::OpenRead($jar)
        try {
            foreach ($e in $z.Entries | Where-Object { $_.Name -like '*.dll' }) {
                [IO.Compression.ZipFileExtensions]::ExtractToFile($e, (Join-Path $natives $e.Name), $true)
            }
        } finally { $z.Dispose() }
    }

    # Forge's library versions win over the vanilla ones.
    $cp = @($forgeCp.Values) + @($classpath.Keys | Where-Object { -not $forgeCp.Contains($_) } | ForEach-Object { $classpath[$_] }) + $client
    @{
        classpath = $cp -join ';'
        mainClass = $forge.mainClass
        arguments = $forge.minecraftArguments
        natives = $natives
        assets = $assets
        assetIndex = $vanilla.assetIndex.id
    }
}
