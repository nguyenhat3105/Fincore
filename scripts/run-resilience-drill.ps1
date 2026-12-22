param(
    [string]$EnvFile = '.env.staging.example',
    [string]$ComposeFile = 'compose.staging.yml',
    [string]$BaseUrl = 'http://127.0.0.1:18080',
    [string]$ReportPath = 'build/reports/resilience/report.txt'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$envPath = Join-Path $root $EnvFile
$composePath = Join-Path $root $ComposeFile
$report = Join-Path $root $ReportPath

Set-Location $root
New-Item -ItemType Directory -Force (Split-Path $report -Parent) | Out-Null
Set-Content -LiteralPath $report -Value "FINCORE resilience drill`nstarted_at=$([DateTime]::UtcNow.ToString('o'))"

function Write-DrillResult([string]$Message) {
    Write-Host $Message
    Add-Content -LiteralPath $report -Value $Message
}

function Invoke-Compose([string[]]$Arguments) {
    & docker compose --env-file $envPath -f $composePath @Arguments
    if ($LASTEXITCODE -ne 0) { throw "docker compose failed: $($Arguments -join ' ')" }
}

function Get-ProbeStatus([string]$Probe) {
    try {
        $response = Invoke-RestMethod "$BaseUrl/actuator/health/$Probe" -TimeoutSec 20
        return [string]$response.status
    } catch {
        if ($_.Exception.Response -and $_.Exception.Response.StatusCode.value__ -eq 503) {
            return 'DOWN'
        }
        return 'UNAVAILABLE'
    }
}

function Wait-Probe([string]$Probe, [string]$Expected, [int]$Attempts = 40) {
    for ($attempt = 1; $attempt -le $Attempts; $attempt++) {
        $status = Get-ProbeStatus $Probe
        if ($status -eq $Expected) { return }
        Start-Sleep -Seconds 3
    }
    throw "$Probe probe did not become $Expected (last status: $status)."
}

function Assert-Liveness {
    Wait-Probe 'liveness' 'UP' 10
}

function Stop-Dependency([string]$Service) {
    Write-DrillResult "drill=$Service phase=stop"
    Invoke-Compose @('stop', '--timeout', '10', $Service)
    Wait-Probe 'readiness' 'DOWN' 20
    Assert-Liveness
    Write-DrillResult "drill=$Service degraded=verified"
}

function Start-Dependency([string]$Service) {
    Invoke-Compose @('start', $Service)
    Wait-Probe 'readiness' 'UP' 60
    Write-DrillResult "drill=$Service recovery=verified"
}

if (-not (Test-Path $envPath)) { throw "Environment file not found: $envPath" }
if (-not (Test-Path $composePath)) { throw "Compose file not found: $composePath" }

Wait-Probe 'liveness' 'UP' 20
Wait-Probe 'readiness' 'UP' 20
Write-DrillResult 'baseline=healthy'

Stop-Dependency 'postgres'
Start-Dependency 'postgres'

Stop-Dependency 'redis'
$loginBody = '{"email":"resilience-missing@fincore.invalid","password":"NotARealPassword1"}'
try {
    Invoke-WebRequest "$BaseUrl/api/v1/auth/login" -Method Post -ContentType 'application/json' -Body $loginBody -TimeoutSec 10 | Out-Null
    throw 'Login unexpectedly succeeded while Redis was unavailable.'
} catch {
    $statusCode = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 0 }
    if ($statusCode -ne 503) { throw "Login fail-closed check returned HTTP $statusCode instead of 503." }
}
Write-DrillResult 'drill=redis fail_closed=verified'
Start-Dependency 'redis'

Stop-Dependency 'kafka'
$systemInfo = Invoke-RestMethod "$BaseUrl/api/v1/system/info" -TimeoutSec 10
if (-not $systemInfo) { throw 'System API was unavailable during the Kafka outage.' }
Write-DrillResult 'drill=kafka api_continuity=verified'
Start-Dependency 'kafka'

Write-DrillResult 'drill=application_restart phase=restart'
Invoke-Compose @('restart', '--timeout', '35', 'fincore')
Wait-Probe 'liveness' 'UP' 60
Wait-Probe 'readiness' 'UP' 60
Write-DrillResult 'drill=application_restart recovery=verified'

$integritySql = Join-Path $root 'scripts/sql/verify-resilience.sql'
Get-Content -Raw $integritySql | & docker compose --env-file $envPath -f $composePath exec -T postgres sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
if ($LASTEXITCODE -ne 0) { throw 'Recovery integrity verification failed.' }
Write-DrillResult 'integrity=verified'
Write-DrillResult "completed_at=$([DateTime]::UtcNow.ToString('o'))"
Write-DrillResult 'result=passed'
