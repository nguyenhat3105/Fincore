param([string]$EnvFile = '.env.staging')

$ErrorActionPreference = 'Stop'
$root = Split-Path $PSScriptRoot -Parent
$composeFile = Join-Path $root 'compose.staging.yml'
$envPath = Join-Path $root $EnvFile
$baseUrl = 'http://127.0.0.1:18080'

Set-Location $root
& docker compose --env-file $envPath -f $composeFile ps
if ($LASTEXITCODE -ne 0) { throw 'Unable to inspect local staging services.' }

$health = Invoke-RestMethod "$baseUrl/actuator/health" -TimeoutSec 10
if ($health.status -ne 'UP') { throw 'FINCORE health is not UP.' }

$observabilityReady = $false
for ($attempt = 1; $attempt -le 30; $attempt++) {
    try {
        $targets = Invoke-RestMethod 'http://127.0.0.1:19090/api/v1/targets' -TimeoutSec 10
        $fincoreTarget = @($targets.data.activeTargets | Where-Object { $_.labels.job -eq 'fincore' })
        $grafana = Invoke-RestMethod 'http://127.0.0.1:13000/api/health' -TimeoutSec 10
        if ($fincoreTarget.Count -eq 1 -and $fincoreTarget[0].health -eq 'up' -and $grafana.database -eq 'ok') {
            $observabilityReady = $true
            break
        }
    } catch {
        # Services may still be starting.
    }
    Start-Sleep -Seconds 5
}
if (-not $observabilityReady) { throw 'Prometheus or Grafana did not become healthy.' }

Write-Host 'Local staging health, Prometheus target and Grafana checks passed.'
