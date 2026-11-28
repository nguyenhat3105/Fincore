param(
    [switch]$ConfirmReset
)

$ErrorActionPreference = 'Stop'

if (-not $ConfirmReset) {
    throw 'This operation deletes all FINCORE local PostgreSQL and Redis data. Re-run with -ConfirmReset.'
}

docker compose down --volumes
docker compose up -d
docker compose ps

