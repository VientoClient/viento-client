# Runs the finished (production) jars in the real Forge game with Java 8 on a hidden Windows desktop
# and prints one line per version. Usage: .\selftest.ps1            both versions
#                                        .\selftest.ps1 1.8.9
# Pictures and logs: versions\<mc>\build\selftest.
$root = $PSScriptRoot
$list = @(if ($args.Count) { $args } else { '1.8.9'; '1.12.2' })

& (Join-Path $root 'build.ps1') *> $null
if (-not $?) { throw 'Build failed, run build.ps1.' }

$java = Get-ChildItem 'C:\Program Files\Java', 'C:\Program Files\Eclipse Adoptium' -Directory -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -match '^(jre1\.8|jdk1\.8|jdk-8|jre-8)' } | ForEach-Object { Join-Path $_.FullName 'bin\java.exe' } |
    Where-Object { Test-Path $_ } | Select-Object -Last 1
if (-not $java) { throw 'Java 8 not found.' }

$tmp = Join-Path $root '.tmp'
$game = Join-Path $root '.game'
$env:TMP = $tmp
$env:TEMP = $tmp
Remove-Item Env:\JAVA_TOOL_OPTIONS, Env:\_JAVA_OPTIONS -ErrorAction SilentlyContinue

. (Join-Path $root 'tools\game.ps1')
if (-not ('HiddenDesktop' -as [type])) { Add-Type -Path (Join-Path $root 'tools\HiddenDesktop.cs') }

$bad = 0
foreach ($mc in $list) {
    $why = ''
    $seen = @{ hidden = 0; visible = 0; focus = 0 }
    $out = Join-Path $root "versions\$mc\build\selftest"
    try {
        $g = Get-Game $mc
        $run = Join-Path $root "run\$mc"
        if (Test-Path $run) { Remove-Item $run -Recurse -Force }
        if (Test-Path $out) { Remove-Item $out -Recurse -Force }
        New-Item -ItemType Directory -Force "$run\mods", "$run\config", $out | Out-Null
        Copy-Item (Join-Path $root "versions\$mc\build\libs\viento-hud-$mc-*.jar") "$run\mods" -Exclude '*sources*', '*dev*'

        $options = @('pauseOnLostFocus:false', 'soundCategory_master:0.0', 'fullscreen:false', 'guiScale:2', 'renderDistance:4')
        if ($mc -ne '1.8.9') { $options = @('version:1343', 'tutorialStep:none') + $options }
        [IO.File]::WriteAllLines("$run\options.txt", [string[]]$options)
        [IO.File]::WriteAllText("$run\config\splash.properties", "enabled=false`n")

        # A throwaway developer session, like the run tasks of modding toolchains. It cannot join servers.
        $values = @{
            auth_player_name = 'Dev'; version_name = $mc; game_directory = $run; assets_root = $g.assets
            assets_index_name = $g.assetIndex; auth_uuid = '00000000000000000000000000000000'
            auth_access_token = '0'; user_type = 'legacy'; version_type = 'release'; user_properties = '{}'
        }
        $gameArgs = foreach ($a in $g.arguments.Split(' ')) {
            if ($a -match '^\$\{(\w+)\}$') { $a = $values[$Matches[1]] }
            '"' + $a + '"'
        }
        $jvm = @(
            '-Xmx1G', '-Dviento.selftest=true', '-Dlog4j2.formatMsgNoLookups=true', '-Duser.language=en', '-Duser.country=US', '-Dfile.encoding=UTF-8'
            "`"-Djava.io.tmpdir=$tmp`"", "`"-Djava.library.path=$($g.natives)`""
            '-cp', "`"$($g.classpath)`"", $g.mainClass
        )
        $start = Get-Date
        $id = [HiddenDesktop]::Start($java, ($jvm + $gameArgs) -join ' ', $run, "$out\stdout.log")
        $process = Get-Process -Id $id
        $null = $process.Handle
        try {
            while (-not $process.WaitForExit(250)) {
                $seen.hidden = [Math]::Max($seen.hidden, [HiddenDesktop]::OnHiddenDesktop($id))
                $seen.visible += [HiddenDesktop]::VisibleOnUserDesktop($id)
                if ([HiddenDesktop]::HasFocus($id)) { $seen.focus++ }
                if (((Get-Date) - $start).TotalSeconds -gt 300) { $why = 'timed out'; break }
            }
        } finally {
            if (-not $process.HasExited) { $process.Kill(); $process.WaitForExit() }
        }

        $log = "$run\logs\latest.log"
        if (Test-Path $log) { Copy-Item $log "$out\latest.log" }
        if (Test-Path "$run\screenshots") { Copy-Item "$run\screenshots\selftest-*.png" $out }
        # stdout has everything from the start; latest.log of old Forge does not always.
        $text = @(Get-Content "$out\stdout.log")
        $errors = @($text -match 'SELFTEST FAIL|Exception caught during firing event|Reported exception thrown|Crash Report')
        if (-not $why) {
            if ($errors.Count) { $why = $errors[0] }
            elseif (-not ($text -match 'SELFTEST OK')) { $why = "no SELFTEST OK (exit $($process.ExitCode)), see $out" }
            elseif ($seen.visible -or $seen.focus) { $why = 'the game window reached the user desktop' }
        }
        $seconds = [int]((Get-Date) - $start).TotalSeconds
    } catch {
        $why = "$_"
    }
    if ($why) { "FAIL  $mc  $why"; $bad++ }
    else { "OK    $mc  ${seconds}s, windows: $($seen.hidden) hidden, $($seen.visible) on the user desktop, focus taken: $($seen.focus)" }
}
[HiddenDesktop]::Close()
if ($bad) { exit 1 }
