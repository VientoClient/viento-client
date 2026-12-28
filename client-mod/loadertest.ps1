# Runs the finished HUD jars in the real game with a loader installed by Viento itself (debug build of the app,
# "cargo build" first), on a hidden Windows desktop. Prints one line per loader and version.
# -mods <folder>: also load the mods of a real profile (they are only copied); "{spec}" in it becomes <loader>-<mc>.
# Usage: .\loadertest.ps1 forge:1.20.1 neoforge:1.21.1 ...     Logs and pictures: .loadertest\<loader>-<mc>
[CmdletBinding(PositionalBinding = $false)]
param([Parameter(ValueFromRemainingArguments)][string[]]$list, [int]$jobs = 3, [string]$app, [string]$mods, [string]$name)
$root = $PSScriptRoot
if (-not $app) { $app = Join-Path $root '..\src-tauri\target\debug\viento-client.exe' }
$work = Join-Path $root '.loadertest'
$tmp = Join-Path $root '.tmp'
New-Item -ItemType Directory -Force $work, $tmp | Out-Null
$env:TMP = $env:TEMP = $tmp
Remove-Item Env:\JAVA_TOOL_OPTIONS, Env:\_JAVA_OPTIONS -ErrorAction SilentlyContinue
if (-not ('HiddenDesktop' -as [type])) { Add-Type -Path (Join-Path $root 'tools\HiddenDesktop.cs') }

function Get-Number($v) { [version]$(if ($v.Split('.').Count -lt 2) { "$v.0" } else { $v }) }

# The jar Viento would pick (same rules as src-tauri\src\hud.rs), as release.ps1 made it.
function Get-HudJar($loader, $mc) {
    $n = Get-Number $mc
    $hud = Join-Path $root '..\src-tauri\resources\hud'
    $build = Get-ChildItem $hud -Filter *.jar | ForEach-Object { ($_.BaseName -split '-')[0] } | Select-Object -Unique |
        Where-Object { (Get-Number $_) -ge $n } | Sort-Object { Get-Number $_ } | Select-Object -First 1
    $kind = if ($loader -eq 'fabric' -or $loader -eq 'quilt' -or $n.Major -ge 26) { '' }
        elseif ($loader -eq 'forge' -and $n -le [version]'1.20.4') { '-forge' } else { '-moj' }
    Join-Path $hud "$build$kind.jar"
}

# The Fabric API a player of this exact version gets: the newest one Modrinth lists for it (kept in .tmp\fabric-api).
function Get-FabricApi($mc) {
    $dir = Join-Path $tmp "fabric-api\$mc"
    $jar = Get-ChildItem $dir -Filter *.jar -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($jar) { return $jar.FullName }
    New-Item -ItemType Directory -Force $dir | Out-Null
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    $all = Invoke-RestMethod "https://api.modrinth.com/v2/project/fabric-api/version?game_versions=[%22$mc%22]&loaders=[%22fabric%22]" -UseBasicParsing
    $file = @($all | Sort-Object date_published -Descending)[0].files | Sort-Object primary -Descending | Select-Object -First 1
    $part = Join-Path $dir 'download.part'
    Invoke-WebRequest $file.url -OutFile $part -UseBasicParsing
    if ((Get-FileHash $part -Algorithm SHA1).Hash -ne $file.hashes.sha1) { throw "Fabric API for $mc is damaged" }
    Move-Item $part (Join-Path $dir 'fabric-api.jar')
    Join-Path $dir 'fabric-api.jar'
}

