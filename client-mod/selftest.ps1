# Runs the finished HUD jars in the real game (hidden window), a few versions at a time, and prints
# one line per version. Usage: .\selftest.ps1            all versions
#                              .\selftest.ps1 1.20.1 26.3
# Pictures and logs: versions\<mc>\build\selftest.
$root = $PSScriptRoot
$all = Get-ChildItem (Join-Path $root 'versions') -Directory | ForEach-Object { $_.Name }
$list = @(if ($args.Count) { $args } else { $all })
$tasks = @($list | ForEach-Object { ":${_}:selfTest" }) + '--continue'
$start = Get-Date
$list | ForEach-Object { Remove-Item (Join-Path $root "versions\$_\build\selftest\selftest-*.png"), (Join-Path $root "versions\$_\build\selftest\options.txt") -ErrorAction SilentlyContinue }
try { & (Join-Path $root 'build.ps1') @tasks *> (Join-Path $root '.tmp\selftest.log') } catch { }
$bad = 0
foreach ($v in $list) {
    $log = Join-Path $root "versions\$v\build\selftest\logs\latest.log"
    $ok = $false
    $why = 'did not start'
    if ((Test-Path $log) -and (Get-Item $log).LastWriteTime -gt $start) {
        $text = Get-Content $log
        $ok = [bool]($text -match 'SELFTEST OK')
        $why = ($text -match 'SELFTEST|Exception|Error' | Select-Object -Last 1)
    }
    # Values that modules set must not stay in the player's settings after the game has closed.
    $left = Get-Content (Join-Path $root "versions\$v\build\selftest\options.txt") -ErrorAction SilentlyContinue | Where-Object { $_ -match '^(gamma:15|toggleCrouch:true|smoothCamera:true)' }
    if ($ok -and $left) { $ok = $false; $why = "left in options.txt: $left" }
    if ($ok) { "OK    $v" } else { "FAIL  $v  $why"; $bad++ }
}
if ($bad) { exit 1 }
