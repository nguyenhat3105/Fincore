param(
    [string]$EnvFile = '.env.staging',
    [switch]$RemoveVolumes
)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$arguments = @('compose', '--env-file', (Join-Path $root $EnvFile), '-f', (Join-Path $root 'compose.staging.yml'), 'down', '--remove-orphans')
if ($RemoveVolumes) { $arguments += '--volumes' }
& docker @arguments
if ($LASTEXITCODE -ne 0) { throw 'Failed to stop FINCORE local staging.' }