$waiting = [Collections.ArrayList]@($list)
$running = @()
$bad = 0
while ($waiting.Count -or $running.Count) {
    if ($waiting.Count -and $running.Count -lt $jobs) {
        $spec = $waiting[0]
        $waiting.RemoveAt(0)
        $loader, $mc = $spec.Split(':')
        $dir = Join-Path $work "$loader-$mc$(if ($mods) { "-mods$name" })"
        $cmd = Join-Path $work "$loader-$mc.json"
        if (-not (Test-Path $cmd)) {
            $env:VIENTO_SELFTEST_INSTALL = $spec
            $env:VIENTO_SELFTEST_ARGS = $cmd
            $p = Start-Process $app -PassThru -Wait -WindowStyle Hidden -RedirectStandardOutput "$work\$loader-$mc.install.log" -RedirectStandardError "$work\$loader-$mc.install.err"
            Remove-Item Env:\VIENTO_SELFTEST_INSTALL, Env:\VIENTO_SELFTEST_ARGS
        }
        if (-not (Test-Path $cmd)) {
            "FAIL  $spec  install: $(Get-Content "$work\$loader-$mc.install.log" -Tail 2)"
            $bad++
            continue
        }
        if (Test-Path $dir) { Remove-Item $dir -Recurse -Force }
        New-Item -ItemType Directory -Force "$dir\mods", "$dir\config" | Out-Null
        Copy-Item (Get-HudJar $loader $mc) "$dir\mods\viento-hud.jar"
        if ($mods) { Get-ChildItem -LiteralPath $mods.Replace('{spec}', "$loader-$mc") -Filter *.jar | Where-Object Name -notlike 'viento-hud*' | Copy-Item -Destination "$dir\mods" }
        if ($mods -and (Test-Path "$($mods.Replace('{spec}', "$loader-$mc"))\..\emotes")) { Copy-Item "$($mods.Replace('{spec}', "$loader-$mc"))\..\emotes" $dir -Recurse }
        if (($mods -and (Test-Path "$dir\mods\*fabric*api*.jar")) -or (Test-Path "$dir\mods\*qsl*.jar")) { }
        elseif ($loader -eq 'fabric' -or $loader -eq 'quilt') { Copy-Item (Get-FabricApi $mc) "$dir\mods" }
        [IO.File]::WriteAllText("$dir\config\fml.toml", "earlyWindowControl = false`n")
        [IO.File]::WriteAllLines("$dir\options.txt", [string[]]@('version:1343', 'pauseOnLostFocus:false', 'soundCategory_master:0.0', 'guiScale:2', 'renderDistance:4', 'tutorialStep:none', 'skipMultiplayerWarning:true', 'onboardAccessibility:false'))
        $c = Get-Content $cmd -Raw -Encoding UTF8 | ConvertFrom-Json
        $old = $c.cwd
        $line = foreach ($a in $c.args) { '"' + $a.Replace($old, $dir).Replace('"', '\"') + '"' }
        if ($mods) { $line = $line -replace '^"-Xmx\d+[MmGg]"$', '"-Xmx6G"' }
        $jvm = '-Dviento.selftest=true', '-Dfml.earlyprogresswindow=false', "-Djava.io.tmpdir=$tmp", "-Djdk.net.unixdomain.tmpdir=$tmp"
        $java = $c.java -replace 'javaw\.exe$', 'java.exe'
        $id = [HiddenDesktop]::Start($java, (($jvm + $line) -join ' '), $dir, "$dir\stdout.log")
        $process = Get-Process -Id $id
        $null = $process.Handle
        $running += @{ spec = $spec; dir = $dir; process = $process; start = Get-Date; seen = 0 }
        continue
    }
    Start-Sleep -Milliseconds 300
    $still = @()
    foreach ($r in $running) {
        $r.seen += [HiddenDesktop]::VisibleOnUserDesktop($r.process.Id)
        $seconds = [int]((Get-Date) - $r.start).TotalSeconds
        # A loader that refuses the mods only shows an error window and waits.
        $refused = -not $r.process.HasExited -and $seconds -gt 20 -and (Select-String -LiteralPath "$($r.dir)\stdout.log" -Pattern 'FormattedException' -Quiet)
        if (-not $refused -and -not $r.process.HasExited -and $seconds -lt $(if ($mods) { 600 } else { 240 })) { $still += $r; continue }
        if (-not $r.process.HasExited) { $r.process.Kill(); $r.process.WaitForExit() }
        $text = @(Get-Content "$($r.dir)\stdout.log")
        if ($text -match 'SELFTEST OK') { "OK    $($r.spec)  ${seconds}s, windows on the user desktop: $($r.seen)" }
        else {
            $why = $text -match 'SELFTEST|Exception|Error|InvalidMixin' | Select-Object -Last 3
            "FAIL  $($r.spec)  ${seconds}s  $($why -join ' // ')"
            $bad++
        }
    }
    $running = $still
}
[HiddenDesktop]::Close()
if ($bad) { exit 1 }
