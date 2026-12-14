param(
    [Parameter(Mandatory)][ValidatePattern('^[a-z][a-z0-9_]{0,62}$')][string]$Database,
    [string]$EnvFile = '.env.staging',
    [string]$ManifestFile
)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$envPath = Join-Path $root $EnvFile
$composeFile = Join-Path $root 'compose.staging.yml'
$sqlPath = Join-Path $root 'scripts/sql/verify-restored-database.sql'
Set-Location $root

$containerId = (& docker compose --env-file $envPath -f $composeFile ps -q postgres).Trim()
if ($LASTEXITCODE -ne 0 -or -not $containerId) { throw 'PostgreSQL local staging container is not running.' }
$databaseUser = (& docker exec $containerId printenv POSTGRES_USER).Trim()
if (-not $databaseUser) { throw 'PostgreSQL container is missing POSTGRES_USER.' }

$containerSql = "/tmp/verify-$([guid]::NewGuid().ToString('N')).sql"
try {
    & docker cp $sqlPath "${containerId}:$containerSql"
    if ($LASTEXITCODE -ne 0) { throw 'Failed to copy integrity SQL into PostgreSQL container.' }
    $lines = & docker exec $containerId psql --username $databaseUser --dbname $Database --tuples-only --no-align --set ON_ERROR_STOP=1 --file $containerSql
    if ($LASTEXITCODE -ne 0) { throw "Integrity verification failed for database $Database." }
} finally {
    & docker exec $containerId rm -f $containerSql 2>$null | Out-Null
}

$actual = @{}
foreach ($line in $lines) {
    Write-Host "[PASS] $line"
    if ($line -match '^([^=]+)=(.*)$') { $actual[$Matches[1]] = $Matches[2] }
}
if ($actual.integrity -ne 'ok') { throw 'Integrity script did not report success.' }

if ($ManifestFile) {
    $manifestPath = if ([IO.Path]::IsPathRooted($ManifestFile)) { $ManifestFile } else { Join-Path $root $ManifestFile }
    $manifest = Get-Content -LiteralPath $manifestPath -Raw | ConvertFrom-Json
    if ([string]$manifest.migrationVersion -ne [string]$actual.migration_version) {
        throw "Migration version differs: expected $($manifest.migrationVersion), actual $($actual.migration_version)."
    }
    foreach ($property in $manifest.rowCounts.PSObject.Properties) {
        if ([long]$property.Value -ne [long]$actual[$property.Name]) {
            throw "Row count differs for $($property.Name): expected $($property.Value), actual $($actual[$property.Name])."
        }
    }
    Write-Host '[PASS] Migration version and all manifest row counts match the backup snapshot.'
}
