param(
    [string]$ImageTag = 'fincore:local-staging-previous',
    [string]$EnvFile = '.env.staging',
    [string]$Confirm
)

$ErrorActionPreference = 'Stop'
if ($Confirm -ne 'rollback-local-staging') {
    throw 'Pass -Confirm rollback-local-staging to confirm application rollback.'
}

$root = Split-Path $PSScriptRoot -Parent
$envPath = Join-Path $root $EnvFile
$composeFile = Join-Path $root 'compose.staging.yml'
Set-Location $root

docker image inspect $ImageTag | Out-Null
if ($LASTEXITCODE -ne 0) { throw "Rollback image does not exist: $ImageTag" }
$env:FINCORE_IMAGE = $ImageTag
& docker compose --env-file $envPath -f $composeFile up -d --no-deps --force-recreate fincore
if ($LASTEXITCODE -ne 0) { throw 'Failed to recreate FINCORE with the rollback image.' }

$baseUrl = 'http://127.0.0.1:18080'
for ($attempt = 1; $attempt -le 60; $attempt++) {
    try {
        $health = Invoke-RestMethod "$baseUrl/actuator/health" -TimeoutSec 5
        if ($health.status -eq 'UP') { break }
    } catch {
        if ($attempt -eq 60) { throw }
    }
    Start-Sleep -Seconds 5
}

& (Join-Path $PSScriptRoot 'smoke-test.ps1') -BaseUrl $baseUrl
Write-Host "Local staging rollback completed with image $ImageTag. Database migrations were not reversed."
