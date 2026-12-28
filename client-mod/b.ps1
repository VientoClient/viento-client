# Compiles and lists only the errors. Usage: .\b.ps1 [gradle tasks]
$ErrorActionPreference = 'Continue'
$log = Join-Path $PSScriptRoot '.tmp\b.log'
try { & (Join-Path $PSScriptRoot 'build.ps1') @args *> $log } catch { }
Select-String -Path $log -Pattern '^e: |error:|FAILED|^BUILD|Could not|No matching|Caused by' | Select-Object -First 80 | ForEach-Object { $_.Line.Replace("$PSScriptRoot\", '') }
