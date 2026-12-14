param(
    [string]$EnvFile = '.env.staging',
    [string]$OutputDirectory = 'backups/local-staging'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$envPath = Join-Path $root $EnvFile
$composeFile = Join-Path $root 'compose.staging.yml'
$backupDirectory = Join-Path $root $OutputDirectory

if (-not (Test-Path -LiteralPath $envPath)) { throw "Environment file does not exist: $envPath" }
New-Item -ItemType Directory -Force -Path $backupDirectory | Out-Null
Set-Location $root

$containerId = (& docker compose --env-file $envPath -f $composeFile ps -q postgres).Trim()
if ($LASTEXITCODE -ne 0 -or -not $containerId) { throw 'PostgreSQL local staging container is not running.' }

$health = (& docker inspect --format '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' $containerId).Trim()
if ($LASTEXITCODE -ne 0 -or $health -ne 'healthy') { throw "PostgreSQL is not healthy: $health" }
$databaseUser = (& docker exec $containerId printenv POSTGRES_USER).Trim()
$databaseName = (& docker exec $containerId printenv POSTGRES_DB).Trim()
if (-not $databaseUser -or -not $databaseName) { throw 'PostgreSQL container is missing database identity variables.' }

$timestamp = Get-Date -Format 'yyyyMMdd_HHmmss'
$baseName = "fincore_$timestamp"
$backupPath = Join-Path $backupDirectory "$baseName.dump"
$checksumPath = "$backupPath.sha256"
$manifestPath = Join-Path $backupDirectory "$baseName.manifest.json"
$containerBackup = "/tmp/$baseName.dump"
$containerSql = "/tmp/verify-$([guid]::NewGuid().ToString('N')).sql"

try {
    & docker exec $containerId sh -c 'pg_dump --format=custom --compress=9 --no-owner --no-privileges --schema=fincore --username="$POSTGRES_USER" --dbname="$POSTGRES_DB" --file="$1"' -- $containerBackup
    if ($LASTEXITCODE -ne 0) { throw 'PostgreSQL backup failed.' }

    & docker cp "${containerId}:$containerBackup" $backupPath
    if ($LASTEXITCODE -ne 0) { throw 'Failed to copy PostgreSQL backup to the host.' }
    if ((Get-Item -LiteralPath $backupPath).Length -le 0) { throw 'Backup file is empty.' }

    $checksum = (Get-FileHash -Algorithm SHA256 -LiteralPath $backupPath).Hash.ToLowerInvariant()
    Set-Content -LiteralPath $checksumPath -Encoding ascii -Value "$checksum  $baseName.dump"

    & docker cp (Join-Path $root 'scripts/sql/verify-restored-database.sql') "${containerId}:$containerSql"
    if ($LASTEXITCODE -ne 0) { throw 'Failed to copy integrity SQL into PostgreSQL container.' }
    $metadata = @{}
    $lines = & docker exec $containerId psql --username $databaseUser --dbname $databaseName --tuples-only --no-align --set ON_ERROR_STOP=1 --file $containerSql
    if ($LASTEXITCODE -ne 0) { throw 'Source database integrity verification failed before backup manifest creation.' }
    foreach ($line in $lines) {
        if ($line -match '^([^=]+)=(.*)$') { $metadata[$Matches[1]] = $Matches[2] }
    }

    $commit = (& git rev-parse HEAD 2>$null).Trim()
    $manifest = [ordered]@{
        formatVersion = 1
        createdAtUtc = (Get-Date).ToUniversalTime().ToString('o')
        database = $databaseName
        schema = 'fincore'
        sha256 = $checksum
        file = "$baseName.dump"
        gitCommit = $commit
        migrationVersion = $metadata.migration_version
        rowCounts = [ordered]@{
            wallets = [long]$metadata.wallets
            journal_entries = [long]$metadata.journal_entries
            ledger_postings = [long]$metadata.ledger_postings
            transfers = [long]$metadata.transfers
            settlement_batches = [long]$metadata.settlement_batches
            settlement_items = [long]$metadata.settlement_items
            outbox_events = [long]$metadata.outbox_events
        }
    }
    $manifest | ConvertTo-Json -Depth 4 | Set-Content -LiteralPath $manifestPath -Encoding utf8NoBOM
} catch {
    Remove-Item -LiteralPath $backupPath, $checksumPath, $manifestPath -Force -ErrorAction SilentlyContinue
    throw
} finally {
    & docker exec $containerId rm -f $containerBackup $containerSql 2>$null | Out-Null
}

Write-Host "Backup: $backupPath"
Write-Host "SHA-256: $checksum"
Write-Host "Manifest: $manifestPath"
