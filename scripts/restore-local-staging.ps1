param(
    [Parameter(Mandatory)][string]$BackupFile,
    [ValidatePattern('^[a-z][a-z0-9_]{0,62}$')][string]$TargetDatabase = 'fincore_restore',
    [string]$EnvFile = '.env.staging',
    [switch]$RemoveAfterVerification
)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$envPath = Join-Path $root $EnvFile
$composeFile = Join-Path $root 'compose.staging.yml'
$backupPath = if ([IO.Path]::IsPathRooted($BackupFile)) { $BackupFile } else { Join-Path $root $BackupFile }
$checksumPath = "$backupPath.sha256"
$manifestPath = $backupPath -replace '\.dump$', '.manifest.json'

if (-not (Test-Path -LiteralPath $backupPath)) { throw "Backup file does not exist: $backupPath" }
if (-not (Test-Path -LiteralPath $checksumPath)) { throw "Checksum file does not exist: $checksumPath" }
if (-not (Test-Path -LiteralPath $manifestPath)) { throw "Manifest file does not exist: $manifestPath" }
if ((Get-Item -LiteralPath $backupPath).Length -le 0) { throw 'Backup file is empty.' }

$expectedChecksum = ((Get-Content -LiteralPath $checksumPath -Raw).Trim() -split '\s+')[0].ToLowerInvariant()
$actualChecksum = (Get-FileHash -Algorithm SHA256 -LiteralPath $backupPath).Hash.ToLowerInvariant()
if ($actualChecksum -ne $expectedChecksum) { throw 'Backup SHA-256 checksum does not match.' }
$manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
if ($manifest.sha256.ToLowerInvariant() -ne $actualChecksum) { throw 'Backup manifest SHA-256 does not match.' }
if ($TargetDatabase -eq [string]$manifest.database) { throw "Refusing to restore over the source database $($manifest.database)." }

Set-Location $root
$containerId = (& docker compose --env-file $envPath -f $composeFile ps -q postgres).Trim()
if ($LASTEXITCODE -ne 0 -or -not $containerId) { throw 'PostgreSQL local staging container is not running.' }
$databaseUser = (& docker exec $containerId printenv POSTGRES_USER).Trim()
if (-not $databaseUser) { throw 'PostgreSQL container is missing POSTGRES_USER.' }
$existsOutput = @(& docker exec $containerId psql --username $databaseUser --dbname $manifest.database --tuples-only --no-align --command "SELECT 1 FROM pg_database WHERE datname = '$TargetDatabase'")
$exists = [string]::Join('', $existsOutput).Trim()
if ($LASTEXITCODE -ne 0) { throw 'Unable to inspect target database.' }
if ($exists -eq '1') { throw "Target database already exists: $TargetDatabase" }

$containerBackup = "/tmp/restore-$([guid]::NewGuid().ToString('N')).dump"
$created = $false
try {
    & docker cp $backupPath "${containerId}:$containerBackup"
    if ($LASTEXITCODE -ne 0) { throw 'Failed to copy backup into PostgreSQL container.' }
    & docker exec $containerId createdb --username $databaseUser $TargetDatabase
    if ($LASTEXITCODE -ne 0) { throw "Failed to create target database $TargetDatabase." }
    $created = $true
    & docker exec $containerId pg_restore --exit-on-error --no-owner --no-privileges --username $databaseUser --dbname $TargetDatabase $containerBackup
    if ($LASTEXITCODE -ne 0) { throw "Restore failed for database $TargetDatabase." }

    & (Join-Path $PSScriptRoot 'verify-restored-database.ps1') -Database $TargetDatabase -EnvFile $EnvFile -ManifestFile $manifestPath
    if ($LASTEXITCODE -ne 0) { throw 'Restored database verification failed.' }
    Write-Host "Restore drill passed for database $TargetDatabase. Source database was not modified."
} catch {
    if ($created) { & docker exec $containerId dropdb --if-exists --force --username $databaseUser $TargetDatabase 2>$null | Out-Null }
    throw
} finally {
    & docker exec $containerId rm -f $containerBackup 2>$null | Out-Null
}

if ($RemoveAfterVerification) {
    & docker exec $containerId dropdb --if-exists --force --username $databaseUser $TargetDatabase
    if ($LASTEXITCODE -ne 0) { throw "Verification passed, but cleanup failed for $TargetDatabase." }
    Write-Host "Removed verified database $TargetDatabase."
}
