param(
    [string]$EnvFile = '.env.staging',
    [string]$ImageTag = 'fincore:local-staging'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$composeFile = Join-Path $root 'compose.staging.yml'
$envPath = Join-Path $root $EnvFile

function New-RandomSecret {
    $bytes = New-Object byte[] 32
    $generator = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $generator.GetBytes($bytes) } finally { $generator.Dispose() }
    return [Convert]::ToBase64String($bytes)
}

function Invoke-Compose([string[]]$ComposeArgs) {
    & docker compose --env-file $envPath -f $composeFile @ComposeArgs
    if ($LASTEXITCODE -ne 0) { throw "docker compose failed: $($ComposeArgs -join ' ')" }
}

Set-Location $root
docker version | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Docker is not available.' }
docker compose version | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'Docker Compose v2 is not available.' }

if (-not (Test-Path -LiteralPath $envPath)) {
    $template = Get-Content (Join-Path $root '.env.staging.example') -Raw
    $template = $template.Replace('replace-with-random-database-password', (New-RandomSecret))
    $template = $template.Replace('replace-with-random-redis-password', (New-RandomSecret))
    $template = $template.Replace('replace-with-at-least-32-random-characters', (New-RandomSecret))
    $template = $template.Replace('replace-with-random-grafana-password', (New-RandomSecret))
    Set-Content -LiteralPath $envPath -Value $template -Encoding utf8NoBOM
    Write-Host "Created ignored local secret file: $envPath"
}

docker image inspect $ImageTag *> $null
if ($LASTEXITCODE -eq 0) {
    docker tag $ImageTag 'fincore:local-staging-previous'
}

docker build -t $ImageTag .
if ($LASTEXITCODE -ne 0) { throw 'FINCORE image build failed.' }
$env:FINCORE_IMAGE = $ImageTag

Invoke-Compose @('up', '-d', '--wait', '--wait-timeout', '240', 'postgres', 'redis', 'kafka')
Invoke-Compose @('run', '--rm', 'migration')
Invoke-Compose @('up', '-d', '--no-deps', 'fincore')

$baseUrl = 'http://127.0.0.1:18080'
$applicationReady = $false
for ($attempt = 1; $attempt -le 60; $attempt++) {
    try {
        $health = Invoke-RestMethod "$baseUrl/actuator/health" -TimeoutSec 5
        if ($health.status -eq 'UP') { $applicationReady = $true; break }
    } catch {
        if ($attempt -eq 60) { Invoke-Compose @('logs', '--tail', '200', 'fincore'); throw }
    }
    Start-Sleep -Seconds 5
}
if (-not $applicationReady) {
    Invoke-Compose @('logs', '--tail', '200', 'fincore')
    throw 'FINCORE did not become healthy within five minutes.'
}

Invoke-Compose @('up', '-d', '--no-deps', 'prometheus', 'grafana')
& (Join-Path $PSScriptRoot 'smoke-test.ps1') -BaseUrl $baseUrl
if ($LASTEXITCODE -ne 0) { throw 'Authenticated smoke test failed.' }
& (Join-Path $PSScriptRoot 'verify-local-staging.ps1') -EnvFile $EnvFile
Write-Host 'FINCORE local staging deployment completed.'
